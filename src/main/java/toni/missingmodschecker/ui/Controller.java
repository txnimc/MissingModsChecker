package toni.missingmodschecker.ui;

import toni.missingmodschecker.DirectDownloader;
import toni.missingmodschecker.ModDownloadWatcher;
import toni.missingmodschecker.Opener;
import toni.missingmodschecker.ui.Entry.State;

import javax.swing.SwingUtilities;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Does the work behind the buttons on other threads, and brings the results back to the event thread. */
final class Controller implements Actions {
    private static final int BETWEEN_LINKS_MS = 400; // browsers drop some tabs when they all come at once

    private final Model model;
    private final Path modsFolder;
    private final MissingFilesWindow window;
    private final ModDownloadWatcher watcher;
    private volatile boolean stopped;
    private final ExecutorService links = Executors.newSingleThreadExecutor(task -> daemon(task, "missing-mods-links"));

    Controller(Model model, Path modsFolder, Path downloads, MissingFilesWindow window) {
        this.model = model;
        this.modsFolder = modsFolder;
        this.window = window;
        watcher = new ModDownloadWatcher(model.entries, downloads, entry -> SwingUtilities.invokeLater(() -> model.set(entry, State.INSTALLED)));
    }

    private static Thread daemon(Runnable task, String name) {
        Thread t = new Thread(task, name);
        t.setDaemon(true);
        return t;
    }

    void start() {
        watcher.start();
    }

    /** Waits a moment for running work to end cleanly, so don't call it on the event thread. */
    void stop() {
        stopped = true;
        links.shutdownNow();
        DirectDownloader.stop();
        watcher.stop();
    }

    @Override
    public void download(Entry entry) {
        start(List.of(entry));
    }

    @Override
    public void downloadAll() {
        start(model.entries.stream().filter(e -> e.state == State.WAITING || e.state == State.FAILED).toList());
    }

    private void start(List<Entry> entries) {
        List<Entry> pages = new ArrayList<>();
        for (Entry entry : entries) {
            // When it is already in the browser, the direct download has failed before.
            if (entry.state == State.BROWSER || !DirectDownloader.isDirectDownloadable(entry.link)) pages.add(entry);
            else downloadDirectly(entry);
        }
        openPages(pages);
    }

    private void downloadDirectly(Entry entry) {
        model.set(entry, State.DOWNLOADING);
        DirectDownloader.download(entry, () -> !stopped && watcher.isPending(entry),
            progress -> SwingUtilities.invokeLater(() -> model.progress(entry, progress)),
            () -> {
                watcher.remove(entry);
                SwingUtilities.invokeLater(() -> model.set(entry, State.INSTALLED));
            },
            () -> SwingUtilities.invokeLater(() -> openPages(List.of(entry))));
    }

    private void openPages(List<Entry> entries) {
        if (entries.isEmpty() || stopped) return;
        entries.forEach(entry -> model.set(entry, State.BROWSER));
        links.execute(() -> {
            boolean failed = false;
            for (Entry entry : entries) {
                if (entry.state == State.INSTALLED) continue; // arrived while the others were opening
                if (Opener.openLink(entry.link)) {
                    try {
                        Thread.sleep(BETWEEN_LINKS_MS);
                    } catch (InterruptedException closed) {
                        return;
                    }
                } else {
                    failed = true;
                    SwingUtilities.invokeLater(() -> model.set(entry, State.FAILED));
                }
            }
            if (failed) SwingUtilities.invokeLater(window::showFailedLinks);
        });
    }

    @Override
    public void openModsFolder() {
        daemon(() -> {
            if (!Opener.openFolder(modsFolder)) SwingUtilities.invokeLater(() -> window.showFolder(modsFolder));
        }, "missing-mods-folder").start();
    }

    @Override
    public void close() {
        window.dispose();
    }
}
