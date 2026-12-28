package toni.missingmodschecker.ui;

import javax.accessibility.AccessibleContext;
import javax.accessibility.AccessibleRole;
import javax.swing.JComponent;
import javax.swing.JToolTip;

/** A component that paints its own text, and still tells it to screen readers. */
abstract class Painted extends JComponent {
    abstract String describe();

    @Override
    public AccessibleContext getAccessibleContext() {
        if (accessibleContext == null) {
            accessibleContext = new AccessibleJComponent() {
                @Override
                public AccessibleRole getAccessibleRole() {
                    return AccessibleRole.LABEL;
                }

                @Override
                public String getAccessibleName() {
                    return describe();
                }
            };
        }
        return accessibleContext;
    }

    @Override
    public JToolTip createToolTip() {
        return new Tip(this);
    }
}
