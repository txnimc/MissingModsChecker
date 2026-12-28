package toni.missingmodschecker.ui;

import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JToolTip;
import javax.swing.KeyStroke;
import javax.swing.border.EmptyBorder;
import javax.swing.plaf.basic.BasicButtonUI;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.event.ActionEvent;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;

/** Flat button. {@link #RING} pixels around the visible shape are kept free for the focus ring. */
final class Button extends JButton {
    enum Look { PRIMARY, SECONDARY, QUIET }

    static final int RING = 3;
    private static final int ICON = 16, ICON_GAP = 8;
    /** Only people who move with Tab get to see the focus ring. */
    static boolean keyboard;

    private final Look look;
    private final int height;
    private final Motion.Step fade = this::fade;
    private Icon icon;
    private double hover;
    private int minWidth;
    private long ignoreUntil;
    private boolean wasPressed, ignorePress;

    Button(String text, Icon icon, Look look, int height, Runnable action) {
        super(text);
        this.icon = icon;
        this.look = look;
        this.height = height;
        setFont(Theme.strong(height > 34 ? 14 : 13.5f));
        setOpaque(false);
        setContentAreaFilled(false);
        setBorder(new EmptyBorder(0, 0, 0, 0));
        setRolloverEnabled(true);
        addActionListener(e -> action.run());
        getModel().addChangeListener(e -> {
            if (getModel().isPressed() && !wasPressed) ignorePress = System.nanoTime() < ignoreUntil;
            wasPressed = getModel().isPressed();
            repaint();
            if (hover != hoverTarget()) Motion.run(fade);
        });
        addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                keyboard = false;
            }
        });
        addFocusListener(new FocusAdapter() {
            @Override
            public void focusGained(FocusEvent e) {
                if (e.toString().contains("cause=TRAVERSAL")) { // Java 8 has no getCause, but its text tells the cause too
                    keyboard = true;
                    if (getParent() instanceof JComponent row) row.scrollRectToVisible(new Rectangle(0, 0, row.getWidth(), row.getHeight()));
                }
                repaint();
            }

            @Override
            public void focusLost(FocusEvent e) {
                repaint();
            }
        });
        // Enter as well as Space presses the focused button, whatever the look and feel says.
        for (String key : new String[] {"ENTER", "SPACE"}) {
            getInputMap().put(KeyStroke.getKeyStroke(key), "pressed");
            getInputMap().put(KeyStroke.getKeyStroke("released " + key), "released");
        }
    }

    Button minWidth(int width) {
        minWidth = width;
        return this;
    }

    Button named(String name) {
        getAccessibleContext().setAccessibleName(name);
        return this;
    }

    void set(String text, Icon icon) {
        this.icon = icon;
        setText(text);
        revalidate();
        repaint();
    }

    /** Presses that start in this time do nothing. They were meant for what was here before. */
    void ignorePressesFor(int millis) {
        ignoreUntil = System.nanoTime() + millis * 1_000_000L;
    }

    @Override
    protected void fireActionPerformed(ActionEvent event) {
        if (!ignorePress) super.fireActionPerformed(event);
    }

    private double hoverTarget() {
        return isEnabled() && getModel().isRollover() ? 1 : 0;
    }

    private boolean fade(double seconds) {
        hover = Motion.towards(hover, hoverTarget(), seconds / .12);
        repaint();
        return hover != hoverTarget();
    }

    @Override
    public void updateUI() {
        setUI(new BasicButtonUI());
    }

    @Override
    public JToolTip createToolTip() {
        return new Tip(this);
    }

    static int widthFor(String text, Font font) {
        return (int) Math.ceil(Text.width(text, font)) + 30 + RING * 2;
    }

    @Override
    public Dimension getPreferredSize() {
        int tall = height + RING * 2;
        if (getText().isEmpty()) return new Dimension(tall, tall);
        int width = widthFor(getText(), getFont()) + (icon == null ? 0 : ICON + ICON_GAP);
        return new Dimension(Math.max(minWidth, width), tall);
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g = Draw.begin(graphics);
        boolean pressed = getModel().isArmed() && getModel().isPressed();
        double w = getWidth() - RING * 2, h = getHeight() - RING * 2;
        Color ink;
        if (!isEnabled()) {
            Draw.box(g, Theme.CONTROL, Theme.LINE_STRONG, RING, RING, w, h, 6);
            ink = Theme.MUTED;
        } else if (look == Look.PRIMARY) {
            Draw.box(g, pressed ? Theme.mix(Theme.ACCENT, Color.BLACK, .12) : Theme.mix(Theme.ACCENT, Theme.ACCENT_HI, hover), null, RING, RING, w, h, 6);
            ink = Theme.PAPER;
        } else if (look == Look.SECONDARY) {
            Draw.box(g, pressed ? Theme.SURFACE : Theme.mix(Theme.CONTROL, Theme.CONTROL_HI, hover), Theme.CONTROL_EDGE, RING, RING, w, h, 6);
            ink = Theme.mix(Theme.TEXT, Theme.BRIGHT, hover);
        } else {
            if (hover > 0) Draw.box(g, Theme.alpha(Theme.CONTROL_HI, pressed ? .6 : hover), null, RING, RING, w, h, 6);
            ink = Theme.mix(Theme.MUTED, Theme.BRIGHT, hover);
        }

        double text = getText().isEmpty() ? 0 : Text.width(getText(), getFont());
        double content = text + (icon == null ? 0 : ICON) + (icon == null || text == 0 ? 0 : ICON_GAP);
        double x = (getWidth() - content) / 2, middle = getHeight() / 2.0;
        if (icon != null) icon.paint(g, x + ICON / 2.0, middle, ICON, ink, 1.5);
        if (text > 0) Text.draw(g, getText(), getFont(), ink, x + content - text, middle);

        if (isFocusOwner() && keyboard) {
            g.setColor(Theme.ACCENT_INK);
            g.setStroke(new BasicStroke(2));
            g.draw(new RoundRectangle2D.Double(1, 1, getWidth() - 2, getHeight() - 2, 16, 16));
        }
        g.dispose();
    }
}
