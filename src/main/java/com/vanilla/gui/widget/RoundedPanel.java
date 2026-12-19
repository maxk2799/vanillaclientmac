package com.vanilla.gui.widget;

import com.vanilla.gui.Theme;

import javax.swing.*;
import java.awt.*;

public class RoundedPanel extends JPanel {
    private final int radius;
    private Color accent;

    public RoundedPanel(int radius, LayoutManager layout) {
        super(layout);
        this.radius = radius;
        setOpaque(false);
        setBackground(Theme.BG_CARD);
    }

    public void setAccent(Color a) { this.accent = a; repaint(); }

    @Override protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(getBackground());
        g.fillRoundRect(0, 0, getWidth(), getHeight(), radius, radius);
        if (accent != null) {
            g.setColor(accent);
            g.fillRect(0, 0, 3, getHeight());
        }
        g.dispose();
    }
}
