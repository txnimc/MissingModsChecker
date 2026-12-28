package toni.missingmodschecker;

import toni.missingmodschecker.ui.Entry;
import toni.missingmodschecker.ui.MissingFilesWindow;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.net.URL;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.zip.ZipFile;

/**
 * Runs the window in a Java process of its own. On macOS the game starts with -XstartOnFirstThread, where opening any
 * window from Java hangs. The child only gets this mod's jar, so nothing it uses may need the loader, log4j or gson.
 */
public final class WindowProcess {
    private static final String CLASS_FILE = WindowProcess.class.getName().replace('.', '/') + ".class";

    private WindowProcess() {}

    static boolean needed() {
        return Boolean.getBoolean("missingmodschecker.fork")
            || "1".equals(System.getenv("JAVA_STARTED_ON_FIRST_THREAD_" + ManagementFactory.getRuntimeMXBean().getName().replaceFirst("@.*", "")));
    }

    /** Waits until the player closes the window. */
    static void run(List<Entry> missing, Path modsFolder, Path downloads) throws IOException, InterruptedException {
        Process process = new ProcessBuilder(
            Path.of(System.getProperty("java.home"), "bin", "java").toString(),
            "-Xmx256m", "-Dapple.awt.application.name=Missing Mods Checker",
            "-cp", ownJar(modsFolder).toString(), WindowProcess.class.getName())
            .redirectOutput(ProcessBuilder.Redirect.INHERIT)
            .redirectError(ProcessBuilder.Redirect.INHERIT)
            .start();
        Thread stop = new Thread(process::destroy);
        Runtime.getRuntime().addShutdownHook(stop);
        try {
            // Stays open: when the game is killed, the child sees the end of it and stops too.
            DataOutputStream out = new DataOutputStream(process.getOutputStream());
            out.writeUTF(modsFolder.toAbsolutePath().toString());
            out.writeUTF(downloads.toAbsolutePath().toString());
            out.writeInt(missing.size());
            for (Entry entry : missing) {
                for (String part : new String[] {entry.mod.displayName, entry.mod.pattern, entry.mod.url, entry.mod.destination}) {
                    out.writeUTF(Objects.requireNonNullElse(part, ""));
                }
                out.writeUTF(entry.folder.toAbsolutePath().toString());
            }
            out.flush();
            int code = process.waitFor();
            if (code != 0) throw new IOException("the window's process ended with code " + code);
        } finally {
            process.destroy();
            try {
                Runtime.getRuntime().removeShutdownHook(stop);
            } catch (IllegalStateException alreadyStopping) {}
        }
    }

    public static void main(String[] args) {
        int code = 0;
        try {
            DataInputStream in = new DataInputStream(System.in);
            Path modsFolder = Path.of(in.readUTF()), downloads = Path.of(in.readUTF());
            List<Entry> missing = new ArrayList<>();
            for (int left = in.readInt(); left > 0; left--) {
                var mod = new MissingModsChecker.RequiredMod();
                mod.displayName = in.readUTF();
                mod.pattern = in.readUTF();
                mod.url = in.readUTF();
                mod.destination = in.readUTF();
                missing.add(new Entry(mod, Path.of(in.readUTF())));
            }
            Thread gameWatch = new Thread(() -> {
                try {
                    while (in.read() >= 0) {}
                } catch (IOException ignored) {}
                Runtime.getRuntime().halt(0);
            }, "missing-mods-game-watch");
            gameWatch.setDaemon(true);
            gameWatch.start();

            MissingFilesWindow.open(missing, modsFolder, downloads);
        } catch (Throwable e) {
            Log.warn("Couldn't show the window", e);
            code = 3;
        }
        System.out.flush();
        Runtime.getRuntime().halt(code);
    }

    private static Path ownJar(Path modsFolder) throws IOException {
        var source = WindowProcess.class.getProtectionDomain().getCodeSource();
        Path jar = source == null || source.getLocation() == null ? null : fileOf(source.getLocation().toString());
        if (jar != null) return jar;
        URL resource = WindowProcess.class.getResource("/" + CLASS_FILE);
        jar = resource == null ? null : fileOf(resource.toString().replace("/" + CLASS_FILE, ""));
        if (jar != null) return jar;

        // The loader hides where classes come from, so look for them.
        try (DirectoryStream<Path> jars = Files.newDirectoryStream(modsFolder, "*.jar")) {
            for (Path file : jars) {
                try (ZipFile zip = new ZipFile(file.toFile())) {
                    if (zip.getEntry(CLASS_FILE) != null) return file.toAbsolutePath();
                } catch (IOException notAJar) {}
            }
        }
        throw new IOException("couldn't find this mod's own jar");
    }

    /** Loaders wrap the path, as in union:/C:/mods/a.jar%23123!/ or jar:file:///C:/mods/a.jar!/ */
    static Path fileOf(String url) {
        String path = url.replaceFirst("^([a-z]{2,}:)+", "").replaceFirst("(!/?)+$", "").replaceFirst("(%23|#)\\d+$", "").replaceFirst("^/+", "/");
        try {
            path = URLDecoder.decode(path.replace("+", "%2B"), StandardCharsets.UTF_8);
            if (File.separatorChar == '\\') path = path.replaceFirst("^/(?=[A-Za-z]:)", "");
            Path file = Path.of(path);
            return Files.isRegularFile(file) || Files.exists(file.resolve(CLASS_FILE)) ? file.toAbsolutePath() : null;
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
