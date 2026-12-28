package toni.missingmodschecker.ui;

import toni.missingmodschecker.ui.Entry.Kind;

import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.util.ArrayList;
import java.util.List;

/** Everything is in: tells the player to start the game again. */
final class FinishedPage extends Painted {
    private static final String TITLE = "You're all set";
    private static final int GAP = 10;

    private final Model model;
    private final Font title = Theme.strong(30), body = Theme.regular(15.5f), small = Theme.regular(13);
    private final Glow glow = new Glow(Theme.ACCENT, .27);
    private final Anvil.Sparks sparks = new Anvil.Sparks();
    private final Button folder;
    final Button close;
    private boolean sparked;

    FinishedPage(Model model, Actions actions) {
        this.model = model;
        folder = new Button("Open mods folder", Icon.FOLDER, Button.Look.SECONDARY, 38, actions::openModsFolder);
        close = new Button("Close", null, Button.Look.PRIMARY, 38, actions::close);
        // They appear under the mouse and take over the Enter key, so a click meant for the list could close the window.
        folder.ignorePressesFor(600);
        close.ignorePressesFor(600);
        int width = folder.getPreferredSize().width;
        folder.minWidth(width);
        close.minWidth(width);
        setOpaque(true);
        add(folder);
        add(close);
    }

    private String message() {
        int count = model.entries.size();
        return (count == 1 ? "Your file is in place." : "All " + count + " files are in place.") + " Start the game again from your launcher.";
    }

    private String breakdown() {
        List<String> parts = new ArrayList<>();
        for (Kind kind : Kind.values()) {
            long count = model.entries.stream().filter(e -> e.kind == kind).count();
            if (count > 0) parts.add(count + " " + (count == 1 ? kind.one : kind.many));
        }
        return String.join(", ", parts);
    }

    @Override
    String describe() {
        return TITLE + ". " + message() + " " + breakdown();
    }

    private double anvilWidth() {
        return Math.min(290, getHeight() * .42);
    }

    private double textWidth() {
        return Math.min(560, getWidth() - Header.PAD * 2);
    }

    private double contentHeight() {
        return anvilWidth() * Anvil.RATIO + 30 + Text.height(title) + 6 + Text.wrap(message(), body, textWidth()).size() * (Text.height(body) + 2)
            + 6 + Text.height(small) + 28 + close.getPreferredSize().height;
    }

    /** The sparks need some room above the anvil, so the middle of the content sits a little low. */
    private double top() {
        return Math.max(12, (getHeight() - contentHeight()) / 2 + 6);
    }

    @Override
    public void doLayout() {
        Dimension size = close.getPreferredSize();
        int y = (int) Math.round(top() + contentHeight()) - size.height, middle = getWidth() / 2;
        folder.setBounds(middle - GAP / 2 + Button.RING - size.width, y, size.width, size.height);
        close.setBounds(middle + GAP / 2 - Button.RING, y, size.width, size.height);
    }

    private void repaintSparks() {
        repaint(0, 0, getWidth(), (int) (top() + anvilWidth() * Anvil.RATIO));
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        if (!sparked && Motion.isActive()) { // waits until the player comes back from the browser
            sparked = true;
            sparks.burst();
            Motion.run(seconds -> {
                boolean more = sparks.advance(seconds);
                repaintSparks();
                return more;
            });
        }
        Graphics2D g = Draw.begin(graphics);
        double middle = getWidth() / 2.0, y = top(), width = anvilWidth();
        g.setColor(Theme.PAPER);
        g.fillRect(0, 0, getWidth(), getHeight());
        glow.paint(g, middle, y + width * Anvil.RATIO * .6, width * 1.25);
        Anvil.paint(g, middle, y, width);
        sparks.paint(g, middle, y, width);

        y += width * Anvil.RATIO + 30;
        Text.drawCentered(g, TITLE, title, Theme.BRIGHT, middle, y + Text.height(title) / 2.0);
        y += Text.height(title) + 6;
        int line = Text.height(body) + 2;
        for (String text : Text.wrap(message(), body, textWidth())) {
            Text.drawCentered(g, text, body, Theme.TEXT, middle, y + line / 2.0);
            y += line;
        }
        Text.drawCentered(g, Text.elide(breakdown(), small, textWidth()), small, Theme.MUTED, middle, y + 6 + Text.height(small) / 2.0);
        g.dispose();
    }
}
