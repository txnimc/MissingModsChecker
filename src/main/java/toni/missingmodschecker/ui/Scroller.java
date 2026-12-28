package toni.missingmodschecker.ui;

import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JScrollBar;
import javax.swing.JScrollPane;
import javax.swing.JViewport;
import javax.swing.plaf.basic.BasicScrollBarUI;
import javax.swing.plaf.basic.BasicScrollPaneUI;
import java.awt.Adjustable;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.event.MouseWheelEvent;

/** Scroll pane with a slim bar and smooth wheel steps. */
final class Scroller extends JScrollPane {
    static final int BAR = 12;
    private final int step;
    private final Motion.Step glide = this::glide;
    private double target;

    Scroller(Rows view) {
        super(view, VERTICAL_SCROLLBAR_AS_NEEDED, HORIZONTAL_SCROLLBAR_NEVER);
        step = view.rowHeight;
        setBorder(null);
        getViewport().setBackground(Theme.SURFACE);
        // Moving the old pixels would drag along the fade that the card paints over them.
        getViewport().setScrollMode(JViewport.SIMPLE_SCROLL_MODE);
        JScrollBar bar = new JScrollBar(Adjustable.VERTICAL) {
            @Override
            public void updateUI() {
                setUI(new SlimBar());
            }
        };
        bar.setPreferredSize(new Dimension(BAR, 0));
        bar.setFocusable(false);
        setVerticalScrollBar(bar);
        setWheelScrollingEnabled(false);
        addMouseWheelListener(this::wheel);
    }

    @Override
    public void updateUI() {
        setUI(new BasicScrollPaneUI());
    }

    int position() {
        return getVerticalScrollBar().getValue();
    }

    int end() {
        JScrollBar bar = getVerticalScrollBar();
        return Math.max(0, bar.getMaximum() - bar.getVisibleAmount());
    }

    private void wheel(MouseWheelEvent e) {
        double turn = e.getPreciseWheelRotation();
        if (turn != Math.rint(turn)) { // a touchpad already sends smooth steps
            getVerticalScrollBar().setValue((int) Math.round(position() + turn * step));
            target = position();
        } else {
            glideTo((Motion.isRunning(glide) ? target : position()) + turn * step * 2);
        }
    }

    void glideTo(double value) {
        target = Math.max(0, Math.min(end(), value));
        Motion.run(glide);
    }

    private boolean glide(double seconds) {
        JScrollBar bar = getVerticalScrollBar();
        if (bar.getValueIsAdjusting()) return false;
        target = Math.min(end(), target); // the window can grow meanwhile
        double left = target - bar.getValue(), move = left * Math.min(1, seconds * 16);
        bar.setValue(bar.getValue() + (int) (Math.abs(move) < 1 ? Math.signum(Math.round(left)) : Math.round(move)));
        return Math.abs(target - bar.getValue()) >= 1;
    }

    private static final class SlimBar extends BasicScrollBarUI {
        @Override
        protected JButton createDecreaseButton(int orientation) {
            return nothing();
        }

        @Override
        protected JButton createIncreaseButton(int orientation) {
            return nothing();
        }

        private static JButton nothing() {
            JButton button = new JButton();
            button.setPreferredSize(new Dimension());
            button.setFocusable(false);
            return button;
        }

        @Override
        protected Dimension getMinimumThumbSize() {
            return new Dimension(BAR, 40);
        }

        @Override
        protected void paintTrack(Graphics g, JComponent c, Rectangle area) {
            g.setColor(Theme.SURFACE);
            g.fillRect(area.x, area.y, area.width, area.height);
        }

        @Override
        protected void paintThumb(Graphics graphics, JComponent c, Rectangle area) {
            Graphics2D g = Draw.begin(graphics);
            Color color = isDragging || isThumbRollover() ? Theme.FAINT : new Color(0x4A4C4E);
            Draw.box(g, color, null, area.x + 3, area.y + 4, 6, area.height - 8, 3);
            g.dispose();
        }
    }
}
