package toni.missingmodschecker.ui;

import toni.missingmodschecker.Log;

import javax.swing.AbstractAction;
import javax.swing.JButton;
import javax.swing.JRootPane;
import javax.swing.KeyStroke;
import javax.swing.LayoutFocusTraversalPolicy;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.awt.event.ActionEvent;
import java.awt.event.InputEvent;
import java.awt.event.MouseAdapter;
import java.util.List;
import java.util.stream.Collectors;

/** Panel over the page for things the player has to open themselves, with links or a path to copy. */
final class CopyPanel extends Painted {
    record Item(String name, String text) {}

    private static final int PAD = 24, RADIUS = 11;

    private final String title, help;
    private final Font big = Theme.strong(18), body = Theme.regular(14);
    private final Card card;
    private final Button close, copy;
    private final Rectangle panel = new Rectangle();
    private Component focusBefore;
    private Runnable focusElsewhere;
    private JButton defaultBefore;

    CopyPanel(String title, String help, String copyLabel, List<Item> items) {
        this.title = title;
        this.help = help;
        Rows rows = new Rows(Row.height());
        for (Item item : items) rows.add(new ItemRow(item));
        card = new Card(rows, Theme.SURFACE);
        close = new Button("Close", null, Button.Look.SECONDARY, 38, this::close).minWidth(96);
        copy = copyButton(copyLabel, Button.Look.PRIMARY, 38, items.stream().map(Item::text).collect(Collectors.joining(System.lineSeparator())));
        copy.minWidth(copy.getPreferredSize().width); // so it doesn't shrink to "Copied"
        add(card);
        add(close);
        add(copy);

        // Keeps clicks and the Tab key off the page below.
        addMouseListener(new MouseAdapter() {});
        addMouseMotionListener(new MouseAdapter() {});
        addMouseWheelListener(InputEvent::consume);
        setFocusCycleRoot(true);
        setFocusTraversalPolicy(new LayoutFocusTraversalPolicy());
        getInputMap(WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).put(KeyStroke.getKeyStroke("ESCAPE"), "close");
        getActionMap().put("close", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                close();
            }
        });
    }

    /** The runnable moves the focus when the component that had it can't take it back. */
    void open(JRootPane root, Runnable focusElsewhere) {
        this.focusElsewhere = focusElsewhere;
        focusBefore = SwingUtilities.getWindowAncestor(root).getMostRecentFocusOwner(); // also while the player is in another window
        defaultBefore = root.getDefaultButton();
        if (root.getGlassPane() instanceof CopyPanel old && old.isVisible()) {
            focusBefore = old.focusBefore;
            defaultBefore = old.defaultBefore;
        }
        root.setGlassPane(this);
        setVisible(true);
        root.setDefaultButton(copy);
        root.validate();
        copy.requestFocusInWindow();
    }

    void close() {
        if (!isVisible()) return;
        setVisible(false);
        JRootPane root = SwingUtilities.getRootPane(this);
        root.setDefaultButton(defaultBefore);
        if (focusBefore != null && focusBefore.isShowing() && focusBefore.isEnabled()) focusBefore.requestFocusInWindow();
        else focusElsewhere.run();
    }

    private static Button copyButton(String label, Button.Look look, int height, String text) {
        Button[] self = new Button[1];
        Timer back = new Timer(1800, e -> self[0].set(label, Icon.COPY));
        back.setRepeats(false);
        self[0] = new Button(label, Icon.COPY, look, height, () -> {
            try {
                Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(text), null);
                self[0].set(label.isEmpty() ? "" : "Copied", Icon.CHECK);
                back.restart();
            } catch (IllegalStateException e) { // another program holds the clipboard
                Log.warn("Couldn't copy to the clipboard", e);
            }
        });
        return self[0];
    }

    @Override
    String describe() {
        return title + ". " + help;
    }

    private int line() {
        return Text.height(body) + 1;
    }

    @Override
    public void doLayout() {
        int width = Math.min(560, getWidth() - 40), inner = width - PAD * 2;
        int text = PAD + Text.height(big) + 5 + Text.wrap(help, body, inner).size() * line() + 16;
        Dimension copySize = copy.getPreferredSize(), closeSize = close.getPreferredSize();
        int below = 18 + copySize.height - Button.RING * 2 + PAD;
        // At most four and a half rows. The half one shows that there is more.
        int list = Math.min(card.fullHeight(), Math.min(Row.height() * 9 / 2, getHeight() - 32 - text - below));
        int height = text + list + below;
        panel.setBounds((getWidth() - width) / 2, (getHeight() - height) / 2, width, height);
        card.setBounds(panel.x + PAD, panel.y + text, inner, list);
        int y = panel.y + text + list + 18 - Button.RING, right = panel.x + width - PAD + Button.RING;
        copy.setBounds(right - copySize.width, y, copySize.width, copySize.height);
        close.setBounds(copy.getX() - 10 + Button.RING * 2 - closeSize.width, y, closeSize.width, closeSize.height);
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g = Draw.begin(graphics);
        g.setColor(Theme.BACKDROP);
        g.fillRect(0, 0, getWidth(), getHeight());
        Draw.box(g, Theme.SURFACE, Theme.CONTROL_EDGE, panel.x, panel.y, panel.width, panel.height, RADIUS);
        double x = panel.x + PAD, y = panel.y + PAD;
        Text.draw(g, title, big, Theme.BRIGHT, x, y + Text.height(big) / 2.0);
        y += Text.height(big) + 5;
        for (String text : Text.wrap(help, body, panel.width - PAD * 2)) {
            Text.draw(g, text, body, Theme.MUTED, x, y + line() / 2.0);
            y += line();
        }
        g.dispose();
    }

    private static final class ItemRow extends Painted {
        private static final int PAD = 14;
        private final Item item;
        private final Button copy;
        private final Font name = Theme.strong(14), small = Theme.regular(13);

        ItemRow(Item item) {
            this.item = item;
            copy = copyButton("", Button.Look.QUIET, 30, item.text).named("Copy: " + item.name);
            copy.setToolTipText("Copy");
            setToolTipText(item.text);
            setOpaque(true);
            add(copy);
        }

        @Override
        String describe() {
            return item.name + ", " + item.text;
        }

        @Override
        public void doLayout() {
            Dimension size = copy.getPreferredSize();
            boolean bar = getWidth() < getParent().getParent().getParent().getWidth();
            copy.setBounds(getWidth() - (bar ? 0 : 6) - size.width, (getHeight() - size.height) / 2, size.width, size.height);
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            Graphics2D g = Draw.begin(graphics);
            g.setColor(Theme.SURFACE);
            g.fillRect(0, 0, getWidth(), getHeight());
            if (getY() > 0) Draw.line(g, Theme.LINE, 0, 0, getWidth());
            double room = copy.getX() - PAD - 8, top = (getHeight() - Text.height(name) - Text.height(small) - 1) / 2.0;
            Text.draw(g, Text.elide(item.name, name, room), name, Theme.TEXT, PAD, top + Text.height(name) / 2.0);
            Text.draw(g, Text.elideMiddle(item.text.replaceFirst("^https?://(www\\.)?", ""), small, room), small, Theme.ACCENT_INK, PAD,
                top + Text.height(name) + 1 + Text.height(small) / 2.0);
            g.dispose();
        }
    }
}
