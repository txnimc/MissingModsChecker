package toni.missingmodschecker.ui;

import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JToolTip;
import javax.swing.border.EmptyBorder;
import javax.swing.plaf.basic.BasicToolTipUI;

final class Tip extends JToolTip {
    Tip(JComponent owner) {
        putClientProperty("html.disable", true); // names come from the pack's config
        setComponent(owner);
        setFont(Theme.regular(13));
        setBackground(Theme.CONTROL);
        setForeground(Theme.TEXT);
        setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(Theme.CONTROL_EDGE), new EmptyBorder(5, 8, 6, 8)));
    }

    @Override
    public void updateUI() {
        setUI(new BasicToolTipUI());
    }
}
