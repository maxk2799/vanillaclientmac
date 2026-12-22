package com.vanilla.loader;

import com.vanilla.gui.Theme;
import com.vanilla.gui.widget.RoundedPanel;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.io.BufferedReader;
import java.io.FileReader;
import java.util.function.Supplier;

/**
 * Vape-style launcher window. Compact, dark, single focus:
 *
 *     ┌──────────────────────────────────────┐
 *     │  V  VANILLA                      ×   │
 *     │                                      │
 *     │        ┌────────────────────┐        │
 *     │        │  ⬤  HOOKED         │        │
 *     │        └────────────────────┘        │
 *     │                                      │
 *     │   [ enter key                  ]     │
 *     │                                      │
 *     │        ┌──────────────┐              │
 *     │        │    INJECT    │              │
 *     │        └──────────────┘              │
 *     │                                      │
 *     │   target: Minecraft Java 26.x        │
 *     │   update · logs · advanced           │
 *     └──────────────────────────────────────┘
 *
 * Small (~460×360). Advanced link opens the detailed tabs (status /
 * actions / logs / settings) in a secondary window.
 */
public final class ControlPanel {

    private JFrame frame;
    private JLabel statusLabel;
    private StatusDot statusDot;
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

    // ============================================================
    //  main (launcher) window
    // ============================================================

    private void build() {
        frame = new JFrame("Vanilla");
        frame.setDefaultCloseOperation(JFrame.HIDE_ON_CLOSE);
        frame.setResizable(false);
        frame.setUndecorated(true);
        frame.setSize(480, 440);
        frame.setLocationRelativeTo(null);
        frame.getContentPane().setBackground(Theme.BG);
        try { frame.setIconImage(buildAppIcon()); } catch (Throwable ignored) {}

        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(Theme.BG);
        root.setBorder(BorderFactory.createLineBorder(Theme.DIVIDER, 1));

        // ---- custom titlebar ----
        JPanel titlebar = new JPanel(new BorderLayout());
        titlebar.setBackground(Theme.BG_PANEL);
        titlebar.setBorder(new EmptyBorder(8, 14, 8, 8));

        JLabel barTitle = new JLabel("vanilla");
        barTitle.setForeground(Theme.TEXT_DIM);
        barTitle.setFont(Theme.SMALL);
        titlebar.add(barTitle, BorderLayout.WEST);

        JPanel btns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 2, 0));
        btns.setOpaque(false);
        JButton min = winButton("—", () -> frame.setState(JFrame.ICONIFIED));
        JButton close = winButton("×", () -> frame.setVisible(false));
        btns.add(min); btns.add(close);
        titlebar.add(btns, BorderLayout.EAST);

        DraggableSupport.enable(frame, titlebar);
        root.add(titlebar, BorderLayout.NORTH);

        // ---- body ----
        JPanel body = new JPanel();
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
        body.setBackground(Theme.BG);
        body.setBorder(new EmptyBorder(22, 32, 20, 32));
        body.add(buildBrand());
        body.add(Box.createVerticalStrut(18));
        body.add(buildStatusPill());
        body.add(Box.createVerticalStrut(6));
        detailLabel = new JLabel(InjectState.message, SwingConstants.CENTER);
        detailLabel.setFont(Theme.SMALL);
        detailLabel.setForeground(Theme.TEXT_MUTED);
        detailLabel.setAlignmentX(Component.CENTER_ALIGNMENT);
        body.add(detailLabel);
        body.add(Box.createVerticalStrut(14));
        body.add(buildKeyField());
        body.add(Box.createVerticalStrut(14));
        body.add(buildInjectButton());
        body.add(Box.createVerticalGlue());
        body.add(buildFooter());
        root.add(body, BorderLayout.CENTER);

        frame.setContentPane(root);
        frame.setVisible(true);

        new Timer(900, e -> refreshStatus()).start();
    }

    private JButton winButton(String text, Runnable onClick) {
        JButton b = new JButton(text) {
            @Override protected void paintComponent(Graphics g0) {
                Graphics2D g = (Graphics2D) g0.create();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.setColor(getModel().isRollover()
                        ? (text.equals("×") ? Theme.DANGER : Theme.BG_SELECTED)
                        : Theme.BG_PANEL);
                g.fillRect(0, 0, getWidth(), getHeight());
                g.setColor(getModel().isRollover() && text.equals("×") ? Color.WHITE : Theme.TEXT_DIM);
                g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 14));
                FontMetrics fm = g.getFontMetrics();
                g.drawString(text, (getWidth() - fm.stringWidth(text)) / 2,
                             (getHeight() + fm.getAscent() - fm.getDescent()) / 2);
                g.dispose();
            }
        };
        b.setBorderPainted(false);
        b.setContentAreaFilled(false);
        b.setFocusPainted(false);
        b.setOpaque(false);
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.setPreferredSize(new Dimension(32, 22));
        b.addActionListener(e -> onClick.run());
        return b;
    }

    // -------- brand --------

    private JComponent buildBrand() {
        JPanel row = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 0));
        row.setOpaque(false);
        row.setAlignmentX(Component.CENTER_ALIGNMENT);

        JLabel logo = new JLabel() {
            @Override protected void paintComponent(Graphics g0) {
                Graphics2D g = (Graphics2D) g0.create();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                // rounded tile
                g.setColor(Theme.BG_PANEL);
                g.fillRoundRect(0, 0, getWidth(), getHeight(), 10, 10);
                g.setColor(Theme.ACCENT);
                g.fillRect(0, 0, 3, getHeight());
                g.setColor(Theme.TEXT);
                g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 20));
                FontMetrics fm = g.getFontMetrics();
                String s = "V";
                int x = (getWidth() - fm.stringWidth(s)) / 2;
                int y = (getHeight() + fm.getAscent() - fm.getDescent()) / 2 - 1;
                g.drawString(s, x, y);
                g.dispose();
            }
        };
        logo.setPreferredSize(new Dimension(34, 34));

        JLabel name = new JLabel("VANILLA");
        name.setForeground(Theme.TEXT);
        name.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 22));

        versionLabel = new JLabel("  v" + Updater.VERSION + "  •  " + Updater.statusMsg());
        versionLabel.setForeground(Theme.TEXT_MUTED);
        versionLabel.setFont(Theme.SMALL);

        row.add(logo);
        row.add(name);
        row.add(versionLabel);
        return row;
    }

    private JLabel versionLabel;

    // -------- status pill --------

    private JComponent buildStatusPill() {
        RoundedPanel pill = new RoundedPanel(20, new FlowLayout(FlowLayout.CENTER, 10, 6)) {
            @Override public Dimension getMaximumSize() { return new Dimension(240, 36); }
        };
        pill.setBackground(Theme.BG_PANEL);
        pill.setAlignmentX(Component.CENTER_ALIGNMENT);

        statusDot = new StatusDot();
        statusDot.setPreferredSize(new Dimension(12, 12));

        statusLabel = new JLabel("IDLE");
        statusLabel.setForeground(Theme.TEXT_DIM);
        statusLabel.setFont(Theme.BODY_B);

        pill.add(statusDot);
        pill.add(statusLabel);
        return pill;
    }

    // -------- key field --------

    private JComponent buildKeyField() {
        JPanel row = new JPanel(new BorderLayout());
        row.setOpaque(false);
        row.setAlignmentX(Component.CENTER_ALIGNMENT);
        row.setMaximumSize(new Dimension(380, 38));

        JTextField field = new JTextField();
        field.setText("coming soon — paid tier");
        field.setEnabled(false);
        field.setDisabledTextColor(Theme.TEXT_MUTED);
        field.setFont(Theme.MONO);
        field.setBackground(Theme.BG_PANEL);
        field.setForeground(Theme.TEXT);
        field.setCaretColor(Theme.ACCENT);
        field.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Theme.DIVIDER, 1, true),
                new EmptyBorder(8, 12, 8, 12)));

        row.add(field, BorderLayout.CENTER);
        return row;
    }

    // -------- inject button --------

    private JComponent buildInjectButton() {
        PrettyButton b = new PrettyButton("INJECT");
        b.setAlignmentX(Component.CENTER_ALIGNMENT);
        b.setPreferredSize(new Dimension(220, 44));
        b.setMaximumSize(new Dimension(220, 44));
        b.addActionListener(e -> {
            // Open the chooser so the user explicitly picks the MC instance
            // to inject into (instead of us guessing). Chooser calls back
            // into Loader.injectInto(selfJar, pid, label).
            try {
                java.io.File selfJar = new java.io.File(
                        Loader.class.getProtectionDomain().getCodeSource().getLocation().toURI());
                MinecraftChooser.show(frame,
                        pid -> Loader.injectInto(selfJar, pid, "pid " + pid));
            } catch (Exception ex) {
                Toast.error("Vanilla", "couldn't open chooser: " + ex.getMessage());
            }
        });
        return b;
    }

    // -------- footer --------

    private JComponent buildFooter() {
        JPanel col = new JPanel();
        col.setLayout(new BoxLayout(col, BoxLayout.Y_AXIS));
        col.setOpaque(false);
        col.setAlignmentX(Component.CENTER_ALIGNMENT);

        JLabel target = new JLabel("target: Minecraft Java 26.x", SwingConstants.CENTER);
        target.setForeground(Theme.TEXT_MUTED);
        target.setFont(Theme.SMALL);
        target.setAlignmentX(Component.CENTER_ALIGNMENT);

        JPanel links = new JPanel(new FlowLayout(FlowLayout.CENTER, 14, 0));
        links.setOpaque(false);
        links.add(linkLabel("update", () -> {
            // run a fresh check then either apply (if update found) or open
            // the release page (if not / if API failed / if private repo).
            new Thread(() -> {
                Updater.check();
                SwingUtilities.invokeLater(() -> {
                    if (Updater.status() == Updater.Status.UPDATE_AVAILABLE
                            && Updater.pending() != null
                            && Updater.pending().exeUrl != null) {
                        Updater.applyPending();
                    } else {
                        Updater.applyPending(); // fallback: opens release page
                    }
                });
            }, "vanilla-update-click").start();
        }));
        links.add(dim(" · "));
        links.add(linkLabel("logs",     this::openLogWindow));
        links.add(dim(" · "));
        links.add(linkLabel("advanced", this::openAdvanced));
        links.add(dim(" · "));
        links.add(linkLabel("uninstall", this::runUninstall));

        col.add(target);
        col.add(Box.createVerticalStrut(6));
        col.add(links);
        return col;
    }

    private JComponent linkLabel(String text, Runnable onClick) {
        JLabel l = new JLabel(text);
        l.setForeground(Theme.ACCENT);
        l.setFont(Theme.SMALL);
        l.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        l.addMouseListener(new MouseAdapter() {
            @Override public void mouseEntered(MouseEvent e) { l.setForeground(Theme.ACCENT.brighter()); }
            @Override public void mouseExited (MouseEvent e) { l.setForeground(Theme.ACCENT); }
            @Override public void mouseClicked(MouseEvent e) { onClick.run(); }
        });
        return l;
    }

    private JComponent dim(String s) {
        JLabel l = new JLabel(s);
        l.setForeground(Theme.TEXT_MUTED);
        l.setFont(Theme.SMALL);
        return l;
    }

    // ============================================================
    //  secondary: logs + advanced
    // ============================================================

    private JFrame logFrame;
    private void openLogWindow() {
        if (logFrame != null) { logFrame.setVisible(true); logFrame.toFront(); return; }
        logFrame = new JFrame("Vanilla — Logs");
        logFrame.setDefaultCloseOperation(JFrame.HIDE_ON_CLOSE);
        logFrame.setSize(720, 460);
        logFrame.setLocationRelativeTo(frame);
        logFrame.getContentPane().setBackground(Theme.BG);

        logArea = new JTextArea();
        logArea.setBackground(Theme.BG_PANEL);
        logArea.setForeground(Theme.TEXT);
        logArea.setFont(Theme.MONO);
        logArea.setEditable(false);
        logArea.setBorder(new EmptyBorder(8, 10, 8, 10));

        JScrollPane sc = new JScrollPane(logArea);
        sc.setBorder(null);
        sc.getViewport().setBackground(Theme.BG_PANEL);
        logFrame.setContentPane(sc);
        logFrame.setVisible(true);

        new Timer(1000, e -> refreshLogs()).start();
    }

    private JFrame advFrame;
    private void openAdvanced() {
        if (advFrame != null) { advFrame.setVisible(true); advFrame.toFront(); return; }
        advFrame = new JFrame("Vanilla — Advanced");
        advFrame.setDefaultCloseOperation(JFrame.HIDE_ON_CLOSE);
        advFrame.setSize(560, 440);
        advFrame.setLocationRelativeTo(frame);
        advFrame.getContentPane().setBackground(Theme.BG);

        JPanel p = new JPanel();
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.setBackground(Theme.BG);
        p.setBorder(new EmptyBorder(16, 20, 16, 20));

        p.add(advRow("Attach now",     "Manually re-scan processes and attach to any Minecraft JVM.",   "Attach", () -> {
            if (manualAttach != null) manualAttach.run();
        }));
        p.add(Box.createVerticalStrut(8));
        p.add(advRow("Check for updates", "Query GitHub Releases API for a newer tag.",               "Check",   Updater::check));
        p.add(Box.createVerticalStrut(8));
        p.add(advRow("Update now",     "Download and install the pending update (verifies SHA-256).", "Update",  Updater::applyPending));
        p.add(Box.createVerticalStrut(8));
        p.add(advRow("Panic hotkey",   "Change the in-game key that kills the client (default End).", "Rebind",  this::rebindPanic));
        p.add(Box.createVerticalStrut(8));
        p.add(advRow("Uninstall",      "Run the installed uninstaller + clear startup entry.",        "Uninstall", this::runUninstall));

        advFrame.setContentPane(new JScrollPane(p) {{
            setBorder(null); getViewport().setBackground(Theme.BG);
        }});
        advFrame.setVisible(true);
    }

    private RoundedPanel advRow(String title, String desc, String btn, Runnable onClick) {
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

        PrettyButton b = new PrettyButton(btn);
        b.setPreferredSize(new Dimension(110, 34));
        b.addActionListener(e -> onClick.run());

        c.add(left, BorderLayout.CENTER);
        c.add(b,    BorderLayout.EAST);
        return c;
    }

    private void rebindPanic() {
        String s = JOptionPane.showInputDialog(frame,
                "GLFW keycode for panic:\n  End = 269\n  Esc = 256\n  Right Shift = 344\n  H = 72",
                "Rebind panic hotkey", JOptionPane.PLAIN_MESSAGE);
        if (s == null || s.isBlank()) return;
        try {
            int k = Integer.parseInt(s.trim());
            var kill = com.vanilla.Vanilla.MODULES.get("Kill");
            if (kill != null) { kill.bind().set(k); Toast.info("Vanilla", "Panic bound to GLFW " + k); }
        } catch (NumberFormatException ignored) {}
    }

    private void runUninstall() {
        int ok = JOptionPane.showConfirmDialog(frame,
                "Uninstall Vanilla now?\n\nRemoves the install, Start Menu entry, startup shortcut,\n" +
                "and Add/Remove Programs registration. Logs and config in\n%APPDATA%\\Vanilla stay (use CLEANER for full wipe).",
                "Uninstall Vanilla", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
        if (ok != JOptionPane.YES_OPTION) return;

        try {
            // Find our own Vanilla.exe on disk and launch it with --uninstall.
            // The spawned process kills the current one (same PID skip)
            // then self-cleans install dir, shortcuts, registry, etc.
            java.io.File exe = resolveInstalledExe();
            if (exe == null) {
                Toast.error("Vanilla", "Couldn't locate installed Vanilla.exe to uninstall. Try Settings → Apps → Vanilla.");
                return;
            }
            new ProcessBuilder(exe.getAbsolutePath(), "--uninstall").start();
            // Give the spawned uninstaller a moment to grab the lock, then exit so
            // it can delete our files.
            Timer t = new Timer(400, e -> System.exit(0));
            t.setRepeats(false);
            t.start();
        } catch (Exception e) {
            Toast.error("Vanilla", "Uninstall failed: " + e.getMessage());
        }
    }

    private static java.io.File resolveInstalledExe() {
        // The jpackage layout: <install>\app\vanilla-all-*.jar
        //                      <install>\Vanilla.exe
        try {
            java.io.File jar = new java.io.File(Loader.class.getProtectionDomain()
                    .getCodeSource().getLocation().toURI());
            java.io.File app = jar.getParentFile();
            if (app == null) return null;
            java.io.File root = app.getParentFile();
            if (root == null) return null;
            java.io.File exe = new java.io.File(root, "Vanilla.exe");
            if (exe.exists()) return exe;
        } catch (Exception ignored) {}
        // Fallback: guess the install path.
        java.io.File guess = new java.io.File(SelfInstaller.INSTALL_DIR, "Vanilla.exe");
        return guess.exists() ? guess : null;
    }

    // -------- live --------

    private void refreshStatus() {
        boolean hooked = isHookedFn.get();
        // pill reflects the richer InjectState if we have one
        InjectState.Status is = InjectState.status;
        String labelText; Color labelColor;
        switch (is) {
            // InjectState is process-lifetime state. If the game exits, the
            // attached set is cleaned by the scanner and the old SUCCESS
            // value must not leave the panel stuck on HOOKED.
            case SUCCESS     -> { labelText = hooked ? "HOOKED" : "IDLE";
                                  labelColor = hooked ? Theme.TEXT : Theme.TEXT_DIM; }
            case INJECTING   -> { labelText = "INJECTING…"; labelColor = Theme.WARN;      hooked = false; }
            case SCANNING    -> { labelText = "SCANNING…";  labelColor = Theme.TEXT_DIM;  hooked = false; }
            case NO_MC_FOUND -> { labelText = "NO MC";      labelColor = Theme.DANGER;    hooked = false; }
            case FAILED      -> { labelText = "FAILED";     labelColor = Theme.DANGER;    hooked = false; }
            default          -> { labelText = hooked ? "HOOKED" : "IDLE";
                                  labelColor = hooked ? Theme.TEXT : Theme.TEXT_DIM; }
        }
        statusLabel.setText(labelText);
        statusLabel.setForeground(labelColor);
        statusDot.setState(hooked);
        statusDot.repaint();

        // detail line under the status pill — tells user WHY if failed
        if (detailLabel != null) {
            detailLabel.setText(InjectState.message);
            detailLabel.setForeground(switch (is) {
                case SUCCESS    -> Theme.ACCENT;
                case FAILED, NO_MC_FOUND -> Theme.DANGER;
                case INJECTING, SCANNING -> Theme.WARN;
                default         -> Theme.TEXT_MUTED;
            });
        }

        if (versionLabel != null) {
            Color c = switch (Updater.status()) {
                case UPDATE_AVAILABLE -> Theme.WARN;
                case UP_TO_DATE       -> Theme.ACCENT;
                case CHECK_FAILED     -> Theme.DANGER;
                default               -> Theme.TEXT_MUTED;
            };
            versionLabel.setText("  v" + Updater.VERSION + "  •  " + Updater.statusMsg());
            versionLabel.setForeground(c);
        }
    }

    private JLabel detailLabel;

    private void refreshLogs() {
        if (logArea == null || !logArea.isShowing()) return;
        try (BufferedReader r = new BufferedReader(new FileReader(Log.path()))) {
            java.util.ArrayDeque<String> ring = new java.util.ArrayDeque<>();
            String line;
            while ((line = r.readLine()) != null) {
                ring.addLast(line);
                if (ring.size() > 2000) ring.removeFirst();
            }
            StringBuilder sb = new StringBuilder();
            for (String s : ring) sb.append(s).append('\n');
            String neu = sb.toString();
            if (!neu.equals(logArea.getText())) {
                logArea.setText(neu);
                logArea.setCaretPosition(logArea.getDocument().getLength());
            }
        } catch (Exception ignored) {}
    }

    // ============================================================
    //  widgets
    // ============================================================

    private static final class StatusDot extends JComponent {
        private boolean on = false;
        private float pulse = 0f;
        private final Timer anim;

        StatusDot() {
            anim = new Timer(60, e -> { pulse = (pulse + 0.08f) % 1.0f; repaint(); });
            anim.start();
        }

        void setState(boolean on) { this.on = on; }

        @Override protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            Color core  = on ? Theme.ACCENT : Theme.DANGER;
            Color halo  = new Color(core.getRed(), core.getGreen(), core.getBlue(), 90);

            // pulsing halo while hooked
            if (on) {
                int haloSize = (int)(14 + pulse * 6);
                g.setColor(halo);
                g.fillOval((getWidth() - haloSize) / 2, (getHeight() - haloSize) / 2, haloSize, haloSize);
            }
            int size = 10;
            g.setColor(core);
            g.fillOval((getWidth() - size) / 2, (getHeight() - size) / 2, size, size);
            g.dispose();
        }
    }

    private static final class PrettyButton extends JButton {
        PrettyButton(String text) {
            super(text);
            setBorderPainted(false);
            setContentAreaFilled(false);
            setFocusPainted(false);
            setOpaque(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        }
        @Override protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            Color base = Theme.ACCENT;
            Color bg = getModel().isPressed() ? Theme.ACCENT_DIM
                     : getModel().isRollover() ? base.brighter() : base;
            g.setColor(bg);
            g.fillRoundRect(0, 0, getWidth(), getHeight(), 10, 10);
            g.setColor(Theme.BG);
            g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 13));
            FontMetrics fm = g.getFontMetrics();
            int x = (getWidth() - fm.stringWidth(getText())) / 2;
            int y = (getHeight() + fm.getAscent() - fm.getDescent()) / 2;
            g.drawString(getText(), x, y);
            g.dispose();
        }
    }

    private BufferedImage buildAppIcon() {
        int s = 64;
        BufferedImage img = new BufferedImage(s, s, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(Theme.BG_PANEL);
        g.fillRoundRect(0, 0, s, s, 14, 14);
        g.setColor(Theme.ACCENT);
        g.fillRect(0, 0, 6, s);
        g.setColor(Theme.TEXT);
        g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 36));
        FontMetrics fm = g.getFontMetrics();
        g.drawString("V", (s - fm.stringWidth("V")) / 2 + 2, (s + fm.getAscent() - fm.getDescent()) / 2);
        g.dispose();
        return img;
    }
}
