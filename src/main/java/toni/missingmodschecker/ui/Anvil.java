package toni.missingmodschecker.ui;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.LinearGradientPaint;
import java.awt.Shape;
import java.awt.geom.Area;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** The anvil of the logo, glowing hot and with a check instead of the question mark, and the sparks that fly off it. */
final class Anvil {
    /** Height for each unit of width. */
    static final double RATIO = 396.0 / 694;
    private static final Color HOT = new Color(0xFFC59B);
    private static final Area BODY = new Area(outline());
    private static final Area CHECK = new Area(check());

    static {
        BODY.subtract(CHECK);
    }

    private Anvil() {}

    private static Path2D outline() {
        Path2D p = new Path2D.Double();
        p.moveTo(53, 235);
        p.lineTo(253, 235);
        p.lineTo(253, 202);
        p.lineTo(747, 202);
        p.lineTo(747, 233);
        p.curveTo(678, 240, 632, 285, 622, 350);
        p.lineTo(594, 350);
        p.curveTo(508, 412, 508, 492, 575, 536);
        p.lineTo(604, 553);
        p.lineTo(656, 553);
        p.lineTo(656, 598);
        p.lineTo(202, 598);
        p.lineTo(202, 553);
        p.lineTo(258, 553);
        p.lineTo(284, 536);
        p.curveTo(344, 488, 344, 420, 295, 375);
        p.lineTo(269, 350);
        p.lineTo(160, 350);
        p.curveTo(98, 348, 53, 305, 53, 235);
        p.closePath();
        return p;
    }

    private static Shape check() {
        Path2D p = new Path2D.Double();
        p.moveTo(352, 334);
        p.lineTo(416, 402);
        p.lineTo(520, 264);
        return new BasicStroke(46, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER).createStrokedShape(p);
    }

    static void paint(Graphics2D graphics, double centerX, double top, double width) {
        Graphics2D g = (Graphics2D) graphics.create();
        double scale = width / 694;
        g.translate(centerX, top);
        g.scale(scale, scale);
        g.translate(-410, -202); // a little left of the middle, because the foot is heavier than the horn
        g.setColor(new Color(0x2A0F06));
        g.fill(CHECK);
        g.setPaint(new LinearGradientPaint(0, 202, 0, 598, new float[] {0, .3f, 1},
            new Color[] {Theme.ACCENT, Theme.ACCENT, Theme.mix(Theme.ACCENT_HI, HOT, .6)}));
        g.fill(BODY);
        g.setColor(Theme.alpha(Color.WHITE, .5));
        g.fill(new Rectangle2D.Double(253, 202, 494, 1.2 / scale));
        g.fill(new Rectangle2D.Double(53, 235, 200, 1.2 / scale));
        g.dispose();
    }

    /** One short burst. Positions are in anvil widths from the middle of its top. */
    static final class Sparks {
        private static final class Spark {
            double x, y, speedX, speedY, life, size;
        }

        private final List<Spark> sparks = new ArrayList<>();

        void burst() {
            Random random = new Random();
            for (int i = 0; i < 60; i++) {
                Spark s = new Spark();
                s.x = random.nextDouble() * .7 - .3;
                s.speedX = s.x * 1.5 + (random.nextDouble() - .5) * .9;
                s.speedY = -.5 - random.nextDouble() * 1;
                s.life = .7 + random.nextDouble() * .5;
                s.size = 2 + random.nextInt(3);
                sparks.add(s);
            }
        }

        boolean advance(double seconds) {
            for (Spark s : sparks) {
                s.x += s.speedX * seconds;
                s.y += s.speedY * seconds;
                s.speedY += 2.4 * seconds;
                s.life -= seconds;
            }
            sparks.removeIf(s -> s.life <= 0);
            return !sparks.isEmpty();
        }

        void paint(Graphics2D g, double centerX, double top, double width) {
            for (Spark s : sparks) {
                g.setColor(Theme.alpha(Theme.mix(Theme.ACCENT, HOT, s.life * 1.3), s.life * 2));
                g.fill(Draw.snap(g, centerX + s.x * width, top + s.y * width - s.size, s.size, s.size));
            }
        }
    }
}
