package toni.missingmodschecker;

import toni.missingmodschecker.ui.Entry;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URI;
import java.net.URLDecoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.BooleanSupplier;
import java.util.function.DoubleConsumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipFile;

/** Downloads links that point straight at a .jar or .zip file, without the browser. */
public final class DirectDownloader {
    private static final Pattern CONTENT_DISPOSITION_FILENAME =
        Pattern.compile("filename\\*?=\"?(?:UTF-8'')?([^\";]+)\"?", Pattern.CASE_INSENSITIVE);
    private static final long STALLED_AFTER = TimeUnit.SECONDS.toNanos(45);

    // Their bot protection only lets browsers through.
    private static final Set<String> BROWSER_ONLY_HOSTS = Set.of(
        "curseforge.com", "www.curseforge.com", "edge.forgecdn.net", "media.forgecdn.net"
    );

    private static final ExecutorService DOWNLOADS = Executors.newFixedThreadPool(4, DirectDownloader::thread);
    private static final ScheduledExecutorService STALL_CHECK = Executors.newSingleThreadScheduledExecutor(DirectDownloader::thread);

    /** Apart, because it takes a moment to create and isDirectDownloadable runs on the event thread. */
    private static final class Client {
        static final HttpClient HTTP = HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.NORMAL)
            .connectTimeout(Duration.ofSeconds(15))
            .build();
    }

    private DirectDownloader() {}

    private static Thread thread(Runnable task) {
        Thread t = new Thread(task, "missing-mods-direct-download");
        t.setDaemon(true);
        return t;
    }

    public static boolean isDirectDownloadable(String url) {
        URI uri = Opener.webLink(url);
        if (uri == null || uri.getHost() == null || uri.getPath() == null || BROWSER_ONLY_HOSTS.contains(uri.getHost().toLowerCase(Locale.ROOT))) return false;
        String path = uri.getPath().toLowerCase(Locale.ROOT);
        return path.endsWith(".jar") || path.endsWith(".zip");
    }

    /**
     * Downloads in the background. All callbacks run on the download's own thread. Progress goes from 0 to 1, or is -1 when
     * the server doesn't tell the size. Once the file isn't needed any more, the download stops without another callback.
     */
    public static void download(Entry entry, BooleanSupplier needed, DoubleConsumer onProgress, Runnable onSuccess, Runnable onFailure) {
        DOWNLOADS.execute(() -> {
            try {
                if (needed.getAsBoolean()) fetch(entry, needed, onProgress, onSuccess);
            } catch (Throwable e) {
                if (!needed.getAsBoolean()) return;
                Log.warn("Direct download failed for " + entry.link + ": " + e, null);
                onFailure.run();
            }
        });
    }

    /** Ends all downloads and gives them a moment to delete their unfinished files. */
    public static void stop() {
        DOWNLOADS.shutdownNow();
        try {
            DOWNLOADS.awaitTermination(4, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private static void fetch(Entry entry, BooleanSupplier needed, DoubleConsumer onProgress, Runnable onSuccess) throws Exception {
        URI uri = Opener.webLink(entry.link);
        HttpRequest request = HttpRequest.newBuilder(uri)
            // Many hosts reject Java's own user agent.
            .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:152.0) Gecko/20100101 Firefox/152.0")
            .header("Accept", "*/*")
            .header("Accept-Language", "en-US,en;q=0.9")
            .header("Referer", "https://www.curseforge.com/")
            .timeout(Duration.ofMinutes(1))
            .build();

        HttpResponse<InputStream> response = Client.HTTP.send(request, HttpResponse.BodyHandlers.ofInputStream());
        try (InputStream in = response.body()) {
            if (response.statusCode() / 100 != 2) throw new IOException("HTTP " + response.statusCode());
            // A login or "please wait" page instead of the file.
            if (response.headers().firstValue("Content-Type").orElse("").startsWith("text/html")) throw new IOException("got a web page");

            // Java 17 refuses to "create" a folder that is a symbolic link.
            if (!Files.isDirectory(entry.folder)) Files.createDirectories(entry.folder);
            Path target = entry.folder.resolve(fileName(uri, response, entry)), temp = PartFiles.create(entry.folder);
            try {
                save(in, temp, response.headers().firstValueAsLong("Content-Length").orElse(-1), needed, onProgress);
                // Fails for an error message or half a file. The charset accepts every byte, so odd names inside are fine.
                new ZipFile(temp.toFile(), StandardCharsets.ISO_8859_1).close();
                synchronized (entry) { // the watcher may be installing the same mod from the Downloads folder
                    if (!needed.getAsBoolean()) return;
                    Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
                    Log.info("Direct-downloaded " + target.getFileName() + " -> " + entry.folder);
                    onSuccess.run();
                }
            } finally {
                Files.deleteIfExists(temp);
            }
        }
    }

    private static void save(InputStream in, Path file, long total, BooleanSupplier needed, DoubleConsumer onProgress) throws IOException {
        AtomicLong lastRead = new AtomicLong(System.nanoTime());
        // The HTTP client has no timeout for a body that stops coming. Closing the stream ends the read below with an error.
        ScheduledFuture<?> stallCheck = STALL_CHECK.scheduleWithFixedDelay(() -> {
            if (System.nanoTime() - lastRead.get() > STALLED_AFTER || !needed.getAsBoolean()) {
                try { in.close(); } catch (IOException ignored) {}
            }
        }, 1, 1, TimeUnit.SECONDS);

        try (OutputStream out = Files.newOutputStream(file)) {
            byte[] buffer = new byte[64 * 1024];
            long done = 0, lastReport = 0;
            for (int n; (n = in.read(buffer)) >= 0; ) {
                out.write(buffer, 0, n);
                done += n;
                long now = System.nanoTime();
                lastRead.set(now);
                if (now - lastReport > 100_000_000L) {
                    onProgress.accept(total > 0 ? Math.min(1, (double) done / total) : -1);
                    lastReport = now;
                }
            }
            if (done == 0 || total > 0 && done != total) throw new IOException("got " + done + " bytes of " + total);
        } finally {
            stallCheck.cancel(false);
        }
    }

    /** Of the names the server offers, the first that the pack looks for. With any other, the file would still be missing at the next start. */
    private static String fileName(URI uri, HttpResponse<?> response, Entry entry) throws IOException {
        List<String> names = new ArrayList<>();
        Matcher m = CONTENT_DISPOSITION_FILENAME.matcher(response.headers().firstValue("Content-Disposition").orElse(""));
        while (m.find()) {
            names.add(nameOnly(m.group(1)));
            try {
                names.add(nameOnly(URLDecoder.decode(m.group(1).replace("+", "%2B"), StandardCharsets.UTF_8)));
            } catch (IllegalArgumentException ignored) {} // a % that isn't an escape
        }
        names.add(nameOnly(uri.getPath()));
        names.removeIf(name -> name.isBlank() || name.equals(".") || name.equals(".."));
        return names.stream().filter(entry::matches).findFirst()
            .orElseThrow(() -> new IOException("the pack looks for " + entry.mod.pattern + ", but the file is called " + String.join(" or ", names)));
    }

    /** Keeps only the name, so a server can't point outside the destination folder. */
    private static String nameOnly(String path) {
        return path.substring(Math.max(path.lastIndexOf('/'), path.lastIndexOf('\\')) + 1).strip();
    }
}
