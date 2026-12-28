package toni.missingmodschecker.ui;

import toni.missingmodschecker.Jna;
import toni.missingmodschecker.Log;

import java.awt.Color;
import java.awt.Window;

/** Makes the window's own title bar dark on Windows. When that doesn't work, the bar just stays as it is. */
final class DarkTitleBar {
    private DarkTitleBar() {}

    /** Call after the window has its native peer (addNotify or pack) and before it shows, so it never flashes white. */
    static void apply(Window window, Color bar, Color text) {
        if (!System.getProperty("os.name", "").startsWith("Windows")) return;
        try {
            Jna.call("darkTitleBar", window, bar, text);
        } catch (Throwable e) {
            Log.info("The title bar keeps its own colour: " + e);
        }
    }
}
