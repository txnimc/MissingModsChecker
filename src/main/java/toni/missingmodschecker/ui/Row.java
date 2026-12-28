package toni.missingmodschecker.ui;

import toni.missingmodschecker.ui.Entry.State;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.geom.Ellipse2D;
import java.util.function.Consumer;

/** One file. While it downloads, the row itself is the progress bar. */
final class Row extends Painted {
    private static final int PAD = 16, TILE = 34, TEXT = 62; // the text lines up with the headline
    private static final String[] LABELS = {"Download", "Open again", "Try again"};

    final Entry entry;
    private final Runnable onProgress;
    private final Button button;
    private final Font name = Theme.strong(14.5f), small = Theme.regular(13), percent = Theme.strong(14);
    private final Motion.Step glide = this::glide;
    /** Fades the row to its installed look. */
    private double settled;
    private long bandStart;

    Row(Entry entry, Consumer<Entry> download, Runnable onProgress) {
        this.entry = entry;
        this.onProgress = onProgress;
        int width = 0;
        Font font = Theme.strong(13.5f);
        for (String label : LABELS) width = Math.max(width, Button.widthFor(label, font));
        button = new Button(LABELS[0], null, Button.Look.SECONDARY, 32, () -> download.accept(entry)).minWidth(width);
        settled = entry.state == State.INSTALLED ? 1 : 0;
        setOpaque(true);
        add(button);
        refresh(true);
    }

    static int height() {
        return Text.height(Theme.strong(14.5f)) + Text.height(Theme.regular(13)) + 15;
    }

    void refresh(boolean stateChanged) {
        if (stateChanged) {
            button.setVisible(entry.state != State.DOWNLOADING && entry.state != State.INSTALLED);
            String label = LABELS[entry.state == State.BROWSER ? 1 : entry.state == State.FAILED ? 2 : 0];
            if (!button.getText().equals(label)) button.ignorePressesFor(600); // the second half of a double click
            button.setText(label);
            button.named(button.getText() + ": " + entry.name);
            bandStart = System.nanoTime();
            doLayout();
        }
        Motion.run(glide);
        repaint();
    }

    private boolean glide(double seconds) {
        if (getVisibleRect().isEmpty()) seconds = 1000; // nobody sees it, so go straight to the end
        double goal = Math.max(0, entry.progress), before = entry.shown;
        entry.shown += (goal - entry.shown) * Math.min(1, seconds * 9);
        if (Math.abs(goal - entry.shown) < .002) entry.shown = goal;
        settled = Motion.towards(settled, entry.state == State.INSTALLED ? 1 : 0, seconds / .3);
        repaint();
        if (entry.shown != before) onProgress.run();
        return seconds < 1000 && (entry.shown != goal || settled != (entry.state == State.INSTALLED ? 1 : 0) || hasBand());
    }

    /** A download without a known size shows a moving band instead of a percentage. */
    private boolean hasBand() {
        return entry.state == State.DOWNLOADING && entry.progress < 0;
    }

    private String status() {
        return switch (entry.state) {
            case DOWNLOADING -> "Downloading";
            case BROWSER -> "Waiting for the file in Downloads";
            case FAILED -> "Couldn't download";
            case INSTALLED, WAITING -> "";
        };
    }

    private String trailing() {
        return entry.state == State.INSTALLED ? "Installed" : entry.state == State.DOWNLOADING && !hasBand() ? Math.round(entry.shown * 100) + "%" : "";
    }

    @Override
    String describe() {
        String state = entry.state == State.INSTALLED ? "Installed" : status();
        return entry.name + ", " + entry.kind.label + (state.isEmpty() ? "" : ". " + state) + (entry.progress > 0 ? " " + Math.round(entry.progress * 100) + "%" : "");
    }

    /** Where buttons and text end. The same with and without a scroll bar next to the row. */
    private int right() {
        boolean bar = getParent() != null && getParent().getParent() != null && getParent().getParent().getParent() instanceof Scroller s
            && s.getVerticalScrollBar().isVisible();
        return getWidth() - (bar ? PAD - Scroller.BAR : PAD);
    }

    private double room() {
        double taken = button.isVisible() ? button.getWidth() - Button.RING : Text.width("Installed", small);
        return right() - taken - 20 - TEXT;
    }

    @Override
    public void doLayout() {
        Dimension size = button.getPreferredSize();
        button.setBounds(right() + Button.RING - size.width, (getHeight() - size.height) / 2, size.width, size.height);
        setToolTipText(Text.width(entry.name, name) > room() ? entry.name : null);
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g = Draw.begin(graphics);
        double w = getWidth(), h = getHeight(), middle = h / 2;
        g.setColor(Theme.SURFACE);
        g.fillRect(0, 0, getWidth(), getHeight());
        if (getY() > 0) Draw.line(g, Theme.LINE, 0, 0, w);
        if (entry.state == State.DOWNLOADING) paintProgress(g, w, h);
        paintTile(g, PAD + TILE / 2.0, middle);

        int nameHeight = Text.height(name), smallHeight = Text.height(small);
        double top = (h - nameHeight - smallHeight - 1) / 2, nameY = top + nameHeight / 2.0, smallY = top + nameHeight + 1 + smallHeight / 2.0;
        double room = room();
        Text.draw(g, Text.elide(entry.name, name, room), name, Theme.mix(Theme.BRIGHT, Theme.MUTED, settled), TEXT, nameY);

        String kind = entry.kind.label, status = status();
        Text.draw(g, kind, small, Theme.MUTED, TEXT, smallY);
        double used = Text.width(kind, small) + 21;
        if (!status.isEmpty() && room > used + 40) {
            g.setColor(ink());
            g.fill(new Ellipse2D.Double(TEXT + used - 13, smallY - 1.5, 4, 4));
            Text.draw(g, Text.elide(status, small, room - used), small, ink(), TEXT + used, smallY);
        }

        Font font = entry.state == State.INSTALLED ? small : percent;
        Text.drawRight(g, trailing(), font, entry.state == State.INSTALLED ? Theme.mix(Theme.OK, Theme.SURFACE, .2) : ink(), right(), middle);
        g.dispose();
    }

    private void paintProgress(Graphics2D g, double w, double h) {
        Color tint = Theme.mix(Theme.SURFACE, Theme.ACCENT, .12);
        if (!hasBand()) {
            Draw.fill(g, tint, 0, 0, w * entry.shown, h);
            Draw.fill(g, Theme.ACCENT, 0, h - 2, w * entry.shown, 2);
            return;
        }
        // It stops by itself while hidden or in the background, and starts again with the next paint.
        if (Motion.isActive() && !Motion.isRunning(glide)) Motion.run(glide);
        double band = w * .3, x = (System.nanoTime() - bandStart) / 1.6e9 % 1 * (w + band) - band;
        Draw.fill(g, tint, 0, 0, w, h);
        Draw.fill(g, Theme.mix(Theme.SURFACE, Theme.ACCENT, .35), 0, h - 2, w, 2);
        Draw.fill(g, Theme.ACCENT, x, h - 2, band, 2);
    }

    private Color ink() {
        return entry.state == State.DOWNLOADING ? Theme.ACCENT_INK : entry.state == State.WAITING ? Theme.MUTED : Theme.of(entry.state);
    }

    private void paintTile(Graphics2D g, double x, double y) {
        Color color = Theme.of(entry.state);
        Color fill = entry.state == State.WAITING ? Theme.CONTROL : Theme.mix(Theme.SURFACE, color, entry.state == State.INSTALLED ? .13 : .2);
        Draw.box(g, fill, null, x - TILE / 2.0, y - TILE / 2.0, TILE, TILE, 7);
        switch (entry.state) {
            case INSTALLED -> Icon.CHECK.paint(g, x, y, 17, color, 2);
            case FAILED -> Icon.BANG.paint(g, x, y, 18, color, 2.2);
            default -> entry.kind.icon.paint(g, x, y, 18, entry.state == State.WAITING ? Theme.TEXT : ink(), 1.4);
        }
    }
}
