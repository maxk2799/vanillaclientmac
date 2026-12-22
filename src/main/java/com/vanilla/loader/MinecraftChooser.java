package com.vanilla.loader;

import com.sun.tools.attach.VirtualMachine;
import com.sun.tools.attach.VirtualMachineDescriptor;
import com.vanilla.gui.Theme;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;

/**
 * Lists every running Minecraft JVM and lets the user pick which one to
 * inject into. Click INJECT in the launcher → this dialog opens → pick a
 * row → the daemon attaches to that specific PID.
 *
 * Shows the full ProcessHandle info line for each candidate so you can
 * tell apart multiple MC instances (fabric 26.4 vs vanilla 26.3, Modrinth
 * vs the official launcher, etc).
 */
public final class MinecraftChooser {

    public interface Injector { boolean attach(String pid); }

    public static void show(Window parent, Injector injector) {
        JDialog d = new JDialog(parent instanceof Frame ? (Frame) parent : null, "Choose Minecraft", true);
        d.setUndecorated(true);
        d.setSize(520, 380);
        d.setLocationRelativeTo(parent);
        d.getContentPane().setBackground(Theme.BG);

        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(Theme.BG);
        root.setBorder(BorderFactory.createLineBorder(Theme.DIVIDER, 1));

        // ---- titlebar ----
        JPanel bar = new JPanel(new BorderLayout());
        bar.setBackground(Theme.BG_PANEL);
        bar.setBorder(new EmptyBorder(10, 16, 10, 10));
        JLabel title = new JLabel("inject into");
        title.setForeground(Theme.TEXT);
        title.setFont(Theme.H1);
        bar.add(title, BorderLayout.WEST);

        JButton close = iconButton("×", () -> d.dispose());
        bar.add(close, BorderLayout.EAST);
        root.add(bar, BorderLayout.NORTH);

        // ---- list ----
        DefaultListModel<Candidate> model = new DefaultListModel<>();
        for (Candidate c : scan()) model.addElement(c);

        JList<Candidate> list = new JList<>(model);
        list.setBackground(Theme.BG);
        list.setForeground(Theme.TEXT);
        list.setSelectionBackground(Theme.BG_SELECTED);
        list.setFixedCellHeight(56);
        list.setBorder(new EmptyBorder(8, 8, 8, 8));
        list.setCellRenderer((JList<? extends Candidate> jl, Candidate v, int i, boolean sel, boolean foc) -> {
            JPanel p = new JPanel(new BorderLayout(10, 0));
            p.setBackground(sel ? Theme.BG_SELECTED : Theme.BG);
            p.setBorder(new EmptyBorder(8, 12, 8, 12));

            JLabel pid  = new JLabel("pid " + v.pid);
            pid.setForeground(Theme.ACCENT);
            pid.setFont(Theme.BODY_B);

            JLabel name = new JLabel(v.label);
            name.setForeground(Theme.TEXT);
            name.setFont(Theme.BODY);

            JPanel col = new JPanel();
            col.setLayout(new BoxLayout(col, BoxLayout.Y_AXIS));
            col.setOpaque(false);
            col.add(name);
            col.add(Box.createVerticalStrut(2));
            col.add(dim(v.hint));

            p.add(pid, BorderLayout.WEST);
            p.add(col, BorderLayout.CENTER);
            return p;
        });

        JScrollPane sc = new JScrollPane(list);
        sc.setBorder(null);
        sc.getViewport().setBackground(Theme.BG);
        root.add(sc, BorderLayout.CENTER);

        // ---- footer ----
        JPanel foot = new JPanel(new BorderLayout());
        foot.setBackground(Theme.BG_PANEL);
        foot.setBorder(new EmptyBorder(10, 16, 10, 16));

        JLabel hint;
        if (model.isEmpty()) {
            hint = new JLabel("no Minecraft JVMs found — launch Minecraft first");
            hint.setForeground(Theme.WARN);
        } else {
            hint = new JLabel(model.size() + " minecraft instance(s) running — pick one");
            hint.setForeground(Theme.TEXT_DIM);
        }
        hint.setFont(Theme.SMALL);
        foot.add(hint, BorderLayout.WEST);

        JButton inject = prettyPrimary("INJECT");
        inject.setEnabled(false);
        list.addListSelectionListener(e -> inject.setEnabled(list.getSelectedValue() != null));
        inject.addActionListener(e -> {
            Candidate c = list.getSelectedValue();
            if (c == null) return;
            d.dispose();
            new Thread(() -> {
                // Loader owns the single success/failure notification so a
                // manual inject cannot produce two tray popups.
                injector.attach(String.valueOf(c.pid));
            }, "vanilla-inject-chosen").start();
        });
        foot.add(inject, BorderLayout.EAST);
        root.add(foot, BorderLayout.SOUTH);

        // dragging
        DraggableSupport.enable(d, bar);

        d.setContentPane(root);
        d.setVisible(true);
    }

    // ------- scan -------

    public static final class Candidate {
        public final long pid;
        public final String label;
        public final String hint;
        public Candidate(long pid, String label, String hint) {
            this.pid = pid; this.label = label; this.hint = hint;
        }
    }

    public static List<Candidate> scan() {
        List<Candidate> out = new ArrayList<>();
        long self = ProcessHandle.current().pid();

        // strategy A: attach-API list
        for (VirtualMachineDescriptor d : VirtualMachine.list()) {
            try {
                long pid = Long.parseLong(d.id());
                if (pid == self) continue;
                if (looksLikeMc(d.displayName(), null)) {
                    out.add(new Candidate(pid, truncate(d.displayName(), 68), "attach-api"));
                }
            } catch (NumberFormatException ignored) {}
        }

        // strategy B: process walk
        ProcessHandle.allProcesses().forEach(ph -> {
            long pid = ph.pid();
            if (pid == self) return;
            if (out.stream().anyMatch(c -> c.pid == pid)) return;
            ph.info().command().ifPresent(exe -> {
                String low = exe.toLowerCase();
                if (!low.endsWith("java.exe") && !low.endsWith("javaw.exe")) return;
                String cmd = ph.info().commandLine().orElse("");
                if (cmd.isEmpty()) {
                    // No commandline (JVM owned by other user or privileged) —
                    // still offer it; the attach step will prove whether it's MC.
                    out.add(new Candidate(pid, "java.exe (" + pid + ")", "command line hidden"));
                } else if (looksLikeMc(null, cmd)) {
                    out.add(new Candidate(pid, truncate(launcherGuess(cmd), 68), "process-scan"));
                }
            });
        });
        return out;
    }

    private static String launcherGuess(String cmd) {
        String low = cmd.toLowerCase();
        if (low.contains("modrinth"))   return "Modrinth Launcher — Minecraft";
        if (low.contains("prismlauncher") || low.contains("multimc")) return "Prism / MultiMC — Minecraft";
        if (low.contains("tlauncher"))  return "TLauncher — Minecraft";
        if (low.contains("fabric"))     return "Fabric — Minecraft";
        if (low.contains("quilt"))      return "Quilt — Minecraft";
        if (low.contains("neoforged"))  return "NeoForge — Minecraft";
        if (low.contains("forge"))      return "Forge — Minecraft";
        if (low.contains(".minecraft")) return "Minecraft";
        return "java (" + cmd.substring(0, Math.min(60, cmd.length())) + "…)";
    }

    private static boolean looksLikeMc(String displayName, String cmd) {
        String[] needles = {
                "net.minecraft.client.main.Main", "net.fabricmc", "org.quiltmc",
                "net.neoforged", "net.minecraftforge", "cpw.mods.bootstraplauncher",
                ".minecraft", "/minecraft/", "\\minecraft\\", "modrinth", "tlauncher",
                "prismlauncher", "multimc", "moonsworth"
        };
        String hay = (displayName == null ? "" : displayName.toLowerCase())
                + " " + (cmd == null ? "" : cmd.toLowerCase());
        for (String n : needles) if (hay.contains(n.toLowerCase())) return true;
        return false;
    }

    private static String truncate(String s, int n) {
        if (s == null) return "";
        return s.length() <= n ? s : s.substring(0, n - 1) + "…";
    }

    // ------- widgets -------

    private static JButton iconButton(String glyph, Runnable onClick) {
        JButton b = new JButton(glyph);
        b.setBorderPainted(false);
        b.setContentAreaFilled(false);
        b.setFocusPainted(false);
        b.setForeground(Theme.TEXT_DIM);
        b.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 18));
        b.setPreferredSize(new Dimension(30, 24));
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.addActionListener(e -> onClick.run());
        return b;
    }

    private static JButton prettyPrimary(String text) {
        JButton b = new JButton(text) {
            @Override protected void paintComponent(Graphics g0) {
                Graphics2D g = (Graphics2D) g0.create();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                Color bg = !isEnabled() ? Theme.BG_SELECTED
                        : (getModel().isPressed()  ? Theme.ACCENT_DIM
                        :  getModel().isRollover() ? Theme.ACCENT.brighter()
                        :  Theme.ACCENT);
                g.setColor(bg);
                g.fillRoundRect(0, 0, getWidth(), getHeight(), 8, 8);
                g.setColor(isEnabled() ? Theme.BG : Theme.TEXT_MUTED);
                g.setFont(Theme.BODY_B);
                FontMetrics fm = g.getFontMetrics();
                int x = (getWidth() - fm.stringWidth(getText())) / 2;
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
        b.setPreferredSize(new Dimension(110, 32));
        return b;
    }

    private static JLabel dim(String s) {
        JLabel l = new JLabel(s);
        l.setForeground(Theme.TEXT_MUTED);
        l.setFont(Theme.SMALL);
        return l;
    }
}
