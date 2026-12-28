package toni.missingmodschecker.ui;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.Path2D;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** The big check mark of the finished page, and the sparks that fly off it. */
final class DoneMark {
    private DoneMark() {}

    static void paint(Graphics2D graphics, double centerX, double top, double size) {
        Graphics2D g = (Graphics2D) graphics.create();
        Draw.box(g, Theme.ACCENT, null, centerX - size / 2, top, size, size, size * .22);
        Path2D check = new Path2D.Double();
        check.moveTo(centerX - size * .23, top + size * .52);
        check.lineTo(centerX - size * .07, top + size * .68);
        check.lineTo(centerX + size * .24, top + size * .34);
        g.setColor(Theme.PAPER);
        g.setStroke(new BasicStroke((float) (size * .14), BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER));
        g.draw(check);
        g.dispose();
    }

    /** One short burst. Positions are in units of its reach, from the middle of the top edge. */
    static final class Sparks {
        private static final class Spark {
            double x, y, speedX, speedY, life, size;
        }

        private final List<Spark> sparks = new ArrayList<>();

        void burst() {
            Random random = new Random();
            for (int i = 0; i < 60; i++) {
                Spark s = new Spark();
                s.x = random.nextDouble() * .5 - .25;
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

        void paint(Graphics2D g, double centerX, double top, double reach) {
            for (Spark s : sparks) {
                g.setColor(Theme.alpha(Theme.mix(Theme.ACCENT, Theme.ACCENT_INK, s.life * 1.3), s.life * 2));
                g.fill(Draw.snap(g, centerX + s.x * reach, top + s.y * reach - s.size, s.size, s.size));
            }
        }
    }
}
