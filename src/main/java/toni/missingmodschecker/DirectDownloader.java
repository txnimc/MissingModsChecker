package toni.missingmodschecker;

import org.apache.logging.log4j.Logger;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.time.Duration;
import java.util.Set;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Downloads a URL directly (bypassing the browser) when it points straight
 * at a .jar or .zip file, rather than a webpage.
 */
public final class DirectDownloader {

    private static final Logger LOGGER = MissingModsChecker.LOGGER;
    private static final Set<String> DIRECT_EXTENSIONS = Set.of("jar", "zip");
    private static final Pattern CONTENT_DISPOSITION_FILENAME =
        Pattern.compile("filename\\*?=\"?(?:UTF-8'')?([^\";]+)\"?", Pattern.CASE_INSENSITIVE);

    private DirectDownloader() {}

    private static final Set<String> BROWSER_ONLY_HOSTS = Set.of(
        "curseforge.com", "www.curseforge.com", "edge.forgecdn.net", "media.forgecdn.net"
    );

    public static boolean isDirectDownloadable(String url) {
        try {
            URI uri = URI.create(url);
            String host = uri.getHost();
            if (host != null && BROWSER_ONLY_HOSTS.stream().anyMatch(host::equalsIgnoreCase)) {
                return false; // Cloudflare bot protection blocks non-browser clients
            }

            String path = uri.getPath();
            if (path == null) return false;
            int dot = path.lastIndexOf('.');
            if (dot == -1) return false;
            String ext = path.substring(dot + 1).toLowerCase();
            return DIRECT_EXTENSIONS.contains(ext);
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * Downloads the given URL into destinationFolder on a background thread.
     * onSuccess/onFailure are invoked on that same background thread —
     * callers must hop back to the EDT themselves (SwingUtilities.invokeLater).
     */
    public static void download(String url, Path destinationFolder,
                                Consumer<Path> onSuccess, Consumer<Exception> onFailure) {
        Thread t = new Thread(() -> {
            Path tempFile = null;
            try {
                Files.createDirectories(destinationFolder);

                HttpClient client = HttpClient.newBuilder()
                    .followRedirects(HttpClient.Redirect.NORMAL)
                    .connectTimeout(Duration.ofSeconds(15))
                    .build();

                HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                    // A real browser UA — many mod hosts (CurseForge, Modrinth,
                    // GitHub releases) reject or misbehave with Java's default UA.
                    .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:152.0) Gecko/20100101 Firefox/152.0")
                    .header("Accept", "*/*")
                    .header("Accept-Language", "en-US,en;q=0.9")
                    .header("Referer", "https://www.curseforge.com/")
                    .timeout(Duration.ofMinutes(5))
                    .GET()
                    .build();

                tempFile = Files.createTempFile("mmc-download-", ".tmp");
                HttpResponse<Path> response = client.send(request,
                    HttpResponse.BodyHandlers.ofFile(tempFile,
                        StandardOpenOption.CREATE, StandardOpenOption.WRITE, StandardOpenOption.TRUNCATE_EXISTING));

                if (response.statusCode() / 100 != 2) {
                    throw new IOException("HTTP " + response.statusCode() + " — " +
                        "headers: " + response.headers().map());
                }

                String fileName = extractFileName(url, response);
                Path target = destinationFolder.resolve(fileName);
                Files.move(tempFile, target, StandardCopyOption.REPLACE_EXISTING);
                tempFile = null;

                LOGGER.info("Direct-downloaded {} -> {}", fileName, destinationFolder);
                onSuccess.accept(target);
            } catch (Exception e) {
                LOGGER.warn("Direct download failed for {}: {}", url, e.getMessage());
                onFailure.accept(e);
            } finally {
                if (tempFile != null) {
                    try { Files.deleteIfExists(tempFile); } catch (IOException ignored) {}
                }
            }
        }, "missing-mods-direct-download");
        t.setDaemon(true);
        t.start();
    }

    private static String extractFileName(String url, HttpResponse<Path> response) {
        var contentDisposition = response.headers().firstValue("Content-Disposition");
        if (contentDisposition.isPresent()) {
            Matcher m = CONTENT_DISPOSITION_FILENAME.matcher(contentDisposition.get());
            if (m.find()) {
                // keep only the name, so a server can't point outside the destination folder
                String name = m.group(1).substring(Math.max(m.group(1).lastIndexOf('/'), m.group(1).lastIndexOf('\\')) + 1);
                if (!name.isBlank()) return name;
            }
        }

        String path = URI.create(url).getPath();
        String name = path.substring(path.lastIndexOf('/') + 1);
        return name.isBlank() ? "download.jar" : name;
    }
}