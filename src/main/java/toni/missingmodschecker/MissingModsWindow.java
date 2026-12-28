package toni.missingmodschecker;

import javax.imageio.ImageIO;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.plaf.basic.BasicScrollBarUI;
import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.datatransfer.StringSelection;
import java.io.File;
import java.io.IOException;
import java.net.URI;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;


public final class MissingModsWindow {
    private static final org.apache.logging.log4j.Logger LOGGER = MissingModsChecker.LOGGER;

    private final JFrame frame;
    private final Image icon;

    private final JLabel titleLabel;
    private final JLabel subtitleLabel;
    private final JPanel listPanel;      // holds the individual mod rows
    private final JPanel centerContainer; // swappable: scroll list <-> completion view
    private final JPanel footer;

    private final Map<MissingModsChecker.RequiredMod, JComponent> rows = new LinkedHashMap<>();
    private ModDownloadWatcher watcher;

    public static MissingModsWindow open(List<MissingModsChecker.RequiredMod> missingMods) throws Exception {
        System.setProperty("awt.useSystemAAFontSettings", "lcd");
        System.setProperty("swing.aatext", "true");
        UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());

        MissingModsWindow window = new MissingModsWindow(missingMods);
        window.startWatcher(missingMods);

        window.frame.setLocationRelativeTo(null);
        window.frame.setVisible(true);
        window.frame.requestFocus();

        synchronized (window) {
            while (window.frame.isDisplayable()) {
                window.wait(1000);
            }
        }

        return window;
    }

    private MissingModsWindow(List<MissingModsChecker.RequiredMod> missingMods) throws IOException {
        frame = new JFrame("Missing Mods");
        frame.setDefaultCloseOperation(WindowConstants.EXIT_ON_CLOSE);
        frame.setLayout(new BorderLayout());
        frame.setMinimumSize(new Dimension(560, 580));

        var iconStream = MissingModsWindow.class.getClassLoader()
            .getResourceAsStream("assets/missingmodschecker/textures/mod_logo.png");

        icon = iconStream != null ? ImageIO.read(iconStream) : null;
        if (icon != null) frame.setIconImage(icon);

        JPanel header = new JPanel(new BorderLayout(16, 0));
        header.setBackground(new Color(230, 230, 230));
        header.setBorder(new EmptyBorder(20, 20, 20, 20));

        if (icon != null) {
            JLabel iconLabel = new JLabel(new ImageIcon(icon.getScaledInstance(48, 48, Image.SCALE_SMOOTH)));
            header.add(iconLabel, BorderLayout.WEST);
        }

        JPanel textPanel = new JPanel();
        textPanel.setLayout(new BoxLayout(textPanel, BoxLayout.Y_AXIS));
        textPanel.setOpaque(false);

        titleLabel = new JLabel("Your modpack is missing the following mods");
        titleLabel.setFont(titleLabel.getFont().deriveFont(Font.BOLD, 18f));

        subtitleLabel = new JLabel(
            "<html>The following mods are required, but were not found in your mods folder. " +
                "Please download them — files placed in your Downloads folder will be installed automatically.</html>"
        );
        subtitleLabel.setFont(subtitleLabel.getFont().deriveFont(14.5f));
        subtitleLabel.setBorder(new EmptyBorder(6, 0, 0, 0));

        textPanel.add(titleLabel);
        textPanel.add(subtitleLabel);
        header.add(textPanel, BorderLayout.CENTER);

        listPanel = new JPanel();
        listPanel.setLayout(new BoxLayout(listPanel, BoxLayout.Y_AXIS));
        listPanel.setBackground(new Color(140, 140, 140));
        listPanel.setBorder(new EmptyBorder(12, 0, 12, 0));

        for (var mod : missingMods) {
            addModRow(mod);
        }

        centerContainer = new JPanel(new BorderLayout());
        centerContainer.setBackground(new Color(140, 140, 140));
        centerContainer.setBorder(new EmptyBorder(12, 12, 12, 12));
        centerContainer.add(wrapInScrollPane(listPanel), BorderLayout.CENTER);

        footer = new JPanel(new GridLayout(1, 2, 12, 0));
        footer.setBackground(new Color(230, 230, 230));
        footer.setBorder(new EmptyBorder(12, 12, 12, 12));
        buildInProgressFooter(missingMods);

        frame.add(header, BorderLayout.NORTH);
        frame.add(centerContainer, BorderLayout.CENTER);
        frame.add(footer, BorderLayout.SOUTH);

        frame.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent e) {
                if (watcher != null) watcher.stop();
                synchronized (MissingModsWindow.this) {
                    MissingModsWindow.this.notifyAll();
                }
            }
        });
    }

    private void startWatcher(List<MissingModsChecker.RequiredMod> missingMods) {
        watcher = new ModDownloadWatcher(
            missingMods,
            mod -> SwingUtilities.invokeLater(() -> removeMod(mod)),
            () -> SwingUtilities.invokeLater(this::showCompletion)
        );
        watcher.start();
    }

    private JScrollPane wrapInScrollPane(JComponent content) {
        // keep rows at their own height instead of stretching them as the list gets shorter
        JPanel top = new JPanel(new BorderLayout());
        top.setBackground(content.getBackground());
        top.add(content, BorderLayout.NORTH);

        JScrollPane scrollPane = new JScrollPane(top);
        scrollPane.setBorder(BorderFactory.createEmptyBorder());
        scrollPane.getVerticalScrollBar().setUI(new DarkScrollBarUI());
        scrollPane.getVerticalScrollBar().setUnitIncrement(12);
        return scrollPane;
    }

    private void addModRow(MissingModsChecker.RequiredMod mod) {
        JPanel wrapper = new JPanel(new BorderLayout());
        wrapper.setOpaque(false);
        wrapper.setBorder(new EmptyBorder(rows.isEmpty() ? 0 : 6, 12, 6, 12));
        wrapper.add(createModEntry(mod), BorderLayout.CENTER);

        rows.put(mod, wrapper);
        listPanel.add(wrapper);
    }

    private JComponent createModEntry(MissingModsChecker.RequiredMod mod) {
        ModEntryPanel row = new ModEntryPanel(new Color(240, 240, 240));

        JLabel name = new JLabel(mod.displayName);
        name.setFont(name.getFont().deriveFont(14f));

        JButton download = new JButton("Download");
        download.setPreferredSize(new Dimension(160, 28));
        download.addActionListener(e -> triggerDownload(mod, download));

        row.add(name, BorderLayout.CENTER);
        row.add(download, BorderLayout.EAST);
        return row;
    }

    /**
     * Downloads a mod directly if its URL points at a .jar/.zip file, otherwise
     * falls back to opening it in the browser. On direct-download failure
     * (some hosts block hotlinking without a session/referer), also falls
     * back to the browser rather than leaving the user stuck.
     */
    private void triggerDownload(MissingModsChecker.RequiredMod mod, JButton button) {
        if (!DirectDownloader.isDirectDownloadable(mod.url)) {
            openBrowserOrShowLink(mod.url);
            return;
        }

        button.setEnabled(false);
        button.setText("Downloading...");

        Path destFolder = MissingModsChecker.resolveDestination(mod.destination);
        DirectDownloader.download(mod.url, destFolder,
            target -> SwingUtilities.invokeLater(() -> {
                if (watcher != null) watcher.remove(mod);
                removeMod(mod);
            }),
            error -> SwingUtilities.invokeLater(() -> {
                button.setEnabled(true);
                button.setText("Download");
                LOGGER.warn("Falling back to browser for {}: {}", mod.displayName, error.getMessage());
                openBrowserOrShowLink(mod.url);
            })
        );
    }

    private void buildInProgressFooter(List<MissingModsChecker.RequiredMod> missingMods) {
        footer.removeAll();
        footer.setLayout(new GridLayout(1, 2, 12, 0));

        Dimension buttonSize = new Dimension(0, 40);

        JButton openFolder = new JButton("Open Mods Folder");
        openFolder.setBackground(new Color(80, 80, 220));
        openFolder.setForeground(Color.BLACK);
        openFolder.setPreferredSize(buttonSize);
        openFolder.setFont(openFolder.getFont().deriveFont(Font.BOLD, openFolder.getFont().getSize() * 1.2f));
        openFolder.addActionListener(e -> {
            try {
                Path modsFolder = MissingModsChecker.getModsFolder().toAbsolutePath();
                if (!openFolder(modsFolder.toFile())) {
                    showTextToCopy(footer, "Could not open the mods folder",
                        "Could not open the mods folder automatically. Its location is:",
                        modsFolder.toString());
                }
            } catch (Exception ex) {
                ex.printStackTrace();
                JOptionPane.showMessageDialog(footer,
                    "Failed to open the mods folder:\n" + ex.getMessage(),
                    "Error", JOptionPane.ERROR_MESSAGE);
            }
        });

        JButton downloadAll = new JButton("Download All");
        downloadAll.setBackground(new Color(76, 175, 80));
        downloadAll.setForeground(Color.BLACK);
        downloadAll.setPreferredSize(buttonSize);
        downloadAll.setFont(downloadAll.getFont().deriveFont(Font.BOLD, downloadAll.getFont().getSize() * 1.2f));
        downloadAll.addActionListener(e -> {
            List<String> browserUrls = new ArrayList<>();

            for (var mod : missingMods) {
                if (!rows.containsKey(mod)) continue;

                if (DirectDownloader.isDirectDownloadable(mod.url)) {
                    JComponent row = rows.get(mod);
                    JButton button = findDownloadButton(row);
                    if (button != null) {
                        triggerDownload(mod, button);
                    }
                } else {
                    browserUrls.add(mod.url);
                }
            }

            openBrowsersStaggered(browserUrls);
        });

        footer.add(openFolder);
        footer.add(downloadAll);
    }

    private static JButton findDownloadButton(JComponent container) {
        for (Component c : container.getComponents()) {
            if (c instanceof JButton b) {
                return b;
            }
            if (c instanceof JComponent jc) {
                JButton found = findDownloadButton(jc);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

    private void openBrowsersStaggered(List<String> urls) {
        if (urls.isEmpty()) return;

        Thread t = new Thread(() -> {
            List<String> failed = new ArrayList<>();
            for (int i = 0; i < urls.size(); i++) {
                if (!openBrowser(urls.get(i))) failed.add(urls.get(i));
                if (i < urls.size() - 1) {
                    try {
                        Thread.sleep(400);
                    } catch (InterruptedException ex) {
                        Thread.currentThread().interrupt();
                        return;
                    }
                }
            }
            if (!failed.isEmpty()) {
                SwingUtilities.invokeLater(() -> showLinksToOpenManually(footer, failed));
            }
        }, "missing-mods-browser-launch");
        t.setDaemon(true);
        t.start();
    }

    /** Called (on the EDT) when the watcher finds and installs a mod. */
    private void removeMod(MissingModsChecker.RequiredMod mod) {
        JComponent row = rows.remove(mod);
        if (row == null) return;

        listPanel.remove(row);
        listPanel.revalidate();
        listPanel.repaint();

        subtitleLabel.setText(
            "<html>" + rows.size() + " mod" + (rows.size() == 1 ? "" : "s") + " remaining — " +
                "drop matching files in your Downloads folder and they'll be installed automatically.</html>"
        );
    }

    /** Called (on the EDT) once every missing mod has been found and installed. */
    private void showCompletion() {
        titleLabel.setText("All missing mods have been downloaded!");
        subtitleLabel.setText("<html>Please relaunch your game!</html>");

        centerContainer.removeAll();
        centerContainer.add(buildCompletionPanel(), BorderLayout.CENTER);
        centerContainer.revalidate();
        centerContainer.repaint();

        footer.removeAll();
        footer.setLayout(new GridLayout(1, 1));

        JButton quit = new JButton("Quit to Launcher");
        quit.setBackground(new Color(76, 175, 80));
        quit.setForeground(Color.BLACK);
        quit.setPreferredSize(new Dimension(0, 40));
        quit.setFont(quit.getFont().deriveFont(Font.BOLD, quit.getFont().getSize() * 1.2f));
        quit.addActionListener(e -> Runtime.getRuntime().halt(0));
        footer.add(quit);

        footer.revalidate();
        footer.repaint();
    }

    private JComponent buildCompletionPanel() {
        JPanel panel = new JPanel(new GridBagLayout());
        panel.setOpaque(false);

        JLabel check = new JLabel("\u2705");
        check.setFont(check.getFont().deriveFont(64f));

        JLabel message = new JLabel("All set — relaunch your game to continue.");
        message.setFont(message.getFont().deriveFont(15f));
        message.setForeground(Color.WHITE);

        JPanel stack = new JPanel();
        stack.setOpaque(false);
        stack.setLayout(new BoxLayout(stack, BoxLayout.Y_AXIS));
        check.setAlignmentX(Component.CENTER_ALIGNMENT);
        message.setAlignmentX(Component.CENTER_ALIGNMENT);
        message.setBorder(new EmptyBorder(12, 0, 0, 0));
        stack.add(check);
        stack.add(message);

        panel.add(stack);
        return panel;
    }

    private void openBrowserOrShowLink(String url) {
        if (!openBrowser(url)) showLinksToOpenManually(footer, List.of(url));
    }

    // On Linux, Desktop often can't BROWSE or OPEN when Java can't load GTK/GNOME libraries
    // (e.g. on NixOS), so fall back to xdg-open.
    private static boolean openBrowser(String url) {
        try {
            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                Desktop.getDesktop().browse(URI.create(url));
                return true;
            }
        } catch (Exception e) {
            MissingModsChecker.LOGGER.warn("Desktop.browse failed for {}, trying xdg-open", url, e);
        }
        return openWithXdgOpen(url);
    }

    private static boolean openFolder(File folder) {
        try {
            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.OPEN)) {
                Desktop.getDesktop().open(folder);
                return true;
            }
        } catch (Exception e) {
            MissingModsChecker.LOGGER.warn("Desktop.open failed for {}, trying xdg-open", folder, e);
        }
        return openWithXdgOpen(folder.getAbsolutePath());
    }

    private static boolean openWithXdgOpen(String target) {
        try {
            new ProcessBuilder("xdg-open", target)
                .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                .redirectError(ProcessBuilder.Redirect.DISCARD)
                .start();
            return true;
        } catch (Exception e) {
            MissingModsChecker.LOGGER.warn("Could not run xdg-open to open {}", target, e);
            return false;
        }
    }

    private static void showLinksToOpenManually(Component parent, List<String> urls) {
        showTextToCopy(parent, "Could not open your browser",
            urls.size() == 1
                ? "Could not open your browser automatically. Open this link to download the mod:"
                : "Could not open your browser automatically. Open these links to download the mods:",
            String.join("\n", urls));
    }

    private static void showTextToCopy(Component parent, String title, String message, String text) {
        JTextArea textArea = new JTextArea(text);
        textArea.setEditable(false);
        textArea.setLineWrap(false);
        textArea.setRows(Math.min(10, text.split("\n").length));
        textArea.setColumns(50);

        JPanel panel = new JPanel(new BorderLayout(0, 8));
        panel.add(new JLabel(message), BorderLayout.NORTH);
        panel.add(new JScrollPane(textArea), BorderLayout.CENTER);

        Object[] options = { "Copy to Clipboard", "Close" };
        int choice = JOptionPane.showOptionDialog(parent, panel, title,
            JOptionPane.DEFAULT_OPTION, JOptionPane.WARNING_MESSAGE, null, options, options[0]);

        if (choice == 0) {
            try {
                Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(text), null);
            } catch (Exception e) {
                MissingModsChecker.LOGGER.warn("Could not copy to the clipboard", e);
            }
        }
    }

    private static final class DarkScrollBarUI extends BasicScrollBarUI {
        private static final Color TRACK = new Color(100, 100, 100);
        private static final Color THUMB = new Color(190, 190, 190);
        private static final Color THUMB_HOVER = new Color(160, 160, 160);

        @Override
        protected void paintTrack(Graphics g, JComponent c, Rectangle r) {
            g.setColor(TRACK);
            g.fillRect(r.x, r.y, r.width, r.height);
        }

        @Override
        protected void paintThumb(Graphics g, JComponent c, Rectangle r) {
            if (!c.isEnabled()) return;
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(isThumbRollover() ? THUMB_HOVER : THUMB);
            g2.fillRoundRect(r.x + 2, r.y + 2, r.width - 4, r.height - 4, 8, 8);
            g2.dispose();
        }

        @Override
        protected JButton createDecreaseButton(int orientation) { return zeroButton(); }

        @Override
        protected JButton createIncreaseButton(int orientation) { return zeroButton(); }

        private JButton zeroButton() {
            JButton b = new JButton();
            b.setPreferredSize(new Dimension(0, 0));
            b.setMinimumSize(new Dimension(0, 0));
            b.setMaximumSize(new Dimension(0, 0));
            return b;
        }
    }

    public static class ModEntryPanel extends JPanel {
        private final Color backgroundColor;
        private final Color shadowColor;
        private final int arc;
        private final int shadowOffset;

        public ModEntryPanel(Color backgroundColor) {
            this.backgroundColor = backgroundColor;
            this.shadowColor = new Color(0, 0, 0, 50);
            this.arc = 12;
            this.shadowOffset = 3;
            setOpaque(false);
            setLayout(new BorderLayout(12, 0));
            setBorder(BorderFactory.createEmptyBorder(10, 16, 10, 16));
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            g2.setColor(shadowColor);
            g2.fillRoundRect(shadowOffset, shadowOffset, getWidth() - shadowOffset*2, getHeight() - shadowOffset*2, arc, arc);

            g2.setColor(backgroundColor);
            g2.fillRoundRect(0, 0, getWidth() - shadowOffset, getHeight() - shadowOffset, arc, arc);

            g2.dispose();
            super.paintComponent(g);
        }
    }
}