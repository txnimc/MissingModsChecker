package toni.missingmodschecker.ui;

import toni.missingmodschecker.ui.CopyPanel.Item;
import toni.missingmodschecker.ui.Entry.State;

import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.Timer;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.EventQueue;
import java.awt.Image;
import java.awt.Insets;
import java.awt.Rectangle;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.lang.reflect.InvocationTargetException;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CountDownLatch;
import java.util.stream.Stream;

/** The window: the list until every file is in, then the finished page. */
public final class MissingFilesWindow extends JFrame {
    private final Model model;
    private final CountDownLatch closed = new CountDownLatch(1);
    private final Controller controller;
    private final Actions actions;
    private final ListPage list;
    private CopyPanel panel;

    /** Shows the window and waits until the player closes it. Throws when this computer can't show windows. */
    public static void open(List<Entry> missing, Path modsFolder, Path downloads) throws Throwable {
        System.setProperty("apple.awt.application.appearance", "NSAppearanceNameDarkAqua");
        MissingFilesWindow[] window = new MissingFilesWindow[1];
        try {
            EventQueue.invokeAndWait(() -> {
                window[0] = new MissingFilesWindow(new Model(missing), modsFolder, downloads);
                window[0].present();
            });
        } catch (InvocationTargetException e) {
            throw e.getCause();
        }
        window[0].closed.await();
        window[0].controller.stop();
    }

    MissingFilesWindow(Model model, Path modsFolder, Path downloads) {
        super("Missing Mods Checker");
        this.model = model;
        controller = new Controller(model, modsFolder, downloads, this);
        actions = controller;
        list = new ListPage(model, actions);

        JPanel content = new JPanel(new BorderLayout());
        content.setBackground(Theme.PAPER);
        content.setPreferredSize(new Dimension(760, 640));
        content.add(list);
        setContentPane(content);
        setBackground(Theme.PAPER);
        getRootPane().setDefaultButton(list.main);
        setIconImages(Stream.of(16, 24, 32, 48, 64, 128, 256).map(Draw::logo).filter(Objects::nonNull).map(i -> (Image) i).toList());
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);

        model.listen((entry, stateChanged) -> {
            list.changed(entry, stateChanged);
            if (stateChanged && model.finished()) finishSoon();
        });
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowActivated(WindowEvent e) {
                Motion.setActive(true);
                repaint(); // restarts what was waiting for the player to come back
            }

            @Override
            public void windowDeactivated(WindowEvent e) {
                Motion.setActive(false);
            }

            @Override
            public void windowClosed(WindowEvent e) {
                Motion.setActive(false);
                closed.countDown();
            }
        });

        pack();
        Insets insets = getInsets();
        Rectangle screen = getGraphicsConfiguration().getBounds();
        Insets bars = getToolkit().getScreenInsets(getGraphicsConfiguration());
        setMinimumSize(new Dimension(560 + insets.left + insets.right, 480 + insets.top + insets.bottom));
        setSize(Math.min(getWidth(), screen.width - bars.left - bars.right), Math.min(getHeight(), screen.height - bars.top - bars.bottom));
        setLocationRelativeTo(null);
    }

    private void present() {
        DarkTitleBar.apply(this, Theme.PAPER, Theme.TEXT);
        try {
            dockIcon(Draw.logo(256));
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {} // only the Dock icon
        setVisible(true);
        controller.start();
        toFront();
        list.main.requestFocusInWindow();
    }

    /** Through reflection, because Java 8 (Minecraft 1.16.5) has no Taskbar, but a class of Apple's for the same. */
    private static void dockIcon(Image icon) throws ReflectiveOperationException {
        if (!System.getProperty("os.name", "").startsWith("Mac")) return;
        boolean java8 = System.getProperty("java.version", "").startsWith("1.");
        Class<?> dock = Class.forName(java8 ? "com.apple.eawt.Application" : "java.awt.Taskbar");
        Object instance = dock.getMethod(java8 ? "getApplication" : "getTaskbar").invoke(null);
        dock.getMethod(java8 ? "setDockIconImage" : "setIconImage", Image.class).invoke(instance, icon);
    }

    /** Gives the last row a moment to turn green. */
    private void finishSoon() {
        Timer pause = new Timer(Motion.isActive() ? 900 : 1, e -> finish());
        pause.setRepeats(false);
        pause.start();
    }

    void finish() {
        if (panel != null) panel.close();
        FinishedPage page = new FinishedPage(model, actions);
        getContentPane().removeAll();
        getContentPane().add(page);
        getRootPane().setDefaultButton(page.close);
        validate();
        repaint();
        page.close.requestFocusInWindow();
    }

    void showFailedLinks() {
        List<Entry> failed = model.entries.stream().filter(e -> e.state == State.FAILED).toList();
        if (failed.isEmpty()) return;
        List<Item> links = failed.stream().filter(e -> !e.link.isEmpty()).map(e -> new Item(e.name, e.link)).toList();
        if (links.isEmpty()) {
            showWithoutLinks(failed);
            return;
        }
        boolean one = links.size() == 1;
        show(new CopyPanel("Your browser didn't open",
            one ? "Copy this link and open it in any browser. Save the file to your Downloads folder and we'll do the rest."
                : "Copy these links and open them in any browser. Save the files to your Downloads folder and we'll do the rest.",
            one ? "Copy link" : "Copy links", links));
    }

    private void showWithoutLinks(List<Entry> entries) {
        boolean one = entries.size() == 1;
        show(new CopyPanel(one ? "This file has no link" : "These files have no link",
            one ? "Ask the pack's author where to get it. Save the file to your Downloads folder and we'll do the rest."
                : "Ask the pack's author where to get them. Save the files to your Downloads folder and we'll do the rest.",
            one ? "Copy name" : "Copy names", entries.stream().map(e -> new Item(e.kind.label, e.name)).toList()));
    }

    void showFolder(Path folder) {
        show(new CopyPanel("We couldn't open the mods folder", "Copy where it is and open it in your file manager.", "Copy path",
            List.of(new Item("Mods folder", folder.toAbsolutePath().toString()))));
    }

    private void show(CopyPanel next) {
        next.open(getRootPane(), list::focusButton);
        panel = next;
    }
}
