package toni.missingmodschecker;

import toni.missingmodschecker.ui.Entry;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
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

/** Moves matching files from the Downloads folder into place, and notices files that the player put there by hand. */
public final class ModDownloadWatcher {
    private static final long SCAN_INTERVAL_SECONDS = 2;

    // What browsers call a download that isn't done yet, and our own unfinished files.
    private static final Set<String> IN_PROGRESS_EXTENSIONS = Set.of("crdownload", "part", "download", "partial", "tmp");

    private final List<Entry> pending;
    private final Path downloadsFolder;
    private final Consumer<Entry> onInstalled;

    // Size of each matching file in the previous scan. A file is only used once its size has stopped changing.
    private Map<Path, Long> lastSizes = new HashMap<>();
    private Map<Path, Long> sizes = new HashMap<>();

    /** What each folder holds, read once for each scan. */
    private final Map<Path, List<Path>> listings = new HashMap<>();

    private final ScheduledExecutorService executor = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "missing-mods-download-watcher");
        t.setDaemon(true);
        return t;
    });

    /** The callback runs on the watcher's own thread. */
    public ModDownloadWatcher(List<Entry> missing, Path downloadsFolder, Consumer<Entry> onInstalled) {
        this.pending = new CopyOnWriteArrayList<>(missing);
        this.downloadsFolder = downloadsFolder;
        this.onInstalled = onInstalled;
    }

    public void start() {
        Log.info("Watching " + downloadsFolder + " for " + pending.size() + " missing file(s)");
        executor.scheduleWithFixedDelay(this::scan, 0, SCAN_INTERVAL_SECONDS, TimeUnit.SECONDS);
    }

    /** Waits for a move that already started, which can take a while from another drive. */
    public void stop() {
        executor.shutdown();
        try {
            executor.awaitTermination(10, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    public void remove(Entry entry) {
        pending.remove(entry);
    }

    public boolean isPending(Entry entry) {
        return pending.contains(entry);
    }

    private void scan() {
        sizes = new HashMap<>();
        listings.clear();
        for (Entry entry : pending) {
            if (executor.isShutdown()) return;
            try {
                synchronized (entry) { // a direct download may be putting the same mod in place
                    if (!isPending(entry) || !alreadyInPlace(entry) && !installFromDownloads(entry)) continue;
                    pending.remove(entry);
                }
                onInstalled.accept(entry);
            } catch (RuntimeException e) { // the executor would silently stop scanning
                Log.warn("Couldn't look for " + entry.name, e);
            }
        }
        lastSizes = sizes;
    }

    private boolean alreadyInPlace(Entry entry) {
        for (Path file : matching(entry, entry.folder)) {
            // An unpacked pack is a folder, which has no useful size.
            if (Files.isDirectory(file) || isComplete(file)) {
                Log.info("Found " + file.getFileName() + " in " + entry.folder);
                return true;
            }
        }
        return false;
    }

    private boolean installFromDownloads(Entry entry) {
        for (Path file : matching(entry, downloadsFolder)) {
            if (Files.isRegularFile(file) && isComplete(file) && install(entry, file)) return true;
        }
        return false;
    }

    private List<Path> matching(Entry entry, Path folder) {
        return listings.computeIfAbsent(folder, ModDownloadWatcher::list).stream().filter(file -> entry.matches(file.getFileName().toString())).toList();
    }

    private static List<Path> list(Path folder) {
        if (!Files.isDirectory(folder)) return List.of();
        try (Stream<Path> files = Files.list(folder)) {
            return files.filter(file -> !isInProgress(file.getFileName().toString())).toList();
        } catch (IOException | java.io.UncheckedIOException e) {
            Log.warn("Couldn't look into " + folder + ": " + e, null);
            return List.of();
        }
    }

    private static boolean isInProgress(String fileName) {
        return IN_PROGRESS_EXTENSIONS.contains(fileName.substring(fileName.lastIndexOf('.') + 1).toLowerCase(java.util.Locale.ROOT));
    }

    /** Browsers start with an empty placeholder and then write, so a file has to keep the same size over two scans. */
    private boolean isComplete(Path file) {
        try {
            long size = Files.size(file);
            sizes.put(file, size);
            return size > 0 && Long.valueOf(size).equals(lastSizes.get(file));
        } catch (IOException e) {
            return false;
        }
    }

    private static boolean install(Entry entry, Path source) {
        try {
            // Java 17 refuses to "create" a folder that is a symbolic link.
            if (!Files.isDirectory(entry.folder)) Files.createDirectories(entry.folder);
            move(source, entry.folder.resolve(source.getFileName()));
            Log.info("Installed " + source.getFileName() + " -> " + entry.folder);
            return true;
        } catch (IOException e) { // often still held by a virus scanner, the next scan tries again
            Log.warn("Couldn't install " + source + " for " + entry.name + ": " + e, null);
            return false;
        }
    }

    /** The file only gets its real name once it is whole, so closing the window halfway can't leave a broken mod behind. */
    private static void move(Path source, Path target) throws IOException {
        try {
            Files.move(source, target, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException otherDrive) {
            Path copy = PartFiles.create(target.getParent());
            try {
                Files.copy(source, copy, StandardCopyOption.REPLACE_EXISTING);
                Files.move(copy, target, StandardCopyOption.REPLACE_EXISTING);
            } finally {
                Files.deleteIfExists(copy);
            }
            try {
                Files.delete(source);
            } catch (IOException e) {
                Log.info("Left a copy of " + source.getFileName() + " in " + source.getParent());
            }
        }
    }
}
