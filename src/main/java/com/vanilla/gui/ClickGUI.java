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

public final class ClickGUI {

    private JFrame frame;
    private JPanel rightPane;
    private final Map<Category, JComponent> pages = new EnumMap<>(Category.class);
    private Category current = Category.COMBAT;
    public boolean isOpen = false;

    public void initialise() {
        // Initialize AWT on EDT
        SwingUtilities.invokeLater(() -> {
            try {
                // Force non-headless mode
                System.setProperty("java.awt.headless", "false");
                com.vanilla.loader.Log.info("ClickGUI AWT initialised");
            } catch (Exception e) {
                com.vanilla.loader.Log.error("AWT init error", e);
            }
        });
        com.vanilla.loader.Log.info("ClickGUI initialised - Right Shift to toggle");
    }
    
    public void render() { }
    public void dispose() { 
        if (frame != null) { 
            frame.dispose(); 
            frame = null; 
            isOpen = false; 
        }
    }
    
    public void toggle() {
        SwingUtilities.invokeLater(() -> {
            if (frame != null && frame.isVisible()) {
                frame.setVisible(false);
                isOpen = false;
                com.vanilla.loader.Log.info("ClickGUI closed");
            } else {
                open();
            }
        });
    }

    private void open() {
        if (frame != null) { 
            frame.setVisible(true);
            frame.toFront();
            frame.requestFocus();
            isOpen = true;
            com.vanilla.loader.Log.info("ClickGUI opened (already built)");
            return; 
        }
        buildFrame();
    }

    private void buildFrame() {
        try {
            frame = new JFrame("Vanilla " + Vanilla.VERSION);
            frame.setDefaultCloseOperation(JFrame.HIDE_ON_CLOSE);
            frame.setSize(480, 600);
            frame.setLocation(100, 100);
            frame.setAlwaysOnTop(true);
            frame.setUndecorated(true);
            
            JPanel root = new JPanel(new BorderLayout());
            root.setBackground(new Color(20, 20, 25));

            root.add(buildHeader(), BorderLayout.NORTH);
            root.add(buildSidebar(), BorderLayout.WEST);
            root.add(buildRight(),   BorderLayout.CENTER);

            frame.setContentPane(root);
            frame.setVisible(true);
            isOpen = true;
            com.vanilla.loader.Log.info("ClickGUI built and opened");
        } catch (HeadlessException e) {
            com.vanilla.loader.Log.error("Headless exception - GUI cannot open", e);
        } catch (Exception e) {
            com.vanilla.loader.Log.error("Failed to build GUI", e);
        }
    }
    
    private JPanel buildHeader() {
        JPanel header = new JPanel(new BorderLayout());
        header.setBackground(new Color(30, 30, 40));
        header.setPreferredSize(new Dimension(480, 50));
        
        JLabel title = new JLabel("VANILLA");
        title.setForeground(new Color(100, 200, 255));
        title.setFont(new Font("Segoe UI", Font.BOLD, 20));
        
        JButton closeBtn = new JButton("X");
        closeBtn.setSize(35, 35);
        closeBtn.setBackground(new Color(200, 50, 50));
        closeBtn.setForeground(Color.WHITE);
        closeBtn.setBorderPainted(false);
        closeBtn.setFocusPainted(false);
        closeBtn.setFont(new Font("Segoe UI", Font.BOLD, 14));
        closeBtn.setCursor(new Cursor(Cursor.HAND_CURSOR));
        closeBtn.addActionListener(e -> {
            frame.setVisible(false);
            isOpen = false;
        });
        closeBtn.addMouseListener(new MouseAdapter() {
            public void mouseEntered(MouseEvent e) { closeBtn.setBackground(new Color(255, 50, 50)); }
            public void mouseExited(MouseEvent e) { closeBtn.setBackground(new Color(200, 50, 50)); }
        });
        
        header.add(title, BorderLayout.WEST);
        header.add(closeBtn, BorderLayout.EAST);
        return header;
    }

    private JPanel buildSidebar() {
        JPanel bar = new JPanel();
        bar.setLayout(new BoxLayout(bar, BoxLayout.Y_AXIS));
        bar.setBackground(new Color(25, 25, 35));
        bar.setPreferredSize(new Dimension(140, 0));

        for (Category c : Category.values()) {
            bar.add(createCategoryButton(c));
        }
        return bar;
    }
    
    private JButton createCategoryButton(Category c) {
        JButton btn = new JButton(c.display);
        btn.setLayout(new BorderLayout());
        btn.setBackground(c == current ? new Color(40, 40, 55) : new Color(25, 25, 35));
        btn.setForeground(Color.WHITE);
        btn.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        btn.setBorderPainted(false);
        btn.setFocusPainted(false);
        btn.setCursor(new Cursor(Cursor.HAND_CURSOR));
        btn.setAlignmentX(Component.LEFT_ALIGNMENT);
        btn.setPreferredSize(new Dimension(140, 40));
        btn.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
        
        JPanel dot = new JPanel(new BorderLayout()) {
            @Override protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(getCategoryColor(c));
                g2.fillOval(5, 14, 12, 12);
                g2.dispose();
            }
        };
        dot.setOpaque(false);
        dot.setPreferredSize(new Dimension(30, 40));
        btn.add(dot, BorderLayout.WEST);
        
        btn.addActionListener(e -> {
            current = c;
            swapPage(c);
        });
        
        return btn;
    }
    
    private Color getCategoryColor(Category c) {
        return switch (c) {
            case COMBAT -> new Color(255, 100, 100);
            case MOVEMENT -> new Color(100, 200, 100);
            case VISUAL -> new Color(100, 150, 255);
            case CPVP -> new Color(255, 200, 100);
            case MACE -> new Color(200, 100, 200);
            case MISC -> new Color(150, 150, 200);
        };
    }

    private JComponent buildRight() {
        rightPane = new JPanel(new BorderLayout());
        rightPane.setBackground(new Color(20, 20, 25));
        for (Category c : Category.values()) pages.put(c, buildPage(c));
        swapPage(current);
        return rightPane;
    }

    private JComponent buildPage(Category c) {
        JPanel page = new JPanel();
        page.setLayout(new BoxLayout(page, BoxLayout.Y_AXIS));
        page.setBackground(new Color(20, 20, 25));
        page.setBorder(new EmptyBorder(10, 10, 10, 10));

        for (Module m : Vanilla.MODULES.byCategory(c)) {
            ModuleCard card = new ModuleCard(m);
            card.setAlignmentX(Component.LEFT_ALIGNMENT);
            card.setMaximumSize(new Dimension(Integer.MAX_VALUE, Integer.MAX_VALUE));
            page.add(card);
            page.add(Box.createVerticalStrut(6));
        }
        page.add(Box.createVerticalGlue());

        JScrollPane sc = new JScrollPane(page);
        sc.setBorder(null);
        sc.getViewport().setBackground(new Color(20, 20, 25));
        sc.getVerticalScrollBar().setUnitIncrement(14);

        return sc;
    }

    private void swapPage(Category c) {
        rightPane.removeAll();
        rightPane.add(pages.get(c), BorderLayout.CENTER);
        rightPane.revalidate();
        rightPane.repaint();
        com.vanilla.loader.Log.info("Swapped to page: " + c.display);
    }
}
