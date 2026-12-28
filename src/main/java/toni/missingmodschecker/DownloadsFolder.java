package toni.missingmodschecker;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Finds the folder that browsers save to. Many players have moved it, or use a system in another language. */
final class DownloadsFolder {
    private static final Pattern XDG = Pattern.compile("(?m)^\\s*XDG_DOWNLOAD_DIR\\s*=\\s*\"([^\"]+)\"");

    private DownloadsFolder() {}

    static Path find() {
        String override = System.getProperty("missingmodschecker.downloads");
        if (override != null && !override.isBlank()) return Path.of(override);

        Path home = Path.of(System.getProperty("user.home"));
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        try {
            if (os.startsWith("windows")) return Path.of((String) Jna.call("downloadsFolder"));
            if (os.contains("linux")) {
                Path dirs = home.resolve(".config/user-dirs.dirs");
                Matcher m = XDG.matcher(Files.exists(dirs) ? Files.readString(dirs) : "");
                if (m.find()) return Path.of(m.group(1).replace("$HOME", home.toString()));
            }
        } catch (Throwable e) { // also when JNA is missing or doesn't work here
            Log.warn("Couldn't look up the Downloads folder, using the usual one: " + e, null);
        }
        return home.resolve("Downloads");
    }
}
