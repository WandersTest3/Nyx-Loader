package dev.nyx.installer;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Desktop;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Image;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.io.File;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutionException;
import javax.imageio.ImageIO;
import javax.swing.BorderFactory;
import javax.swing.DefaultListCellRenderer;
import javax.swing.Icon;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.plaf.basic.BasicComboBoxUI;
import javax.swing.plaf.basic.BasicComboPopup;
import javax.swing.plaf.basic.ComboPopup;

final class InstallerWindow {

    private static final Color PURPLE = new Color(0x57197F);
    private static final Color PURPLE_LIGHT = new Color(0x7A2BB0);
    private static final Color FIELD = new Color(0x1C1226);
    private static final Color LINE = new Color(0x4A2D61);
    private static final Color FOCUS = new Color(0xB57BE0);
    private static final Color TEXT = new Color(0xF3ECF8);
    private static final Color MUTED = new Color(0xB9A9C6);
    private static final Color ERROR = new Color(0xFF9A8F);
    private static final Color GOOD = new Color(0x9BE8A8);

    private final String index;
    private final JFrame frame = new JFrame(Text.get("title"));
    private final JComboBox<String> games = new JComboBox<String>();
    private final JComboBox<Option<Catalog.Entry>> versions = new JComboBox<Option<Catalog.Entry>>();
    private final JComboBox<Option<Launcher>> launchers = new JComboBox<Option<Launcher>>();
    private final JTextField folder = new JTextField();
    private final JLabel folderLabel = new JLabel();
    private final JButton browse = new FlatButton(Text.get("browse"), false);
    private final JCheckBox forge = new JCheckBox(Text.get("forge"), true);
    private Catalog.Entry shown;
    private final JCheckBox separate = new JCheckBox(Text.get("separate"), true);
    private final JButton install = new FlatButton(Text.get("install"), true);
    private final JButton open = new FlatButton(Text.get("open_mods"), false);
    private final Bar bar = new Bar();
    private final JTextArea status = new JTextArea(3, 20);

    private List<Catalog.Entry> entries = new ArrayList<Catalog.Entry>();
    private Path openTarget;
    private boolean loading;
    private boolean failed;

    private static final class Option<T> {
        final T value;
        final String label;

        Option(T value, String label) {
            this.value = value;
            this.label = label;
        }

        public String toString() {
            return label;
        }
    }

    private InstallerWindow(String index) {
        this.index = index;
    }

    static void open(final String index) {
        System.setProperty("awt.useSystemAAFontSettings", "on");
        System.setProperty("swing.aatext", "true");
        SwingUtilities.invokeLater(() -> {
            new InstallerWindow(index).build();
        });
    }

    private void build() {
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        Image logo = image("/nyx-128.png");
        if (logo != null) {
            frame.setIconImage(logo);
        }
        JPanel root = new Background();
        root.setLayout(new GridBagLayout());
        root.setBorder(BorderFactory.createEmptyBorder(22, 26, 20, 26));

        GridBagConstraints c = new GridBagConstraints();
        c.gridx = 0;
        c.gridy = 0;
        c.gridwidth = 2;
        c.weightx = 1.0D;
        c.fill = GridBagConstraints.HORIZONTAL;
        root.add(header(logo), c);

        row(root, c, Text.get("minecraft"), games, 18);
        row(root, c, Text.get("loader"), versions, 12);
        row(root, c, Text.get("launcher"), launchers, 12);

        label(folderLabel);
        c.gridy++;
        c.insets = new Insets(12, 0, 5, 0);
        root.add(folderLabel, c);
        c.gridy++;
        c.gridwidth = 1;
        c.insets = new Insets(0, 0, 0, 8);
        styleField(folder);
        folderLabel.setLabelFor(folder);
        root.add(folder, c);
        c.gridx = 1;
        c.weightx = 0.0D;
        c.insets = new Insets(0, 0, 0, 0);
        root.add(browse, c);
        c.gridx = 0;
        c.weightx = 1.0D;
        c.gridwidth = 2;

        c.gridy++;
        c.insets = new Insets(12, -4, 0, 0);
        root.add(check(forge), c);
        c.gridy++;
        c.insets = new Insets(2, -4, 0, 0);
        root.add(check(separate), c);

        c.gridy++;
        c.insets = new Insets(16, 0, 0, 0);
        root.add(bar, c);
        c.gridy++;
        c.insets = new Insets(8, 0, 0, 0);
        status.setEditable(false);
        status.setFocusable(false);
        status.setLineWrap(true);
        status.setWrapStyleWord(true);
        status.setOpaque(false);
        status.setFont(font(13, Font.PLAIN));
        status.setForeground(MUTED);
        status.setBorder(null);
        status.setPreferredSize(new Dimension(428, 54));
        status.setMinimumSize(new Dimension(428, 54));
        root.add(status, c);

        c.gridy++;
        c.insets = new Insets(8, 0, 0, -8);
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        buttons.setOpaque(false);
        open.setVisible(false);
        buttons.add(open);
        buttons.add(install);
        root.add(buttons, c);

        combo(games);
        combo(versions);
        combo(launchers);
        fillLaunchers();
        games.addActionListener(event -> fillVersions());
        versions.addActionListener(event -> refreshChecks());
        launchers.addActionListener(event -> launcherChanged());
        browse.addActionListener(event -> chooseFolder());
        install.addActionListener(event -> run());
        open.addActionListener(event -> openFolder());

        frame.setContentPane(root);
        frame.getRootPane().setDefaultButton(install);
        launcherChanged();
        frame.pack();
        frame.setResizable(false);
        frame.setLocationRelativeTo(null);
        frame.setVisible(true);
        loadVersions();
    }

    private JComponent header(Image logo) {
        JPanel panel = new JPanel(new GridBagLayout());
        panel.setOpaque(false);
        GridBagConstraints c = new GridBagConstraints();
        c.gridheight = 2;
        c.insets = new Insets(0, 0, 0, 14);
        if (logo != null) {
            panel.add(new JLabel(new ImageIcon(logo.getScaledInstance(56, 56, Image.SCALE_SMOOTH))), c);
        }
        c.gridheight = 1;
        c.gridx = 1;
        c.weightx = 1.0D;
        c.anchor = GridBagConstraints.LAST_LINE_START;
        c.insets = new Insets(0, 0, 0, 0);
        JLabel title = new JLabel("Nyx Loader");
        title.setFont(font(24, Font.BOLD));
        title.setForeground(TEXT);
        panel.add(title, c);
        c.gridy = 1;
        c.anchor = GridBagConstraints.FIRST_LINE_START;
        c.insets = new Insets(2, 0, 0, 0);
        JLabel subtitle = new JLabel(Text.get("subtitle"));
        subtitle.setFont(font(13, Font.PLAIN));
        subtitle.setForeground(MUTED);
        panel.add(subtitle, c);
        return panel;
    }

    private void row(JPanel root, GridBagConstraints c, String text, JComponent field, int top) {
        JLabel label = new JLabel(text);
        label(label);
        label.setLabelFor(field);
        c.gridy++;
        c.insets = new Insets(top, 0, 5, 0);
        root.add(label, c);
        c.gridy++;
        c.insets = new Insets(0, 0, 0, 0);
        root.add(field, c);
    }

    private static Font font(int size, int style) {
        String name = System.getProperty("os.name", "").toLowerCase().contains("win") ? "Segoe UI" : Font.SANS_SERIF;
        return new Font(name, style, size);
    }

    private static void label(JLabel label) {
        label.setFont(font(13, Font.PLAIN));
        label.setForeground(MUTED);
    }

    private static void styleField(JTextField field) {
        field.setFont(font(13, Font.PLAIN));
        field.setForeground(TEXT);
        field.setBackground(FIELD);
        field.setCaretColor(TEXT);
        field.setSelectionColor(PURPLE_LIGHT);
        field.setSelectedTextColor(TEXT);
        field.setPreferredSize(new Dimension(310, 34));
        final javax.swing.border.Border padding = BorderFactory.createEmptyBorder(0, 9, 0, 9);
        field.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(LINE), padding));
        field.addFocusListener(new java.awt.event.FocusAdapter() {
            public void focusGained(java.awt.event.FocusEvent event) {
                field.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(FOCUS), padding));
            }

            public void focusLost(java.awt.event.FocusEvent event) {
                field.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(LINE), padding));
            }
        });
    }

    private static JCheckBox check(JCheckBox box) {
        box.setOpaque(false);
        box.setFont(font(13, Font.PLAIN));
        box.setForeground(TEXT);
        box.setFocusPainted(false);
        box.setIcon(new CheckIcon());
        box.setIconTextGap(8);
        return box;
    }

    private static void combo(final JComboBox<?> box) {
        box.setFont(font(14, Font.PLAIN));
        box.setPreferredSize(new Dimension(428, 34));
        box.setForeground(TEXT);
        box.setBackground(FIELD);
        box.setMaximumRowCount(8);
        box.setUI(new BasicComboBoxUI() {
            protected JButton createArrowButton() {
                JButton arrow = new JButton() {
                    private static final long serialVersionUID = 1L;

                    protected void paintComponent(Graphics graphics) {
                        Graphics2D g = smooth(graphics);
                        g.setColor(FIELD);
                        g.fillRect(0, 0, getWidth(), getHeight());
                        g.setColor(box.isEnabled() ? TEXT : LINE);
                        g.setStroke(new BasicStroke(1.6F, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                        int x = getWidth() / 2;
                        int y = getHeight() / 2;
                        g.drawPolyline(new int[] {x - 4, x, x + 4}, new int[] {y - 2, y + 2, y - 2}, 3);
                        g.dispose();
                    }
                };
                arrow.setBorder(null);
                arrow.setFocusable(false);
                return arrow;
            }

            protected ComboPopup createPopup() {
                BasicComboPopup popup = (BasicComboPopup) super.createPopup();
                popup.setBorder(BorderFactory.createLineBorder(LINE));
                return popup;
            }

            public void paintCurrentValueBackground(Graphics graphics, java.awt.Rectangle bounds, boolean focus) {
                graphics.setColor(FIELD);
                graphics.fillRect(bounds.x, bounds.y, bounds.width, bounds.height);
            }
        });
        box.setBorder(BorderFactory.createLineBorder(LINE));
        box.addFocusListener(new java.awt.event.FocusAdapter() {
            public void focusGained(java.awt.event.FocusEvent event) {
                box.setBorder(BorderFactory.createLineBorder(FOCUS));
            }

            public void focusLost(java.awt.event.FocusEvent event) {
                box.setBorder(BorderFactory.createLineBorder(LINE));
            }
        });
        box.setRenderer(new DefaultListCellRenderer() {
            private static final long serialVersionUID = 1L;

            public Component getListCellRendererComponent(JList<?> list, Object value, int row, boolean selected,
                    boolean focus) {
                JLabel label = (JLabel) super.getListCellRendererComponent(list, value == null ? " " : value, row,
                        selected, focus);
                label.setBorder(BorderFactory.createEmptyBorder(6, 9, 6, 9));
                label.setBackground(row >= 0 && selected ? PURPLE : FIELD);
                label.setForeground(box.isEnabled() ? TEXT : MUTED);
                list.setBackground(FIELD);
                return label;
            }
        });
    }

    private void fillLaunchers() {
        Option<Launcher> first = null;
        for (Launcher launcher : Launcher.values()) {
            boolean detected = launcher.detected();
            Option<Launcher> option = new Option<Launcher>(launcher, Text.get(launcher.id)
                    + (detected ? "  " + Text.get("detected") : ""));
            launchers.addItem(option);
            if (first == null && detected) {
                first = option;
            }
        }
        if (first != null) {
            launchers.setSelectedItem(first);
        }
    }

    private Launcher launcher() {
        Option<?> option = (Option<?>) launchers.getSelectedItem();
        return option == null ? Launcher.OFFICIAL : (Launcher) option.value;
    }

    private Catalog.Entry entry() {
        Option<?> option = (Option<?>) versions.getSelectedItem();
        return option == null ? null : (Catalog.Entry) option.value;
    }

    private void launcherChanged() {
        folder.setText(launcher().defaultFolder().toString());
        folder.setCaretPosition(0);
        folderLabel.setText(Text.get(launcher() == Launcher.JSON ? "folder_json" : "folder"));
        refreshChecks();
    }

    private void refreshChecks() {
        Catalog.Entry entry = entry();
        boolean both = entry != null && entry.forge != null && entry.fabric != null;
        forge.setEnabled(both && !loading);
        if (entry != null && entry != shown) {
            shown = entry;
            forge.setSelected(entry.forge != null
                    && (entry.forgeVersion == null || entry.fabric == null || entry.forgeFabric));
            forge.setText(entry.forgeVersion == null ? Text.get("forge")
                    : String.format(Text.get(!entry.forgeAuto ? "forge_install"
                            : entry.forgeFabric ? "forge_auto" : "forge_only"), entry.forgeVersion));
        }
        separate.setVisible(launcher() == Launcher.OFFICIAL);
        open.setVisible(false);
        if (!loading && !failed && entry != null) {
            message(Text.get("ready"), MUTED);
            bar.set(0);
            install.setText(Text.get("install"));
        }
    }

    private void message(String text, Color color) {
        status.setForeground(color);
        status.setText(text);
        status.setCaretPosition(0);
    }

    private void busy(boolean busy) {
        loading = busy;
        for (JComponent component : new JComponent[] {games, versions, launchers, folder, browse, separate, install}) {
            component.setEnabled(!busy);
        }
        Catalog.Entry entry = entry();
        forge.setEnabled(!busy && entry != null && entry.forge != null && entry.fabric != null);
    }

    private void loadVersions() {
        failed = false;
        busy(true);
        message(Text.get("loading"), MUTED);
        install.setText(Text.get("install"));
        new SwingWorker<List<Catalog.Entry>, Void>() {
            protected List<Catalog.Entry> doInBackground() throws Exception {
                return Catalog.load(index);
            }

            protected void done() {
                busy(false);
                try {
                    entries = get();
                    games.removeAllItems();
                    for (Catalog.Entry entry : entries) {
                        if (((javax.swing.DefaultComboBoxModel<String>) games.getModel()).getIndexOf(entry.game) < 0) {
                            games.addItem(entry.game);
                        }
                    }
                    fillVersions();
                } catch (InterruptedException | ExecutionException error) {
                    failed = true;
                    message(Text.get("error_index") + " (" + detail(error) + ")", ERROR);
                    install.setText(Text.get("retry"));
                }
            }
        }.execute();
    }

    private void fillVersions() {
        Object game = games.getSelectedItem();
        versions.removeAllItems();
        for (Catalog.Entry entry : entries) {
            if (entry.game.equals(game)) {
                versions.addItem(new Option<Catalog.Entry>(entry, entry.version
                        + (versions.getItemCount() == 0 ? "  " + Text.get("latest") : "")));
            }
        }
        refreshChecks();
    }

    private void chooseFolder() {
        JFileChooser chooser = new JFileChooser(folder.getText());
        chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        chooser.setFileHidingEnabled(false);
        if (chooser.showOpenDialog(frame) == JFileChooser.APPROVE_OPTION) {
            File chosen = chooser.getSelectedFile();
            folder.setText(chosen.getAbsolutePath());
            folder.setCaretPosition(0);
        }
    }

    private void run() {
        if (failed) {
            loadVersions();
            return;
        }
        final Installer.Request request = new Installer.Request();
        request.entry = entry();
        if (request.entry == null) {
            return;
        }
        request.launcher = launcher();
        request.forge = forge.isSelected();
        request.separate = separate.isSelected();
        try {
            request.folder = Paths.get(folder.getText().trim()).toAbsolutePath();
        } catch (RuntimeException error) {
            message(Text.get("error_folder") + " " + folder.getText(), ERROR);
            return;
        }
        open.setVisible(false);
        busy(true);
        install.setText(Text.get("installing"));
        new SwingWorker<Installer.Result, Object[]>() {
            protected Installer.Result doInBackground() throws Exception {
                return Installer.install(request, (percent, text) -> publish(new Object[] {percent, text}));
            }

            protected void process(List<Object[]> updates) {
                Object[] last = updates.get(updates.size() - 1);
                bar.set(((Integer) last[0]).intValue());
                message(String.valueOf(last[1]), MUTED);
            }

            protected void done() {
                busy(false);
                install.setText(Text.get("install"));
                try {
                    success(request, get());
                } catch (InterruptedException | ExecutionException error) {
                    bar.set(0);
                    message(Text.get("error_install") + " " + detail(error), ERROR);
                    StringWriter trace = new StringWriter();
                    error.printStackTrace(new PrintWriter(trace));
                    System.err.println(trace);
                }
            }
        }.execute();
    }

    private void success(Installer.Request request, Installer.Result result) {
        bar.set(100);
        String key = request.launcher == Launcher.JSON ? "done_json" : request.launcher == Launcher.OFFICIAL
                ? "done_official" : request.launcher.instances() ? "done_instance" : "done_version";
        String note = request.forge && request.entry.forgeVersion != null
                ? " " + String.format(Text.get(request.entry.forgeAuto ? "forge_first" : "forge_note"),
                        request.entry.forgeVersion) : "";
        message(Text.get(key) + " " + (request.launcher == Launcher.JSON ? result.file : result.name) + "." + note,
                GOOD);
        openTarget = result.mods != null ? result.mods : result.file.getParent();
        open.setText(Text.get(result.mods != null ? "open_mods" : "open_folder"));
        open.setVisible(Desktop.isDesktopSupported() && Files.isDirectory(openTarget));
    }

    private void openFolder() {
        try {
            Desktop.getDesktop().open(openTarget.toFile());
        } catch (Exception error) {
            message(String.valueOf(openTarget), TEXT);
        }
    }

    private static String detail(Throwable error) {
        Throwable cause = error instanceof ExecutionException && error.getCause() != null ? error.getCause() : error;
        String text = cause.getMessage();
        if (cause instanceof java.net.UnknownHostException) {
            return "DNS: " + text;
        }
        return text == null || text.isEmpty() ? cause.getClass().getSimpleName() : text;
    }

    private static Image image(String path) {
        try {
            return ImageIO.read(InstallerWindow.class.getResource(path));
        } catch (Exception error) {
            return null;
        }
    }

    private static Graphics2D smooth(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        return g;
    }

    private static final class Background extends JPanel {
        private static final long serialVersionUID = 1L;

        protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.setPaint(new GradientPaint(0.0F, 0.0F, new Color(0x2B0F3F), 0.0F, getHeight(), new Color(0x0B0B10)));
            g.fillRect(0, 0, getWidth(), getHeight());
            g.dispose();
        }
    }

    private static final class FlatButton extends JButton {
        private static final long serialVersionUID = 1L;

        private final boolean primary;

        FlatButton(String text, boolean primary) {
            super(text);
            this.primary = primary;
            setFont(font(13, primary ? Font.BOLD : Font.PLAIN));
            setForeground(TEXT);
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setBorder(BorderFactory.createEmptyBorder(8, 16, 8, 16));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        }

        public Dimension getPreferredSize() {
            Dimension size = super.getPreferredSize();
            return new Dimension(Math.max(size.width, primary ? 128 : 0), 34);
        }

        protected void paintComponent(Graphics graphics) {
            Graphics2D g = smooth(graphics);
            boolean hover = getModel().isRollover() && isEnabled();
            g.setColor(primary ? isEnabled() ? hover ? PURPLE_LIGHT : PURPLE : new Color(0x33243F)
                    : hover ? new Color(0x35214A) : FIELD);
            g.fillRoundRect(0, 0, getWidth(), getHeight(), 6, 6);
            g.setColor(isFocusOwner() ? FOCUS : primary ? isEnabled() ? PURPLE_LIGHT : LINE : LINE);
            g.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 6, 6);
            g.setFont(getFont());
            g.setColor(isEnabled() ? TEXT : MUTED);
            java.awt.FontMetrics metrics = g.getFontMetrics();
            g.drawString(getText(), (getWidth() - metrics.stringWidth(getText())) / 2,
                    (getHeight() - metrics.getHeight()) / 2 + metrics.getAscent());
            g.dispose();
        }
    }

    private static final class CheckIcon implements Icon {
        public void paintIcon(Component component, Graphics graphics, int x, int y) {
            JCheckBox box = (JCheckBox) component;
            Graphics2D g = smooth(graphics);
            g.setColor(box.isSelected() ? box.isEnabled() ? PURPLE : new Color(0x33243F) : FIELD);
            g.fillRoundRect(x, y, 16, 16, 5, 5);
            g.setColor(box.isFocusOwner() ? FOCUS : LINE);
            g.drawRoundRect(x, y, 16, 16, 5, 5);
            if (box.isSelected()) {
                g.setColor(box.isEnabled() ? TEXT : MUTED);
                g.setStroke(new BasicStroke(2.0F, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.drawPolyline(new int[] {x + 4, x + 7, x + 12}, new int[] {y + 8, y + 11, y + 5}, 3);
            }
            g.dispose();
        }

        public int getIconWidth() {
            return 17;
        }

        public int getIconHeight() {
            return 17;
        }
    }

    private static final class Bar extends JComponent {
        private static final long serialVersionUID = 1L;

        private int percent;

        Bar() {
            setPreferredSize(new Dimension(428, 6));
        }

        void set(int value) {
            percent = Math.max(0, Math.min(100, value));
            repaint();
        }

        protected void paintComponent(Graphics graphics) {
            Graphics2D g = smooth(graphics);
            g.setColor(FIELD);
            g.fillRoundRect(0, 0, getWidth(), getHeight(), 6, 6);
            if (percent > 0) {
                g.setColor(percent == 100 ? new Color(0x3DBE5B) : FOCUS);
                g.fillRoundRect(0, 0, Math.max(6, getWidth() * percent / 100), getHeight(), 6, 6);
            }
            g.dispose();
        }
    }
}
