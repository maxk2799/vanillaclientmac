package com.vanilla.gui;

import com.vanilla.Vanilla;
import com.vanilla.agent.Transformer;

import javax.swing.*;
import java.awt.*;

/**
 * Always-on-top HUD window that proves the agent is alive inside Minecraft.
 * Positioned top-left of the primary screen. Updates ~2× per second. If you
 * see it, the render hook fired. If you don't, the agent is attached but
 * render didn't get patched.
 */
public final class Hud {

    private static JWindow window;
    private static JLabel  label;

    public static void start() {
        if (window != null) return;
        SwingUtilities.invokeLater(() -> {
            window = new JWindow();
            window.setAlwaysOnTop(true);
            window.setFocusableWindowState(false);
            window.setBackground(new Color(0, 0, 0, 0));

            JPanel p = new JPanel() {
                @Override protected void paintComponent(Graphics g0) {
                    Graphics2D g = (Graphics2D) g0.create();
                    g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                    g.setColor(new Color(16, 16, 20, 190));
                    g.fillRoundRect(0, 0, getWidth(), getHeight(), 8, 8);
                    g.setColor(Theme.ACCENT);
                    g.fillRect(0, 0, 3, getHeight());
                    g.setColor(Theme.TEXT);
                    g.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 11));
                    FontMetrics fm = g.getFontMetrics();
                    g.drawString(label.getText(), 10, 4 + fm.getAscent());
                    g.dispose();
                }
            };
            p.setPreferredSize(new Dimension(320, 22));
            p.setOpaque(false);
            label = new JLabel("vanilla boot");
            p.add(label);
            window.setContentPane(p);
            window.pack();
            window.setLocation(10, 10);
            window.setVisible(true);

            Timer t = new Timer(500, e -> {
                int enabled = 0;
                for (var m : Vanilla.MODULES.all()) if (m.isEnabled()) enabled++;
                label.setText(String.format(
                        " VANILLA %s | t:%d r:%d | hooks t%d/r%d/n%d/k%d | %d/%d on",
                        Vanilla.VERSION,
                        Vanilla.tickCount, Vanilla.renderCount,
                        Transformer.TICK_HITS, Transformer.RENDER_HITS,
                        Transformer.NETTY_READ_HITS + Transformer.NETTY_SEND_HITS,
                        Transformer.KEY_HITS,
                        enabled, Vanilla.MODULES.all().size()));
                window.repaint();
            });
            t.start();
        });
    }

    public static void stop() {
        if (window != null) { window.dispose(); window = null; }
    }
}
