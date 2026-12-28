package toni.missingmodschecker.ui;

import javax.swing.JComponent;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;

/** Rounded frame around a scrolling list. */
final class Card extends JComponent {
    private static final int RADIUS = 9, FADE = 18;
    final Scroller scroller;
    private final Rows rows;
    private final Color outside;

    Card(Rows rows, Color outside) {
        this.rows = rows;
        this.outside = outside;
        scroller = new Scroller(rows);
        add(scroller);
    }

    int fullHeight() {
        return rows.getPreferredSize().height + 2;
    }

    @Override
    public void doLayout() {
        scroller.setBounds(1, 1, getWidth() - 2, getHeight() - 2);
    }

    /** A row that repaints itself starts here, so the corners and the fade always end up on top. */
    @Override
    protected boolean isPaintingOrigin() {
        return true;
    }

    @Override
    protected void paintChildren(Graphics graphics) {
        super.paintChildren(graphics);
        Graphics2D g = Draw.begin(graphics);
        fade(g, scroller.position(), 1, 1);
        fade(g, scroller.end() - scroller.position(), getHeight() - 1, -1);

        Rectangle2D area = Draw.snap(g, 0, 0, getWidth(), getHeight());
        Path2D corners = new Path2D.Double(Path2D.WIND_EVEN_ODD);
        corners.append(new Rectangle(-1, -1, getWidth() + 2, getHeight() + 2), false);
        corners.append(Draw.rounded(area, 0, RADIUS), false);
        g.setColor(outside);
        g.fill(corners);
        Draw.box(g, null, Theme.LINE_STRONG, 0, 0, getWidth(), getHeight(), RADIUS);
        g.dispose();
    }

    /** Fades out the rows at an edge that has more behind it. It grows with the first pixels, so it doesn't pop in. */
    private void fade(Graphics2D g, int hidden, int edge, int direction) {
        if (hidden <= 0) return;
        Color solid = Theme.alpha(Theme.SURFACE, Math.min(1, hidden / 24.0) * .95), clear = Theme.alpha(Theme.SURFACE, 0);
        g.setPaint(new GradientPaint(0, edge, solid, 0, edge + FADE * direction, clear));
        g.fillRect(1, Math.min(edge, edge + FADE * direction), scroller.getViewport().getWidth(), FADE);
    }
}
