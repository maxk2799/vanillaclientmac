package com.vanilla.gui;

import com.vanilla.Vanilla;
import com.vanilla.module.Category;
import com.vanilla.module.Module;

import javax.swing.*;
import java.awt.*;
import java.util.EnumMap;
import java.util.Map;

/**
 * Lightweight Swing-based click GUI. We draw in a Swing frame rather than
 * via MC's rendering pipeline — keeps us off GL, zero mapping risk, and lets
 * us always open even if render hooks fail. Hotkey (default F9) toggles it.
 *
 * The hotkey is hooked via a global AWT KeyEventDispatcher installed once,
 * because MC's own keyboard polling runs through LWJGL and ignores AWT.
 */
public final class ClickGUI {

    private JFrame frame;
    private final Map<Category, DefaultListModel<Module>> models = new EnumMap<>(Category.class);

    public void initialise() {
        installHotkey();
    }

    public void render() { /* offloaded to Swing EDT */ }

    public void dispose() {
        if (frame != null) { frame.dispose(); frame = null; }
    }

    private void installHotkey() {
        KeyboardFocusManager.getCurrentKeyboardFocusManager().addKeyEventDispatcher(e -> {
            if (e.getID() != java.awt.event.KeyEvent.KEY_PRESSED) return false;
            // Right Shift only — ignore the left-side shift so chat / sneak binds
            // don't pop the menu.
            if (e.getKeyCode() == java.awt.event.KeyEvent.VK_SHIFT
                    && e.getKeyLocation() == java.awt.event.KeyEvent.KEY_LOCATION_RIGHT) {
                toggle();
            }
            return false;
        });
    }

    public void toggle() {
        if (frame == null || !frame.isVisible()) open();
        else frame.setVisible(false);
    }

    private void open() {
        if (frame != null) { frame.setVisible(true); return; }
        SwingUtilities.invokeLater(this::buildFrame);
    }

    private void buildFrame() {
        frame = new JFrame("Vanilla " + Vanilla.VERSION + " — " + Vanilla.TARGET_MC + " — Right Shift to toggle");
        frame.setDefaultCloseOperation(JFrame.HIDE_ON_CLOSE);
        frame.setSize(640, 420);
        frame.setLocationRelativeTo(null);
        frame.setAlwaysOnTop(true);

        JTabbedPane tabs = new JTabbedPane();
        for (Category c : Category.values()) tabs.addTab(c.display, buildTab(c));
        frame.setContentPane(tabs);
        frame.setVisible(true);
    }

    private JComponent buildTab(Category c) {
        DefaultListModel<Module> m = new DefaultListModel<>();
        for (Module mod : Vanilla.MODULES.byCategory(c)) m.addElement(mod);
        models.put(c, m);

        JList<Module> list = new JList<>(m);
        list.setCellRenderer((JList<? extends Module> jl, Module v, int i, boolean sel, boolean foc) -> {
            JPanel p = new JPanel(new BorderLayout());
            JLabel name = new JLabel("  " + v.name + "  ");
            name.setFont(name.getFont().deriveFont(Font.BOLD));
            name.setForeground(v.isEnabled() ? new Color(80, 200, 120) : new Color(220, 220, 220));
            JLabel desc = new JLabel("  " + v.description + "  ");
            desc.setForeground(new Color(150, 150, 150));
            p.add(name, BorderLayout.WEST);
            p.add(desc, BorderLayout.CENTER);
            p.setBackground(sel ? new Color(45, 48, 55) : new Color(28, 30, 34));
            return p;
        });
        list.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override public void mouseClicked(java.awt.event.MouseEvent e) {
                int idx = list.locationToIndex(e.getPoint());
                if (idx < 0) return;
                Module mod = m.get(idx);
                if (e.getClickCount() == 2) openSettings(mod);
                else mod.toggle();
                list.repaint();
            }
        });

        JScrollPane sc = new JScrollPane(list);
        sc.getViewport().setBackground(new Color(28, 30, 34));
        return sc;
    }

    private void openSettings(Module mod) {
        JDialog d = new JDialog(frame, mod.name, false);
        d.setSize(360, 320);
        d.setLocationRelativeTo(frame);
        JPanel body = new JPanel();
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
        for (var s : mod.settings()) {
            JPanel row = new JPanel(new BorderLayout());
            row.add(new JLabel(s.name + ": "), BorderLayout.WEST);
            row.add(new JLabel(String.valueOf(s.get())), BorderLayout.CENTER);
            body.add(row);
        }
        d.setContentPane(new JScrollPane(body));
        d.setVisible(true);
    }
}
