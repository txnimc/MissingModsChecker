package toni.missingmodschecker.ui;

import toni.missingmodschecker.ui.Entry.State;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Shape;
import java.awt.geom.Area;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** One segment for each file, sorted by state. Only installed files and real download progress are solid, so it never looks fuller than it is. */
final class ProgressBar {
    static final int HEIGHT = 10;
    private static final double GAP = 4;

    private ProgressBar() {}

    static void paint(Graphics2D g, Model model, double x, double y, double width) {
        int count = model.entries.size();
        double each = (width - GAP * (count - 1)) / count;
        if (each < 8) {
            paintPlain(g, model, x, y, width);
            return;
        }
        List<Entry> sorted = new ArrayList<>(model.entries);
        sorted.sort(Comparator.comparing(e -> e.state));
        for (Entry entry : sorted) {
            Color color = Theme.of(entry.state);
            switch (entry.state) {
                case INSTALLED, WAITING -> Draw.box(g, color, null, x, y, each, HEIGHT, 3);
                case BROWSER, FAILED -> Draw.box(g, Theme.mix(Theme.PAPER, color, .22), color, x, y, each, HEIGHT, 3);
                case DOWNLOADING -> {
                    Draw.box(g, Theme.mix(Theme.TRACK, color, .25), null, x, y, each, HEIGHT, 3);
                    Shape clip = g.getClip();
                    g.clip(new Rectangle2D.Double(x, y - 1, each * Math.max(0, entry.shown), HEIGHT + 2));
                    Draw.box(g, color, null, x, y, each, HEIGHT, 3);
                    g.setClip(clip);
                }
            }
            x += each + GAP;
        }
    }

    /** Too many files for segments: one bar with a stretch for each state. */
    private static void paintPlain(Graphics2D g, Model model, double x, double y, double width) {
        Draw.box(g, Theme.TRACK, null, x, y, width, HEIGHT, 3);
        Area bar = new Area(Draw.rounded(Draw.snap(g, x, y, width, HEIGHT), 0, 3));
        for (State state : State.values()) {
            if (state == State.WAITING) continue;
            double part = width * model.count(state) / model.entries.size();
            Area stretch = new Area(new Rectangle2D.Double(x, y - 1, part, HEIGHT + 2));
            stretch.intersect(bar); // keeps the ends of the bar round
            g.setColor(state == State.INSTALLED ? Theme.OK : Theme.mix(Theme.TRACK, Theme.of(state), state == State.DOWNLOADING ? .85 : .55));
            g.fill(stretch);
            x += part;
        }
    }
}
