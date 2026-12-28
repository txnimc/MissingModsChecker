package toni.missingmodschecker.ui;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.font.FontRenderContext;
import java.awt.font.LineMetrics;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.ArrayList;
import java.util.Map;
import java.util.function.IntFunction;
import java.util.function.Supplier;
import java.util.stream.Stream;

/** Measuring and drawing text. Results are kept, because the same few strings are measured on every repaint. */
final class Text {
    private static final String DOTS = "\u2026";
    private static final List<String> FALLBACKS = List.of("Microsoft YaHei UI", "Microsoft JhengHei UI", "Malgun Gothic", "PingFang SC",
        "Apple SD Gothic Neo", "Noto Sans CJK SC", "Noto Sans CJK KR", "Noto Sans SC", "Noto Sans KR", "WenQuanYi Micro Hei", Font.DIALOG, "Segoe UI Symbol");
    private static final List<String> JAPANESE_FIRST = Stream.concat(
        Stream.of("Yu Gothic UI", "Meiryo UI", "Hiragino Sans", "Noto Sans CJK JP", "Noto Sans JP"), FALLBACKS.stream()).toList();
    private static final FontRenderContext CONTEXT = new FontRenderContext(null, true, true);
    private static final Map<Object, Object> CACHE = new LinkedHashMap<>(256, .75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Object, Object> eldest) {
            return size() > 2000;
        }
    };

    private record Key(String what, String text, Font font, double max) {}

    private Text() {}

    @SuppressWarnings("unchecked")
    private static <T> T cached(Key key, Supplier<T> value) {
        Object known = CACHE.get(key);
        if (known == null) CACHE.put(key, known = value.get());
        return (T) known;
    }

    /** Names can be in any script, and Java only looks for missing characters in other fonts by itself for "Dialog", not always well. */
    private static Font usable(String text, Font font) {
        return cached(new Key("font", text, font, 0), () -> {
            if (font.canDisplayUpTo(text) < 0) return font;
            int style = font.getFontName().contains("Semibold") ? Font.BOLD : font.getStyle();
            boolean japanese = text.codePoints().anyMatch(c -> c >= 0x3040 && c <= 0x30FF);
            Font best = font;
            for (String family : japanese ? JAPANESE_FIRST : FALLBACKS) {
                Font other = new Font(family, style, 1).deriveFont(font.getSize2D());
                if (missing(other, text) < missing(best, text)) best = other;
                if (missing(best, text) == 0) break;
            }
            return best;
        });
    }

    private static long missing(Font font, String text) {
        return text.codePoints().filter(c -> !font.canDisplay(c)).count();
    }

    static double width(String text, Font font) {
        return cached(new Key("width", text, font, 0), () -> usable(text, font).getStringBounds(text, CONTEXT).getWidth());
    }

    static int height(Font font) {
        return cached(new Key("height", "", font, 0), () -> {
            LineMetrics line = font.getLineMetrics("Ag", CONTEXT);
            return (int) Math.ceil(line.getAscent() + line.getDescent());
        });
    }

    static String elide(String text, Font font, double max) {
        return cached(new Key("end", text, font, max), () -> cut(text, font, max, keep -> text.substring(0, keep).stripTrailing() + DOTS));
    }

    /** For links and paths, where the end says the most. */
    static String elideMiddle(String text, Font font, double max) {
        return cached(new Key("middle", text, font, max), () -> cut(text, font, max,
            keep -> text.substring(0, (keep + 1) / 2) + DOTS + text.substring(text.length() - keep / 2)));
    }

    private static String cut(String text, Font font, double max, IntFunction<String> shorten) {
        if (width(text, font) <= max) return text;
        Font usable = usable(text, font);
        int low = 0, high = text.length();
        while (low < high) {
            int mid = (low + high + 1) / 2;
            if (usable.getStringBounds(shorten.apply(mid), CONTEXT).getWidth() <= max) low = mid;
            else high = mid - 1;
        }
        return shorten.apply(low);
    }

    static List<String> wrap(String text, Font font, double max) {
        return cached(new Key("wrap", text, font, max), () -> {
            List<String> lines = new ArrayList<>();
            String line = "";
            for (String word : text.split(" ")) {
                String longer = line.isEmpty() ? word : line + " " + word;
                if (!line.isEmpty() && font.getStringBounds(longer, CONTEXT).getWidth() > max) {
                    lines.add(line);
                    line = word;
                } else {
                    line = longer;
                }
            }
            lines.add(line);
            return lines;
        });
    }

    /** Centred on the height of the capitals, which is what the eye lines up with icons and buttons. */
    static void draw(Graphics2D g, String text, Font font, Color color, double x, double centerY) {
        Font usable = usable(text, font);
        double capitals = cached(new Key("capitals", "", usable, 0), () -> usable.createGlyphVector(CONTEXT, "H").getVisualBounds().getHeight());
        double scale = g.getTransform().getScaleY(), top = g.getTransform().getTranslateY();
        double baseline = (Math.round((centerY + capitals / 2) * scale + top) - top) / scale;
        g.setFont(usable);
        g.setColor(color);
        g.drawString(text, (float) x, (float) baseline);
    }

    static void drawRight(Graphics2D g, String text, Font font, Color color, double right, double centerY) {
        draw(g, text, font, color, right - width(text, font), centerY);
    }

    static void drawCentered(Graphics2D g, String text, Font font, Color color, double centerX, double centerY) {
        draw(g, text, font, color, centerX - width(text, font) / 2, centerY);
    }
}
