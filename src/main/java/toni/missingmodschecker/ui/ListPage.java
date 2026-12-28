package toni.missingmodschecker.ui;

import toni.missingmodschecker.ui.Entry.State;

import javax.swing.SwingUtilities;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.KeyboardFocusManager;
import java.awt.geom.Ellipse2D;
import java.util.HashMap;
import java.util.Map;

/** The working page: header, list of files, and the bar with the main button. */
final class ListPage extends Painted {
    private static final int PAD = Header.PAD, GAP = 10, WATCH_TEXT = PAD + 30;
    private static final String WATCHING = "Watching your Downloads folder", HELP = "Saved files install by themselves";
    private static final String FOLDER = "Open mods folder";

    private final Model model;
    private final Header header;
    private final Rows rows = new Rows(Row.height());
    private final Map<Entry, Row> rowOf = new HashMap<>();
    private final Card card;
    private final Button folder;
    final Button main;
    private final Font strong = Theme.strong(13), small = Theme.regular(12.5f);
    private final int fullFolder;
    private boolean showWatching;

    ListPage(Model model, Actions actions) {
        this.model = model;
        header = new Header(model);
        for (Entry entry : model.entries) {
            Row row = new Row(entry, actions::download, header::repaintBar);
            rowOf.put(entry, row);
            rows.add(row);
        }
        card = new Card(rows, Theme.PAPER);
        folder = new Button(FOLDER, Icon.FOLDER, Button.Look.SECONDARY, 38, actions::openModsFolder).named(FOLDER);
        fullFolder = folder.getPreferredSize().width;
        main = new Button("", null, Button.Look.PRIMARY, 38, actions::downloadAll);
        setOpaque(true);
        add(header);
        add(card);
        add(folder);
        add(main);
        refreshMain();
    }

    void changed(Entry entry, boolean stateChanged) {
        rowOf.get(entry).refresh(stateChanged);
        if (!stateChanged) return;
        header.repaint();
        refreshMain();
        if (entry.state == State.INSTALLED) follow();
    }

    private void refreshMain() {
        int idle = model.idle(), pages = model.count(State.BROWSER);
        boolean hadFocus = main.isFocusOwner();
        main.setEnabled(idle > 0);
        if (model.finished()) main.set("Done", null);
        else if (idle == 0) main.set(pages == 0 ? "Downloading" : pages == 1 ? "Waiting for the file" : "Waiting for files", null);
        else if (model.entries.size() == 1) main.set(model.untouched() ? "Download" : "Try again", Icon.DOWNLOAD);
        else main.set((model.untouched() ? "Download all (" : model.onlyRetries() ? "Try again (" : "Download the rest (") + idle + ")", Icon.DOWNLOAD);
        if (hadFocus && idle == 0) folder.requestFocusInWindow(); // a disabled button would keep the keyboard stuck
    }

    /** Puts the keyboard on a button that works. */
    void focusButton() {
        (main.isEnabled() ? main : folder).requestFocusInWindow();
    }

    /** When a file lands, brings up the first one that isn't done, unless the player is busy in the list. */
    private void follow() {
        Component focus = KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();
        if (card.scroller.getMousePosition(true) != null || focus != null && SwingUtilities.isDescendingFrom(focus, rows)) return;
        int done = 0;
        while (done < model.entries.size() && model.entries.get(done).state == State.INSTALLED) done++;
        double wanted = (done - 1.5) * rows.rowHeight; // the last finished one stays half in view
        if (wanted > card.scroller.position()) card.scroller.glideTo(wanted);
    }

    @Override
    String describe() {
        return WATCHING + ". " + HELP;
    }

    private boolean isTight() {
        return getHeight() < 560;
    }

    private int footer() {
        return isTight() ? 58 : 70;
    }

    @Override
    public void doLayout() {
        int w = getWidth(), h = getHeight(), bottom = h - footer(), top = header.heightFor(w, isTight());
        header.setBounds(0, 0, w, top);
        card.setBounds(PAD, top, w - PAD * 2, Math.min(card.fullHeight(), bottom - top - (isTight() ? 12 : 18)));

        Dimension size = main.getPreferredSize();
        int y = bottom + (h - bottom - size.height + 1) / 2, x = w - PAD + Button.RING - size.width;
        main.setBounds(x, y, size.width, size.height);

        // First the folder button shrinks to its icon, then the text about the Downloads folder goes.
        double watching = WATCH_TEXT + Math.max(Text.width(WATCHING, strong), Text.width(HELP, small)) + 20;
        boolean fits = x - GAP - fullFolder >= watching;
        String label = fits ? FOLDER : "";
        if (!folder.getText().equals(label)) { // only then, because a new text asks for a new layout
            folder.set(label, Icon.FOLDER);
            folder.setToolTipText(fits ? null : FOLDER);
        }
        size = folder.getPreferredSize();
        folder.setBounds(x - GAP + Button.RING * 2 - size.width, y, size.width, size.height);
        showWatching = folder.getX() >= watching;
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g = Draw.begin(graphics);
        int top = getHeight() - footer();
        double middle = top + footer() / 2.0;
        g.setColor(Theme.PAPER);
        g.fillRect(0, 0, getWidth(), top);
        g.setColor(Theme.SURFACE);
        g.fillRect(0, top, getWidth(), footer());
        Draw.line(g, Theme.LINE, 0, top, getWidth());

        Icon.FOLDER.paint(g, PAD + 9, middle, 20, Theme.MUTED, 1.5);
        g.setColor(Theme.SURFACE);
        g.fill(new Ellipse2D.Double(PAD + 10, middle, 12, 12));
        g.setColor(Theme.OK);
        g.fill(new Ellipse2D.Double(PAD + 12, middle + 2, 8, 8));
        if (showWatching) {
            Text.draw(g, WATCHING, strong, Theme.TEXT, WATCH_TEXT, middle - 9);
            Text.draw(g, HELP, small, Theme.MUTED, WATCH_TEXT, middle + 9);
        }
        g.dispose();
    }
}
