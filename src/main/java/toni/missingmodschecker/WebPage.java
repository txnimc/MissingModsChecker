package toni.missingmodschecker;

import toni.missingmodschecker.ui.Entry;

import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/** For computers where Java can't open a window: a page with the links in the game folder, and the same list in the log. */
final class WebPage {
    private static final int MINUTES = 30;
    private static final String STYLE = """
        :root{color-scheme:dark}*{box-sizing:border-box}
        body{margin:0;background:#121314;color:#d4d4d4;font:15px/1.5 "Segoe UI",system-ui,"Noto Sans",sans-serif}
        main{max-width:760px;margin:0 auto;padding:40px 24px}
        h1{margin:0 0 6px;font-size:24px;font-weight:600;line-height:1.25;color:#f0f0f0}
        p{margin:0 0 24px;color:#9a9b9c}
        ul{margin:0;padding:0;list-style:none;background:#191a1b;border:1px solid #3a3c3e;border-radius:9px}
        li{display:flex;align-items:center;gap:16px;padding:11px 16px}li+li{border-top:1px solid #2a2b2c}
        div{flex:1;min-width:0;overflow-wrap:anywhere}
        b{display:block;font-weight:600;color:#f0f0f0}small{display:block;font-size:13px;color:#9a9b9c}
        a{flex:none;padding:7px 18px;border-radius:6px;background:#1bd96a;color:#121314;font-weight:600;text-decoration:none}
        a:hover{background:#4de58c}a:focus-visible{outline:2px solid #7cecaa;outline-offset:2px}
        .done b{color:#9a9b9c}.done span{flex:none;color:#1bd96a}
        """;

    private WebPage() {}

    /** Returns false when files are still missing after a long time. */
    static boolean show(List<Entry> missing, Path gameFolder, Path downloads) throws InterruptedException {
        // The window may have installed some before it failed.
        List<Entry> entries = missing.stream().filter(entry -> !entry.isInPlace()).toList();
        if (entries.isEmpty()) return true;

        Log.info(MissingFiles.describe(entries) + "\nSave the files to " + downloads + " and they are moved into place. Then start the game again.");

        Path page = gameFolder.resolve("missing-files.html").toAbsolutePath();
        Set<Entry> installed = ConcurrentHashMap.newKeySet();
        if (write(page, entries, installed, downloads, true)) {
            Log.info("The same list with links: " + page);
            if (!Opener.openPage(page)) Log.info("Couldn't open your browser. Open that file yourself to get the links.");
        }

        CountDownLatch left = new CountDownLatch(entries.size());
        ModDownloadWatcher watcher = new ModDownloadWatcher(entries, downloads, entry -> {
            installed.add(entry);
            write(page, entries, installed, downloads, true);
            left.countDown();
        });
        watcher.start();
        boolean done = left.await(MINUTES, TimeUnit.MINUTES);
        watcher.stop();
        write(page, entries, installed, downloads, false);
        Log.info(done ? "All files are in place. Start the game again from your launcher."
            : "Stopped watching after " + MINUTES + " minutes with " + files(entries.size() - installed.size()) + " missing. Start the game again to go on.");
        return done;
    }

    private static boolean write(Path page, List<Entry> entries, Set<Entry> installed, Path downloads, boolean watching) {
        try {
            Files.writeString(page, html(entries, installed, downloads, watching));
            return true;
        } catch (IOException e) {
            Log.warn("Couldn't write " + page, e);
            return false;
        }
    }

    static String html(List<Entry> entries, Set<Entry> installed, Path downloads, boolean watching) {
        // Entries that still need the player come first.
        List<Entry> sorted = new ArrayList<>(entries);
        sorted.sort((a, b) -> Boolean.compare(installed.contains(a), installed.contains(b)));
        int left = entries.size() - installed.size();

        String title, help;
        if (left == 0) {
            title = "You're all set";
            help = "Everything is in place. Start the game again from your launcher.";
        } else {
            title = installed.isEmpty() ? "Your modpack is missing " + files(left) : files(left) + " to go";
            help = watching
                ? "Your game can't start without " + (left == 1 ? "it" : "them") + ". Save each file to " + downloads.toAbsolutePath()
                    + " and we'll move it into the right place. This page updates itself."
                : "We've stopped watching your Downloads folder. Start the game again to go on.";
        }

        StringBuilder html = new StringBuilder("<!doctype html>\n<html lang=\"en\"><head><meta charset=\"utf-8\">")
            .append("<meta name=\"viewport\" content=\"width=device-width\"><meta name=\"referrer\" content=\"no-referrer\">")
            .append("<meta http-equiv=\"Content-Security-Policy\" content=\"default-src 'none'; style-src 'unsafe-inline'\">")
            .append(watching && left > 0 ? "<meta http-equiv=\"refresh\" content=\"5\">" : "")
            .append("<title>").append(escape(title)).append("</title><style>\n").append(STYLE).append("</style></head><body><main>\n<h1>")
            .append(escape(title)).append("</h1>\n<p>").append(escape(help)).append("</p>\n<ul>\n");
        for (Entry entry : sorted) {
            boolean done = installed.contains(entry);
            URI link = Opener.webLink(entry.link);
            html.append(done ? "<li class=\"done\"><div><b>" : "<li><div><b>").append(escape(entry.name)).append("</b><small>")
                .append(escape(entry.kindLabel())).append(", goes to ").append(escape(entry.folder.toAbsolutePath().toString())).append("</small>");
            if (!done && link == null && !entry.link.isEmpty()) html.append("<small>").append(escape(entry.link)).append("</small>");
            html.append("</div>");
            if (done) html.append("<span>Installed</span>");
            else if (link != null) html.append("<a href=\"").append(escape(link.toString())).append("\" target=\"_blank\" rel=\"noopener noreferrer\">Download</a>");
            html.append("</li>\n");
        }
        return html.append("</ul>\n</main></body></html>\n").toString();
    }

    private static String files(int count) {
        return count == 1 ? "1 file" : count + " files";
    }

    private static String escape(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&#39;");
    }
}
