package toni.missingmodschecker.ui;

import javax.swing.JComponent;
import javax.swing.Scrollable;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Rectangle;

/** Stacks its children, all with the same height and as wide as the list. */
final class Rows extends JComponent implements Scrollable {
    final int rowHeight;

    Rows(int rowHeight) {
        this.rowHeight = rowHeight;
    }

    @Override
    public void doLayout() {
        int y = 0;
        for (Component child : getComponents()) {
            child.setBounds(0, y, getWidth(), rowHeight);
            y += rowHeight;
        }
    }

    @Override
    public Dimension getPreferredSize() {
        return new Dimension(100, getComponentCount() * rowHeight);
    }

    @Override
    public Dimension getPreferredScrollableViewportSize() {
        return getPreferredSize();
    }

    @Override
    public int getScrollableUnitIncrement(Rectangle visible, int orientation, int direction) {
        return rowHeight;
    }

    @Override
    public int getScrollableBlockIncrement(Rectangle visible, int orientation, int direction) {
        return Math.max(rowHeight, visible.height - rowHeight);
    }

    @Override
    public boolean getScrollableTracksViewportWidth() {
        return true;
    }

    @Override
    public boolean getScrollableTracksViewportHeight() {
        return false;
    }
}
