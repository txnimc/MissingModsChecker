package toni.missingmodschecker.ui;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.TexturePaint;
import java.awt.geom.AffineTransform;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.InputStream;

/** Shapes that stay sharp at every display scale. */
final class Draw {
    private static final BufferedImage LOGO = loadLogo();
    private static BufferedImage scaledLogo;

    private Draw() {}

    static Graphics2D begin(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        return g;
    }

    /** The thinnest line that covers whole pixels. */
    static double hair(Graphics2D g) {
        double scale = g.getTransform().getScaleX();
        return Math.max(1, Math.floor(scale)) / scale;
    }

    /** Moves the edges to whole pixels, so they don't blur at 125% and 150%. */
    static Rectangle2D snap(Graphics2D g, double x, double y, double w, double h) {
        AffineTransform t = g.getTransform();
        double sx = t.getScaleX(), sy = t.getScaleY(), ox = t.getTranslateX(), oy = t.getTranslateY();
        double x0 = pixel(x * sx + ox), y0 = pixel(y * sy + oy);
        double x1 = Math.max(x0 + 1, pixel((x + w) * sx + ox)), y1 = Math.max(y0 + 1, pixel((y + h) * sy + oy));
        return new Rectangle2D.Double((x0 - ox) / sx, (y0 - oy) / sy, (x1 - x0) / sx, (y1 - y0) / sy);
    }

    /** Rounds halves down like the clip of a component does. Otherwise a border at its end can fall just outside. */
    private static double pixel(double v) {
        return Math.ceil(v - .5);
    }

    static void fill(Graphics2D g, Color color, double x, double y, double w, double h) {
        if (w <= 0) return;
        g.setColor(color);
        g.fill(snap(g, x, y, w, h));
    }

    static void line(Graphics2D g, Color color, double x, double y, double w) {
        fill(g, color, x, y, w, hair(g));
    }

    /** Rounded box. Leave out the fill or the edge with null. */
    static void box(Graphics2D g, Color fill, Color edge, double x, double y, double w, double h, double radius) {
        Rectangle2D r = snap(g, x, y, w, h);
        if (fill != null) {
            g.setColor(fill);
            g.fill(rounded(r, 0, radius));
        }
        if (edge != null) {
            Path2D ring = new Path2D.Double(Path2D.WIND_EVEN_ODD);
            ring.append(rounded(r, 0, radius), false);
            ring.append(rounded(r, hair(g), radius), false);
            g.setColor(edge);
            g.fill(ring);
        }
    }

    static RoundRectangle2D rounded(Rectangle2D r, double inset, double radius) {
        double arc = Math.max(0, radius - inset) * 2;
        return new RoundRectangle2D.Double(r.getX() + inset, r.getY() + inset, r.getWidth() - inset * 2, r.getHeight() - inset * 2, arc, arc);
    }

    static void logo(Graphics2D g, double x, double y, double size) {
        Rectangle2D area = snap(g, x, y, size, size);
        if (LOGO != null) {
            int pixels = (int) Math.round(area.getWidth() * g.getTransform().getScaleX());
            if (scaledLogo == null || scaledLogo.getWidth() != pixels) scaledLogo = shrink(LOGO, pixels);
            g.setPaint(new TexturePaint(scaledLogo, area));
            g.fill(rounded(area, 0, 9));
        }
        box(g, null, Theme.LINE_STRONG, x, y, size, size, 9);
    }

    /** The logo in square pixels, or null when it can't be read. */
    static BufferedImage logo(int size) {
        return LOGO == null ? null : shrink(LOGO, size);
    }

    private static BufferedImage loadLogo() {
        try (InputStream in = Draw.class.getResourceAsStream("/assets/missingmodschecker/textures/mod_logo.png")) {
            return in == null ? null : ImageIO.read(in);
        } catch (Exception e) {
            return null;
        }
    }

    /** Halves in steps: one big step would skip most pixels and look jagged. */
    private static BufferedImage shrink(BufferedImage image, int target) {
        int size = image.getWidth();
        while (size != target) {
            size = Math.max(target, size / 2);
            BufferedImage next = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = next.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.drawImage(image, 0, 0, size, size, null);
            g.dispose();
            image = next;
        }
        return image;
    }
}
