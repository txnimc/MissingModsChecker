package toni.missingmodschecker;

import java.awt.Desktop;
import java.io.File;
import java.io.IOException;
import java.net.URI;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

/** Opens links and folders outside the game. Every call can take a few seconds, so never call it on the event thread. */
public final class Opener {
    private static final String OS = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
    private static final boolean MAC = OS.startsWith("mac"), WINDOWS = OS.startsWith("windows");

    /** Turned off where touching AWT would hang the game. */
    static volatile boolean useDesktop = true;

    private Opener() {}

    /** The link as a URI, or null when it isn't a web link. Pack makers often paste links with spaces or brackets in them. */
    static URI webLink(String link) {
        if (link == null) return null;
        URI uri;
        try {
            uri = URI.create(link.strip());
        } catch (IllegalArgumentException e) {
            try {
                uri = URI.create(link.strip().replace(" ", "%20").replace("[", "%5B").replace("]", "%5D")
                    .replace("{", "%7B").replace("}", "%7D").replace("|", "%7C").replace("^", "%5E"));
            } catch (IllegalArgumentException stillBad) {
                return null;
            }
        }
        boolean web = "http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme());
        return web && uri.getRawAuthority() != null ? uri : null; // the host is null for names with an underscore, which do work
    }

    /** Where a redirect points, which can be relative to the page that sent it. */
    static URI webLink(String location, URI from) {
        URI absolute = webLink(location);
        if (absolute != null || location.isEmpty()) return absolute;
        try {
            return webLink(from.resolve(location.strip().replace(" ", "%20")).toString());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    public static boolean openLink(String link) {
        URI uri = webLink(link);
        if (uri == null) {
            Log.warn("Not a web link, so it can't be opened: " + link, null);
            return false;
        }
        return browse(uri);
    }

    static boolean openPage(Path page) {
        return browse(page.toUri());
    }

    private static boolean browse(URI uri) {
        try {
            if (useDesktop && Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                Desktop.getDesktop().browse(uri);
                return true;
            }
        } catch (Throwable e) {
            if (windowsRefused(e, uri)) return false;
            Log.warn("Java couldn't open " + uri + ", trying the system's own command", e);
        }
        return runOpenCommand(WINDOWS ? List.of("rundll32.exe", "url.dll,FileProtocolHandler", uri.toString()) : List.of(MAC ? "open" : "xdg-open", uri.toString()));
    }

    public static boolean openFolder(Path folder) {
        try {
            if (useDesktop && Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.OPEN)) {
                Desktop.getDesktop().open(folder.toFile());
                return true;
            }
        } catch (Throwable e) {
            if (windowsRefused(e, folder)) return false;
            Log.warn("Java couldn't open " + folder + ", trying the system's own command", e);
        }
        return runOpenCommand(List.of(WINDOWS ? "explorer.exe" : MAC ? "open" : "xdg-open", folder.toAbsolutePath().toString()));
    }

    /** Then its own command won't do better, and it wouldn't tell us that it failed. */
    private static boolean windowsRefused(Throwable e, Object target) {
        if (!WINDOWS || !(e instanceof IOException)) return false;
        Log.warn("Windows couldn't open " + target + ": " + e.getMessage(), null);
        return true;
    }

    // On Linux, Desktop often can't open anything when Java can't load the GTK/GNOME libraries (e.g. on NixOS).
    private static boolean runOpenCommand(List<String> line) {
        try {
            ProcessBuilder.Redirect nowhere = ProcessBuilder.Redirect.to(new File(WINDOWS ? "NUL" : "/dev/null")); // Java 8 has no DISCARD
            ProcessBuilder command = new ProcessBuilder(line)
                .redirectOutput(nowhere)
                .redirectError(nowhere);
            // Launchers set these for the game. The browser would load the wrong libraries with them and fail to start.
            command.environment().remove("LD_LIBRARY_PATH");
            command.environment().remove("LD_PRELOAD");
            Process process = command.start();
            // It can stay alive as long as the browser does, so only a quick failure counts.
            // Explorer returns 1 even when it worked.
            return !process.waitFor(3, TimeUnit.SECONDS) || process.exitValue() == 0 || WINDOWS;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        } catch (Exception e) {
            Log.warn("Couldn't run " + String.join(" ", line) + ": " + e.getMessage(), null);
            return false;
        }
    }
}
