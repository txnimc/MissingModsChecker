package toni.missingmodschecker;

import toni.missingmodschecker.ui.Entry;
import toni.missingmodschecker.ui.MissingFilesWindow;

import java.nio.file.Path;
import java.util.List;

/** Helps the player get the missing files, with the best thing that works on this computer. */
final class MissingFiles {
    private MissingFiles() {}

    /** Returns when the player is done or gave up, and false when nobody got the files in time. */
    static boolean show(List<Entry> missing, Path modsFolder, Path gameFolder) throws InterruptedException {
        missing.stream().map(entry -> entry.folder).distinct().forEach(PartFiles::deleteOld);
        Path downloads = DownloadsFolder.find();
        if (!Boolean.getBoolean("missingmodschecker.noui")) {
            try {
                if (WindowProcess.needed()) WindowProcess.run(missing, modsFolder, downloads);
                else MissingFilesWindow.open(missing, modsFolder, downloads);
                return true;
            } catch (InterruptedException e) {
                throw e;
            } catch (Throwable e) { // no display, no fonts, or a Java without its window parts
                Log.warn("Couldn't show the window, using a web page instead", e);
            }
        }
        if (WindowProcess.needed()) Opener.useDesktop = false;
        return WebPage.show(missing, gameFolder, downloads);
    }

    static String describe(List<Entry> missing) {
        StringBuilder list = new StringBuilder("Your modpack is missing " + (missing.size() == 1 ? "1 file:" : missing.size() + " files:"));
        for (Entry entry : missing) {
            list.append("\n  - ").append(entry.name).append("\n      Link:    ").append(entry.link.isEmpty() ? "none" : entry.link)
                .append("\n      Goes to: ").append(entry.folder.toAbsolutePath());
        }
        return list.toString();
    }
}
