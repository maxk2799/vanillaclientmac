package com.vanilla.gui;

import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;

/**
 * Transient borderless always-on-top window that floats over Minecraft.
 * Used for one-line notifications ("Vanilla Hooked", "Boot Error"). Shows
 * regardless of focus or fullscreen mode (works in windowed + borderless;
 * on exclusive fullscreen the user has to alt-tab once).
 *
 * Auto-dismisses after `millis`. Multiple flash() calls queue — newest on
 * top.
 */
public final class Overlay {

    public static void flash(String title, String body, int millis) {
        SwingUtilities.invokeLater(() -> show(title, body, millis));
    }

    private static void show(String title, String body, int millis) {
        try {
            JWindow w = new JWindow();
            w.setAlwaysOnTop(true);
            w.setFocusableWindowState(false);
            w.setBackground(new Color(0, 0, 0, 0));

            JPanel panel = new JPanel() {
                @Override protected void paintComponent(Graphics g0) {
                    Graphics2D g = (Graphics2D) g0.create();
                    g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                    g.setColor(new Color(16, 16, 20, 230));
                    g.fillRoundRect(0, 0, getWidth(), getHeight(), 14, 14);
                    g.setColor(new Color(90, 220, 140));
                    g.fillRect(0, 0, 4, getHeight());
                    g.setColor(new Color(240, 240, 240));
                    g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 14));
                    g.drawString(title, 16, 24);
                    g.setColor(new Color(190, 190, 200));
                    g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
                    g.drawString(body,  16, 44);
                    g.dispose();
                }
            };
            panel.setPreferredSize(new Dimension(360, 60));
            panel.setOpaque(false);
            w.setContentPane(panel);
            w.pack();

            Rectangle r = GraphicsEnvironment.getLocalGraphicsEnvironment()
                    .getMaximumWindowBounds();
            // bottom-right — matches vape's injected-toast position
            w.setLocation(r.x + r.width - w.getWidth() - 20,
                          r.y + r.height - w.getHeight() - 20);
            w.setVisible(true);

            Timer t = new Timer(millis, e -> w.dispose());
            t.setRepeats(false);
            t.start();
        } catch (Throwable ignored) {}
    }
}
