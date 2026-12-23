package com.vanilla.gui;

import com.vanilla.Vanilla;
import com.vanilla.gui.widget.ModuleCard;
import com.vanilla.module.Category;
import com.vanilla.module.Module;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.EnumMap;
import java.util.Map;

/**
 * Dark-themed click GUI. Left sidebar = categories (coloured dots +
 * selection highlight), right pane = scrolling list of module cards.
 * Right Shift toggles visibility (handled by KeyBridge, not AWT).
 */
public final class ClickGUI {

    private JFrame frame;
    private JPanel rightPane;
    private final Map<Category, JPanel> pages = new EnumMap<>(Category.class);
    private Category current = Category.COMBAT;
    private boolean isOpen = false;

    public void initialise() {
        // Hotkey is now handled by KeyBridge via ASM patch
        // No need for AWT KeyEventDispatcher
        com.vanilla.loader.Log.info("ClickGUI initialised - Right Shift to toggle");
    }
    
    public void render() { /* Swing EDT handles us */ }
    public void dispose() { if (frame != null) { frame.dispose(); frame = null; isOpen = false; } }
    
    public boolean isOpen() { return isOpen; }

    public void toggle() {
        if (frame == null || !frame.isVisible()) {
            open();
        } else {
            frame.setVisible(false);
            isOpen = false;
        }
    }

    private void open() {
        if (frame != null) { 
            frame.setVisible(true);
            frame.toFront();
            frame.requestFocus();
            isOpen = true;
            return; 
        }
        SwingUtilities.invokeLater(this::buildFrame);
    }

    private void buildFrame() {
        frame = new JFrame("Vanilla " + Vanilla.VERSION + " — " + Vanilla.TARGET_MC);
        frame.setDefaultCloseOperation(JFrame.HIDE_ON_CLOSE);
        frame.setSize(820, 540);
        frame.setLocationRelativeTo(null);
        frame.setAlwaysOnTop(true);
        frame.getContentPane().setBackground(Theme.BG);
        
        // Make frame undecorated for a cleaner look
        frame.setUndecorated(true);
        
        // Add close button functionality
        addCloseButton(frame);

        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(Theme.BG);
        root.setBorder(new EmptyBorder(0, 0, 0, 0));

        root.add(buildSidebar(), BorderLayout.WEST);
        root.add(buildRight(),   BorderLayout.CENTER);

        frame.setContentPane(root);
        frame.setVisible(true);
        isOpen = true;
        com.vanilla.loader.Log.info("ClickGUI opened");
    }
    
    private void addCloseButton(JFrame frame) {
        JButton closeButton = new JButton("×");
        closeButton.setSize(30, 30);
        closeButton.setLocation(frame.getWidth() - 35, 5);
        closeButton.setBackground(Theme.BG_PANEL);
        closeButton.setForeground(Theme.TEXT);
        closeButton.setBorderPainted(false);
        closeButton.setFocusPainted(false);
        closeButton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        closeButton.addActionListener(e -> frame.setVisible(false));
        closeButton.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                closeButton.setBackground(Theme.DANGER);
            }
            @Override
            public void mouseExited(MouseEvent e) {
                closeButton.setBackground(Theme.BG_PANEL);
            }
        });
        frame.add(closeButton);
    }

    // ------- sidebar -------

    private JPanel buildSidebar() {
        JPanel bar = new JPanel();
        bar.setLayout(new BoxLayout(bar, BoxLayout.Y_AXIS));
        bar.setBackground(Theme.BG_PANEL);
        bar.setPreferredSize(new Dimension(170, 0));
        bar.setBorder(new EmptyBorder(16, 0, 16, 0));

        JLabel title = new JLabel("  VANILLA");
        title.setForeground(Theme.ACCENT);
        title.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 16));
        title.setBorder(new EmptyBorder(0, 10, 4, 10));
        bar.add(title);

        JLabel sub = new JLabel("  " + Vanilla.TARGET_MC);
        sub.setForeground(Theme.TEXT_MUTED);
        sub.setFont(Theme.SMALL);
        sub.setBorder(new EmptyBorder(0, 10, 16, 10));
        bar.add(sub);

        for (Category c : Category.values()) bar.add(sidebarItem(c));
        bar.add(Box.createVerticalGlue());

        JLabel foot = new JLabel("  Right Shift • End to kill");
        foot.setForeground(Theme.TEXT_MUTED);
        foot.setFont(Theme.SMALL);
        foot.setBorder(new EmptyBorder(4, 10, 2, 10));
        bar.add(foot);
        return bar;
    }

    private JComponent sidebarItem(Category c) {
        JPanel row = new JPanel(new BorderLayout(10, 0)) {
            @Override protected void paintComponent(Graphics g0) {
                super.paintComponent(g0);
                if (c == current) {
                    Graphics2D g = (Graphics2D) g0.create();
                    g.setColor(Theme.BG_SELECTED);
                    g.fillRect(0, 0, getWidth(), getHeight());
                    g.setColor(Theme.categoryAccent(c.display));
                    g.fillRect(0, 0, 3, getHeight());
                    g.dispose();
                }
            }
        };
        row.setOpaque(false);
        row.setBorder(new EmptyBorder(10, 16, 10, 10));
        row.setPreferredSize(new Dimension(170, 36));
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        row.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

        JPanel dot = new JPanel() {
            @Override protected void paintComponent(Graphics g0) {
                Graphics2D g = (Graphics2D) g0.create();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.setColor(Theme.categoryAccent(c.display));
                g.fillOval(0, 4, 8, 8);
                g.dispose();
            }
        };
        dot.setOpaque(false);
        dot.setPreferredSize(new Dimension(10, 16));

        JLabel label = new JLabel(c.display);
        label.setForeground(c == current ? Theme.TEXT : Theme.TEXT_DIM);
        label.setFont(Theme.BODY_B);

        row.add(dot, BorderLayout.WEST);
        row.add(label, BorderLayout.CENTER);

        row.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                select(c);
            }
            @Override public void mouseEntered(MouseEvent e) {
                if (c != current) label.setForeground(Theme.TEXT);
                row.repaint();
            }
            @Override public void mouseExited(MouseEvent e) {
                if (c != current) label.setForeground(Theme.TEXT_DIM);
                row.repaint();
            }
        });
        return row;
    }

    // ------- right pane -------

    private JComponent buildRight() {
        rightPane = new JPanel(new BorderLayout());
        rightPane.setBackground(Theme.BG);
        for (Category c : Category.values()) pages.put(c, buildPage(c));
        swapPage(current);
        return rightPane;
    }

    private JPanel buildPage(Category c) {
        JPanel page = new JPanel();
        page.setLayout(new BoxLayout(page, BoxLayout.Y_AXIS));
        page.setBackground(Theme.BG);
        page.setBorder(new EmptyBorder(16, 20, 16, 20));

        JLabel h = new JLabel(c.display);
        h.setForeground(Theme.TEXT);
        h.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 18));
        h.setBorder(new EmptyBorder(0, 2, 12, 0));
        page.add(h);

        for (Module m : Vanilla.MODULES.byCategory(c)) {
            ModuleCard card = new ModuleCard(m);
            card.setAlignmentX(Component.LEFT_ALIGNMENT);
            card.setMaximumSize(new Dimension(Integer.MAX_VALUE, Integer.MAX_VALUE));
            page.add(card);
            page.add(Box.createVerticalStrut(8));
        }
        page.add(Box.createVerticalGlue());

        JScrollPane sc = new JScrollPane(page);
        sc.setBorder(null);
        sc.getViewport().setBackground(Theme.BG);
        sc.getVerticalScrollBar().setUnitIncrement(14);

        JPanel wrap = new JPanel(new BorderLayout());
        wrap.setBackground(Theme.BG);
        wrap.add(sc, BorderLayout.CENTER);
        return wrap;
    }

    private void select(Category c) {
        if (c == current) return;
        current = c;
        swapPage(c);
        if (frame != null) frame.repaint();
    }

    private void swapPage(Category c) {
        rightPane.removeAll();
        rightPane.add(pages.get(c), BorderLayout.CENTER);
        rightPane.revalidate();
        rightPane.repaint();
    }
}
