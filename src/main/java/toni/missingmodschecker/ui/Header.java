package toni.missingmodschecker.ui;

import toni.missingmodschecker.ui.Entry.State;

import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.util.ArrayList;
import java.util.List;

/** What is wrong, what to do about it, and how far along it is. */
final class Header extends Painted {
    static final int PAD = 28;
    private static final int LOGO = 48, TEXT = PAD + LOGO + 14;
    private static final String START = "The pack isn't allowed to include them, so your game can't start yet. Press Download all and we'll put them in the right place.";
    private static final String START_ONE = "The pack isn't allowed to include it, so your game can't start yet. Press Download and we'll put it in the right place.";
    private static final String BROWSER = "Press Download on each page that opened in your browser. We'll spot the files in your Downloads folder and move them into place.";
    private static final String BROWSER_ONE = "Press Download on the page that opened in your browser. We'll spot the file in your Downloads folder and move it into place.";

    private final Model model;
    private final Font title = Theme.strong(22), body = Theme.regular(14), count = Theme.strong(13), small = Theme.regular(13);
    private int barY;
    private boolean tight;

    Header(Model model) {
        this.model = model;
    }

    private String headline() {
        int left = model.entries.size() - model.installed();
        if (left == 0) return model.entries.size() == 1 ? "Your file is in" : "All files are in"; // until the finished page comes
        String files = left == 1 ? "1 file" : left + " files";
        return model.untouched() ? "Your modpack is missing " + files : files + " to go";
    }

    private String help() {
        if (model.finished()) return "Everything is in place.";
        boolean one = model.entries.size() - model.installed() == 1;
        if (model.untouched()) return one ? START_ONE : START;
        int pages = model.count(State.BROWSER);
        if (pages > 0 && model.idle() == 0) return pages == 1 ? BROWSER_ONE : BROWSER;
        if (pages > 0) {
            return "Press Download on " + (pages == 1 ? "the page" : "each page") + " in your browser, then come back and "
                + (model.onlyRetries() ? "try the rest again." : "download the rest.");
        }
        if (model.onlyRetries()) {
            return "Try again, or save the " + (one ? "file" : "files") + " to your Downloads folder yourself and we'll do the rest.";
        }
        if (model.idle() > 0) return one ? "Download the last one and we'll put it in the right place." : "Download the others and we'll put them in the right place.";
        return "Hang on, we're downloading " + (one ? "it" : "them") + " for you.";
    }

    private String installed() {
        return model.installed() + " of " + model.entries.size() + " installed";
    }

    private String summary() {
        List<String> parts = new ArrayList<>();
        if (model.count(State.DOWNLOADING) > 0) parts.add(model.count(State.DOWNLOADING) + " downloading");
        if (model.count(State.BROWSER) > 0) parts.add(model.count(State.BROWSER) + " in your browser");
        if (model.count(State.FAILED) > 0) parts.add(model.count(State.FAILED) + " to try again");
        return String.join(", ", parts);
    }

    @Override
    String describe() {
        return headline() + ". " + help() + " " + installed() + ". " + summary();
    }

    private int helpLine() {
        return Text.height(body) + 1;
    }

    /** Room for the longest help text, so the list doesn't jump when the text changes. */
    int heightFor(int width, boolean tight) {
        this.tight = tight;
        int lines = Math.max(Text.wrap(START, body, width - TEXT - PAD).size(), Text.wrap(BROWSER, body, width - TEXT - PAD).size());
        int top = tight ? 14 : 24;
        barY = Math.max(top + LOGO, top - 3 + Text.height(title) + 3 + lines * helpLine()) + (tight ? 10 : 16);
        return barY + ProgressBar.HEIGHT + (tight ? 7 : 9) + Text.height(count) + (tight ? 8 : 12);
    }

    void repaintBar() {
        repaint(PAD, barY, getWidth() - PAD * 2, ProgressBar.HEIGHT);
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g = Draw.begin(graphics);
        int top = tight ? 14 : 24, width = getWidth();
        Draw.logo(g, PAD, top, LOGO);

        double y = top - 3;
        Text.draw(g, Text.elide(headline(), title, width - TEXT - PAD), title, Theme.BRIGHT, TEXT, y + Text.height(title) / 2.0);
        y += Text.height(title) + 3;
        for (String line : Text.wrap(help(), body, width - TEXT - PAD)) {
            Text.draw(g, line, body, Theme.MUTED, TEXT, y + helpLine() / 2.0);
            y += helpLine();
        }

        ProgressBar.paint(g, model, PAD, barY, width - PAD * 2);

        double line = barY + ProgressBar.HEIGHT + (tight ? 7 : 9) + Text.height(count) / 2.0;
        Text.draw(g, installed(), count, Theme.TEXT, PAD, line);
        String summary = summary();
        if (Text.width(installed(), count) + 24 + Text.width(summary, small) <= width - PAD * 2) {
            Text.drawRight(g, summary, small, Theme.MUTED, width - PAD, line);
        }
        g.dispose();
    }
}
