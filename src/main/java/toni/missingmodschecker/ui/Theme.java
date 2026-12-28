package toni.missingmodschecker.ui;

import java.awt.Color;
import java.awt.Font;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/** Colours and fonts. The greys are the dark theme of the packraven app, the accent is Modrinth's green. */
final class Theme {
    static final Color PAPER = new Color(0x121314), SURFACE = new Color(0x191A1B), LINE = new Color(0x2A2B2C), LINE_STRONG = new Color(0x3A3C3E);
    static final Color CONTROL = new Color(0x242526), CONTROL_HI = new Color(0x313233), CONTROL_EDGE = new Color(0x3F4143);
    static final Color TEXT = new Color(0xD4D4D4), BRIGHT = new Color(0xF0F0F0), MUTED = new Color(0x9A9B9C), FAINT = new Color(0x6A6C6E);
    static final Color ACCENT = new Color(0x1BD96A), ACCENT_HI = new Color(0x4DE58C), ACCENT_INK = new Color(0x7CECAA);
    static final Color OK = ACCENT, WARN = new Color(0xE5BA7D), FAIL = new Color(0xF48771);
    static final Color TRACK = new Color(0x343637), BACKDROP = new Color(0, 0, 0, 165);

    /** Family, and a family for the heavier weight where the plain bold is too heavy. */
    private static final String[][] FAMILIES = {
        {"Segoe UI", "Segoe UI Semibold"}, {"SF Pro Text"}, {".AppleSystemUIFont"}, {"Helvetica Neue"},
        {"Inter"}, {"Noto Sans"}, {"Cantarell"}, {"Ubuntu"}, {"DejaVu Sans"}, {Font.DIALOG}
    };
    private static final Map<String, Font> FONTS = new HashMap<>();
    static String[] family = pickFamily();

    private Theme() {}

    static Font regular(float size) {
        return FONTS.computeIfAbsent(family[0] + size, key -> new Font(family[0], Font.PLAIN, 1).deriveFont(size));
    }

    static Font strong(float size) {
        return FONTS.computeIfAbsent(family[0] + size + "strong", key -> family.length > 1 && installed(family[1])
            ? new Font(family[1], Font.PLAIN, 1).deriveFont(size) : new Font(family[0], Font.BOLD, 1).deriveFont(size));
    }

    private static String[] pickFamily() {
        for (String[] choice : FAMILIES) if (installed(choice[0])) return choice;
        return FAMILIES[FAMILIES.length - 1];
    }

    private static boolean installed(String name) {
        return new Font(name, Font.PLAIN, 12).getFamily(Locale.ROOT).equalsIgnoreCase(name);
    }

    static Color mix(Color a, Color b, double t) {
        double k = Math.max(0, Math.min(1, t));
        return new Color((int) Math.round(a.getRed() + (b.getRed() - a.getRed()) * k),
            (int) Math.round(a.getGreen() + (b.getGreen() - a.getGreen()) * k),
            (int) Math.round(a.getBlue() + (b.getBlue() - a.getBlue()) * k));
    }

    static Color alpha(Color c, double alpha) {
        return new Color(c.getRed(), c.getGreen(), c.getBlue(), (int) Math.round(255 * Math.max(0, Math.min(1, alpha))));
    }

    static Color of(Entry.State state) {
        return switch (state) {
            case INSTALLED -> OK;
            case DOWNLOADING -> ACCENT;
            case BROWSER -> WARN;
            case FAILED -> FAIL;
            case WAITING -> TRACK;
        };
    }
}
