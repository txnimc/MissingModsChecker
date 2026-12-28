package toni.missingmodschecker;

import org.apache.logging.log4j.Logger;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.stream.Stream;

public final class ModDownloadWatcher {

    private static final Logger LOGGER = MissingModsChecker.LOGGER;
    private static final long SCAN_INTERVAL_SECONDS = 2;

    // Extensions browsers use for in-progress downloads. Files with these
    // extensions are always skipped, regardless of size.
    private static final Set<String> IN_PROGRESS_EXTENSIONS = Set.of(
        "crdownload",  // Chrome, Edge, Brave
        "part",        // Firefox
        "download",    // SafariF
        "partial",     // some Chromium variants
        "tmp"
    );

    private final List<MissingModsChecker.RequiredMod> pending;
    private final Path downloadsFolder;
    private final Consumer<MissingModsChecker.RequiredMod> onModResolved;
    private final Runnable onAllResolved;

    // Tracks size seen on the previous scan for each candidate file path,
    // so we only install once a file's size has stopped changing.
    private final Map<Path, Long> lastSeenSize = new HashMap<>();

    private ScheduledExecutorService executor;

    public ModDownloadWatcher(List<MissingModsChecker.RequiredMod> missingMods,
                              Consumer<MissingModsChecker.RequiredMod> onModResolved,
                              Runnable onAllResolved) {
        this.pending = new CopyOnWriteArrayList<>(missingMods);
        this.downloadsFolder = Path.of(System.getProperty("user.home"), "Downloads");
        this.onModResolved = onModResolved;
        this.onAllResolved = onAllResolved;
    }

    public void start() {
        if (pending.isEmpty()) {
            onAllResolved.run();
            return;
        }

        executor = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "missing-mods-download-watcher");
            t.setDaemon(true);
            return t;
        });
        executor.scheduleWithFixedDelay(this::scanOnce, 0, SCAN_INTERVAL_SECONDS, TimeUnit.SECONDS);
    }

    public void stop() {
        if (executor != null) {
            executor.shutdownNow();
        }
    }

    public void remove(MissingModsChecker.RequiredMod mod) {
        if (pending.remove(mod) && pending.isEmpty()) {
            onAllResolved.run();
            stop();
        }
    }

    private void scanOnce() {
        if (pending.isEmpty() || !Files.isDirectory(downloadsFolder)) {
            return;
        }

        Set<Path> seenThisScan = new java.util.HashSet<>();

        try (Stream<Path> stream = Files.list(downloadsFolder)) {
            List<Path> files = stream.toList();

            for (MissingModsChecker.RequiredMod mod : pending) {
                for (Path file : files) {
                    String fileName = file.getFileName().toString();

                    if (isInProgressDownload(fileName)) {
                        continue;
                    }
                    if (!mod.matches(fileName)) {
                        continue;
                    }

                    seenThisScan.add(file);

                    if (!isStableAndComplete(file)) {
                        continue; // still writing, or zero bytes — check again next scan
                    }

                    if (tryInstall(mod, file)) {
                        pending.remove(mod);
                        lastSeenSize.remove(file);
                        onModResolved.accept(mod);
                        break;
                    }
                }
            }
        } catch (IOException e) {
            LOGGER.error("Failed to scan downloads folder", e);
        }

        // Drop tracking for files that disappeared or no longer match anything,
        // so the map doesn't grow unbounded over a long session.
        lastSeenSize.keySet().retainAll(seenThisScan);

        if (pending.isEmpty()) {
            onAllResolved.run();
            stop();
        }
    }

    private boolean isInProgressDownload(String fileName) {
        int dot = fileName.lastIndexOf('.');
        if (dot == -1) return false;
        String ext = fileName.substring(dot + 1).toLowerCase();
        return IN_PROGRESS_EXTENSIONS.contains(ext);
    }

    /**
     * A file is considered "done" once it's non-zero size and its size hasn't
     * changed since the previous scan. First time we see a file, we just
     * record its size and wait for the next scan to confirm stability —
     * this is what prevents grabbing a browser's zero-byte placeholder or a
     * file that's still mid-write.
     */
    private boolean isStableAndComplete(Path file) {
        long currentSize;
        try {
            currentSize = Files.size(file);
        } catch (IOException e) {
            return false;
        }

        Long previousSize = lastSeenSize.put(file, currentSize);

        if (currentSize == 0) {
            return false;
        }

        return previousSize != null && previousSize == currentSize;
    }

    private boolean tryInstall(MissingModsChecker.RequiredMod mod, Path source) {
        try {
            Path destFolder = MissingModsChecker.resolveDestination(mod.destination);
            Files.createDirectories(destFolder);
            Path target = destFolder.resolve(source.getFileName());
            Files.move(source, target, StandardCopyOption.REPLACE_EXISTING);
            LOGGER.info("Installed {} -> {}", source.getFileName(), destFolder);
            return true;
        } catch (IOException e) {
            LOGGER.error("Failed to install downloaded file {} for mod {}", source, mod.displayName, e);
            return false;
        }
    }
}