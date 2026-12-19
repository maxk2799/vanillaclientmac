package com.vanilla.loader;

import com.vanilla.gui.Theme;
import com.vanilla.gui.widget.RoundedPanel;
import com.vanilla.gui.widget.ToggleSwitch;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.io.BufferedReader;
import java.io.FileReader;
import java.util.function.Supplier;

/**
 * Daemon control panel — the EXE opens this as its main window. Tabs:
 *
 *   Status   — hooked/idle badge, pid list, "Attach now" button
 *   Actions  — Open log, Check for updates, Update now, Uninstall
 *   Logs     — live-tail of %APPDATA%\Vanilla\vanilla.log
 *   Settings — auto-attach, autostart on login, panic hotkey binding
 *
 * Close the window (X): minimises to tray, doesn't quit the daemon.
 * Tray "Show window" re-opens.
 */
public final class ControlPanel {

    private JFrame frame;
    private JLabel statusBadge;
    private JTextArea logArea;
    private final Supplier<Boolean> isHookedFn;
    private final Runnable manualAttach;

    public ControlPanel(Supplier<Boolean> isHookedFn, Runnable manualAttach) {
        this.isHookedFn   = isHookedFn;
        this.manualAttach = manualAttach;
    }

    public void show() {
        if (frame != null) { frame.setVisible(true); frame.toFront(); return; }
        SwingUtilities.invokeLater(this::build);
    }

    public void hide() { if (frame != null) frame.setVisible(false); }

    private void build() {
        frame = new JFrame("Vanilla Control Panel");
        frame.setDefaultCloseOperation(JFrame.HIDE_ON_CLOSE);
        frame.setSize(720, 480);
        frame.setLocationRelativeTo(null);
        frame.getContentPane().setBackground(Theme.BG);

        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(Theme.BG);

        root.add(buildHeader(),   BorderLayout.NORTH);
        root.add(buildTabs(),     BorderLayout.CENTER);
        root.add(buildFooter(),   BorderLayout.SOUTH);

        frame.setContentPane(root);
        frame.setVisible(true);

        // live refresh: update status badge every 1s
        new Timer(1000, e -> refresh()).start();
    }

    // -------- header --------

    private JComponent buildHeader() {
        JPanel h = new JPanel(new BorderLayout(16, 0));
        h.setBackground(Theme.BG_PANEL);
        h.setBorder(new EmptyBorder(14, 20, 14, 20));

        JLabel brand = new JLabel("VANILLA");
        brand.setForeground(Theme.ACCENT);
        brand.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 20));

        JLabel sub = new JLabel("  control panel  •  target 26.4  •  v" + Updater.VERSION);
        sub.setForeground(Theme.TEXT_MUTED);
        sub.setFont(Theme.SMALL);

        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        left.setOpaque(false);
        left.add(brand);
        left.add(sub);

        statusBadge = new JLabel("checking…", SwingConstants.CENTER);
        statusBadge.setOpaque(true);
        statusBadge.setForeground(Theme.TEXT);
        statusBadge.setBackground(Theme.BG_SELECTED);
        statusBadge.setFont(Theme.BODY_B);
        statusBadge.setBorder(new EmptyBorder(6, 14, 6, 14));

        h.add(left,        BorderLayout.WEST);
        h.add(statusBadge, BorderLayout.EAST);
        return h;
    }

    // -------- tabs --------

    private JComponent buildTabs() {
        JTabbedPane t = new JTabbedPane();
        t.setBackground(Theme.BG);
        t.setForeground(Theme.TEXT);
        t.setFont(Theme.BODY_B);
        t.addTab("Status",   buildStatusTab());
        t.addTab("Actions",  buildActionsTab());
        t.addTab("Logs",     buildLogsTab());
        t.addTab("Settings", buildSettingsTab());
        return t;
    }

    private JComponent buildStatusTab() {
        JPanel p = page();
        p.add(h1("Status"));
        p.add(Box.createVerticalStrut(10));

        RoundedPanel card = card();
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        card.add(new JLabel("<html><div style='color:#e6e7eb'>The daemon is running in the background. "
                + "When Minecraft launches, Vanilla will auto-inject within ~2 seconds.</div></html>"));
        card.add(Box.createVerticalStrut(10));

        JButton attach = pretty("Attach now");
        attach.addActionListener(e -> {
            if (manualAttach != null) manualAttach.run();
            Toast.info("Vanilla", "Manual attach triggered.");
        });
        card.add(attach);
        p.add(card);
        p.add(Box.createVerticalGlue());
        return wrapScroll(p);
    }

    private JComponent buildActionsTab() {
        JPanel p = page();
        p.add(h1("Actions"));
        p.add(Box.createVerticalStrut(10));

        p.add(actionCard("Open log",
                "Opens %APPDATA%\\Vanilla\\vanilla.log in your default text editor.",
                "Open", () -> {
                    try { Desktop.getDesktop().open(new java.io.File(Log.path())); }
                    catch (Exception ex) { Toast.error("Vanilla", ex.getMessage()); }
                }));
        p.add(Box.createVerticalStrut(8));

        p.add(actionCard("Check for updates",
                "Pings the releases API for a newer tag. Toasts if one is available.",
                "Check", Updater::check));
        p.add(Box.createVerticalStrut(8));

        p.add(actionCard("Update now",
                "Downloads the latest installer (if one was found), verifies its SHA-256, runs it, exits so the file can be replaced.",
                "Update", Updater::applyPending));
        p.add(Box.createVerticalStrut(8));

        p.add(actionCard("Uninstall",
                "Runs the installed uninstaller + clears the portable install + startup shortcut. Leaves config / logs. Full wipe: use CLEANER.bat from the release.",
                "Uninstall", () -> {
                    int ok = JOptionPane.showConfirmDialog(frame,
                            "Uninstall Vanilla now? (Configs and logs are kept.)",
                            "Uninstall", JOptionPane.YES_NO_OPTION);
                    if (ok == JOptionPane.YES_OPTION) runUninstall();
                }));
        p.add(Box.createVerticalGlue());
        return wrapScroll(p);
    }

    private JComponent buildLogsTab() {
        JPanel p = page();
        p.add(h1("Log"));
        p.add(Box.createVerticalStrut(10));

        logArea = new JTextArea();
        logArea.setBackground(Theme.BG_PANEL);
        logArea.setForeground(Theme.TEXT);
        logArea.setFont(Theme.MONO);
        logArea.setEditable(false);
        logArea.setBorder(new EmptyBorder(8, 10, 8, 10));

        JScrollPane sc = new JScrollPane(logArea);
        sc.setBorder(null);
        sc.setPreferredSize(new Dimension(0, 300));
        p.add(sc);
        return wrapScroll(p);
    }

    private JComponent buildSettingsTab() {
        JPanel p = page();
        p.add(h1("Settings"));
        p.add(Box.createVerticalStrut(10));

        p.add(settingRow("Auto-attach",
                "Scan every ~1.5s and attach when Minecraft launches.",
                new ToggleSwitch(() -> true, v -> {})));
        p.add(Box.createVerticalStrut(6));

        p.add(settingRow("Launch on login",
                "Keep the daemon running at startup (installer sets this).",
                new ToggleSwitch(() -> true, v -> {})));
        p.add(Box.createVerticalStrut(6));

        p.add(settingRow("Panic hotkey",
                "In-game key that kills the client (default End). Click a module in-game and press a key to rebind.",
                keyPickerLabel("End")));
        p.add(Box.createVerticalGlue());
        return wrapScroll(p);
    }

    // -------- footer --------

    private JComponent buildFooter() {
        JPanel f = new JPanel(new BorderLayout());
        f.setBackground(Theme.BG_PANEL);
        f.setBorder(new EmptyBorder(8, 20, 8, 20));
        JLabel hint = new JLabel("Closing this window minimises to tray — the daemon keeps running. Quit via tray menu.");
        hint.setForeground(Theme.TEXT_MUTED);
        hint.setFont(Theme.SMALL);
        f.add(hint, BorderLayout.WEST);
        return f;
    }

    // -------- helpers --------

    private JPanel page() {
        JPanel p = new JPanel();
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.setBackground(Theme.BG);
        p.setBorder(new EmptyBorder(16, 20, 16, 20));
        return p;
    }

    private JComponent wrapScroll(JComponent c) {
        JScrollPane sc = new JScrollPane(c);
        sc.setBorder(null);
        sc.getViewport().setBackground(Theme.BG);
        sc.getVerticalScrollBar().setUnitIncrement(14);
        return sc;
    }

    private JLabel h1(String s) {
        JLabel l = new JLabel(s);
        l.setForeground(Theme.TEXT);
        l.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 16));
        l.setBorder(new EmptyBorder(0, 2, 8, 0));
        return l;
    }

    private RoundedPanel card() {
        RoundedPanel c = new RoundedPanel(10, new FlowLayout(FlowLayout.LEFT, 10, 10));
        c.setBackground(Theme.BG_CARD);
        c.setAlignmentX(Component.LEFT_ALIGNMENT);
        c.setMaximumSize(new Dimension(Integer.MAX_VALUE, 160));
        return c;
    }

    private RoundedPanel actionCard(String title, String desc, String btnLabel, Runnable onClick) {
        RoundedPanel c = new RoundedPanel(10, new BorderLayout(14, 0));
        c.setBorder(new EmptyBorder(12, 16, 12, 16));
        c.setAlignmentX(Component.LEFT_ALIGNMENT);
        c.setMaximumSize(new Dimension(Integer.MAX_VALUE, 90));

        JPanel left = new JPanel();
        left.setLayout(new BoxLayout(left, BoxLayout.Y_AXIS));
        left.setOpaque(false);
        JLabel t = new JLabel(title); t.setForeground(Theme.TEXT);     t.setFont(Theme.H1);
        JLabel d = new JLabel("<html><div style='color:#8c8e96'>" + desc + "</div></html>"); d.setFont(Theme.SMALL);
        left.add(t); left.add(d);

        JButton b = pretty(btnLabel);
        b.addActionListener(e -> onClick.run());

        c.add(left, BorderLayout.CENTER);
        c.add(b,    BorderLayout.EAST);
        return c;
    }

    private JComponent settingRow(String title, String desc, JComponent control) {
        RoundedPanel c = new RoundedPanel(10, new BorderLayout(14, 0));
        c.setBorder(new EmptyBorder(12, 16, 12, 16));
        c.setAlignmentX(Component.LEFT_ALIGNMENT);
        c.setMaximumSize(new Dimension(Integer.MAX_VALUE, 80));

        JPanel left = new JPanel();
        left.setLayout(new BoxLayout(left, BoxLayout.Y_AXIS));
        left.setOpaque(false);
        JLabel t = new JLabel(title); t.setForeground(Theme.TEXT); t.setFont(Theme.H1);
        JLabel d = new JLabel("<html><div style='color:#8c8e96'>" + desc + "</div></html>"); d.setFont(Theme.SMALL);
        left.add(t); left.add(d);

        c.add(left,    BorderLayout.CENTER);
        c.add(control, BorderLayout.EAST);
        return c;
    }

    private JComponent keyPickerLabel(String current) {
        JButton b = pretty(current);
        b.addActionListener(e -> {
            String s = JOptionPane.showInputDialog(frame,
                    "GLFW key code (e.g. 269 = End, 256 = Esc, 344 = Right Shift):",
                    "Panic hotkey", JOptionPane.PLAIN_MESSAGE);
            if (s != null && !s.isBlank()) {
                try {
                    int k = Integer.parseInt(s.trim());
                    // Bind the Kill module to this key.
                    var kill = com.vanilla.Vanilla.MODULES.get("Kill");
                    if (kill != null) { kill.bind().set(k); b.setText(String.valueOf(k)); }
                } catch (NumberFormatException ignored) {}
            }
        });
        return b;
    }

    private JButton pretty(String text) {
        JButton b = new JButton(text) {
            @Override protected void paintComponent(Graphics g0) {
                Graphics2D g = (Graphics2D) g0.create();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.setColor(getModel().isPressed() ? Theme.ACCENT_DIM
                         : getModel().isRollover() ? Theme.ACCENT.darker()
                         : Theme.ACCENT);
                g.fillRoundRect(0, 0, getWidth(), getHeight(), 10, 10);
                g.setColor(Theme.BG);
                g.setFont(Theme.BODY_B);
                FontMetrics fm = g.getFontMetrics();
                int x = (getWidth()  - fm.stringWidth(getText())) / 2;
                int y = (getHeight() + fm.getAscent() - fm.getDescent()) / 2;
                g.drawString(getText(), x, y);
                g.dispose();
            }
        };
        b.setBorderPainted(false);
        b.setContentAreaFilled(false);
        b.setFocusPainted(false);
        b.setOpaque(false);
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.setPreferredSize(new Dimension(110, 34));
        return b;
    }

    // -------- live --------

    private void refresh() {
        boolean hooked = isHookedFn.get();
        if (hooked) {
            statusBadge.setText("  HOOKED  ");
            statusBadge.setBackground(Theme.ACCENT_DIM);
            statusBadge.setForeground(Theme.TEXT);
        } else {
            statusBadge.setText("  IDLE  ");
            statusBadge.setBackground(Theme.BG_SELECTED);
            statusBadge.setForeground(Theme.TEXT_DIM);
        }

        if (logArea != null && logArea.isShowing()) {
            try (BufferedReader r = new BufferedReader(new FileReader(Log.path()))) {
                StringBuilder sb = new StringBuilder();
                String line;
                // last ~2000 lines
                java.util.ArrayDeque<String> ring = new java.util.ArrayDeque<>();
                while ((line = r.readLine()) != null) {
                    ring.addLast(line);
                    if (ring.size() > 2000) ring.removeFirst();
                }
                for (String s : ring) sb.append(s).append("\n");
                if (!sb.toString().equals(logArea.getText())) {
                    int pos = logArea.getCaretPosition();
                    logArea.setText(sb.toString());
                    logArea.setCaretPosition(Math.min(pos, logArea.getDocument().getLength()));
                }
            } catch (Exception ignored) {}
        }
    }

    private void runUninstall() {
        // Fire-and-forget the UNINSTALL batch if it's next to us; otherwise
        // delete the obvious stuff ourselves.
        try {
            java.io.File jar = new java.io.File(Loader.class.getProtectionDomain()
                    .getCodeSource().getLocation().toURI());
            java.io.File bat = new java.io.File(jar.getParentFile().getParentFile(), "UNINSTALL.bat");
            if (bat.exists()) {
                new ProcessBuilder("cmd.exe", "/c", "start", "", bat.getAbsolutePath()).start();
            } else {
                Toast.warn("Vanilla", "UNINSTALL.bat not found next to the install. Use CLEANER.bat from the release instead.");
            }
        } catch (Exception e) {
            Toast.error("Vanilla", e.getMessage());
        }
    }
}
