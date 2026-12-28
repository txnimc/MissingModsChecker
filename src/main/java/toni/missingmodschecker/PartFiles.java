package toni.missingmodschecker;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;

/** Unfinished files. They live in the destination folder, so a finished one can get its real name in one step. */
final class PartFiles {
    private static final String START = "missing-mods-", END = ".part";

    private PartFiles() {}

    static Path create(Path folder) throws IOException {
        return Files.createTempFile(folder, START, END);
    }

    /** Deletes what is left from a game that was killed halfway. */
    static void deleteOld(Path folder) {
        if (!Files.isDirectory(folder)) return;
        try (DirectoryStream<Path> old = Files.newDirectoryStream(folder, START + "*" + END)) {
            for (Path file : old) Files.deleteIfExists(file);
        } catch (IOException | RuntimeException e) {
            Log.warn("Couldn't delete old unfinished files in " + folder + ": " + e, null);
        }
    }
}
