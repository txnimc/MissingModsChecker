package toni.missingmodschecker.ui;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;

/** Line icons on a grid of 24 units. */
enum Icon {
    CUBE, IMAGE, SUN, LAYERS, FILE, CHECK, BANG, FOLDER, DOWNLOAD, COPY;

    void paint(Graphics2D g, double centerX, double centerY, double size, Color color, double weight) {
        AffineTransform t = AffineTransform.getTranslateInstance(centerX - size / 2, centerY - size / 2);
        t.scale(size / 24, size / 24);
        g.setColor(color);
        g.setStroke(new BasicStroke((float) weight, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(t.createTransformedShape(shape()));
    }

    private Path2D shape() {
        Path2D p = new Path2D.Double();
        switch (this) {
            case CUBE -> {
                line(p, true, 12, 3, 20, 7.5, 20, 16.5, 12, 21, 4, 16.5, 4, 7.5);
                line(p, false, 4, 7.5, 12, 12, 20, 7.5);
                line(p, false, 12, 12, 12, 21);
            }
            case IMAGE -> {
                p.append(new RoundRectangle2D.Double(3.5, 4.5, 17, 15, 4, 4), false);
                p.append(new Ellipse2D.Double(7, 8, 3, 3), false);
                line(p, false, 5, 18.5, 14.5, 11, 20.5, 16);
            }
            case SUN -> {
                p.append(new Ellipse2D.Double(8, 8, 8, 8), false);
                for (int i = 0; i < 8; i++) {
                    double x = Math.cos(Math.PI / 4 * i), y = Math.sin(Math.PI / 4 * i);
                    line(p, false, 12 + x * 7.4, 12 + y * 7.4, 12 + x * 9.6, 12 + y * 9.6);
                }
            }
            case LAYERS -> {
                line(p, true, 12, 3.5, 21, 8.5, 12, 13.5, 3, 8.5);
                line(p, false, 3, 12.5, 12, 17.5, 21, 12.5);
                line(p, false, 3, 16.3, 12, 21.3, 21, 16.3);
            }
            case FILE -> {
                line(p, true, 5.5, 3, 14, 3, 18.5, 7.5, 18.5, 21, 5.5, 21);
                line(p, false, 13.5, 3.5, 13.5, 8, 18, 8);
            }
            case CHECK -> line(p, false, 5, 12.8, 10, 17.6, 19.2, 7);
            case BANG -> {
                line(p, false, 12, 5, 12, 13.5);
                line(p, false, 12, 18.6, 12, 18.7);
            }
            case FOLDER -> line(p, true, 3, 19, 3, 5, 9.2, 5, 11.4, 8, 21, 8, 21, 19);
            case DOWNLOAD -> {
                line(p, false, 12, 3.5, 12, 15);
                line(p, false, 7, 10.4, 12, 15.4, 17, 10.4);
                line(p, false, 4.5, 20, 19.5, 20);
            }
            case COPY -> {
                p.append(new RoundRectangle2D.Double(9, 9, 11.5, 11.5, 4, 4), false);
                line(p, false, 5.5, 15, 3.5, 15, 3.5, 3.5, 15, 3.5, 15, 5.5);
            }
        }
        return p;
    }

    private static void line(Path2D p, boolean close, double... points) {
        p.moveTo(points[0], points[1]);
        for (int i = 2; i < points.length; i += 2) p.lineTo(points[i], points[i + 1]);
        if (close) p.closePath();
    }
}
