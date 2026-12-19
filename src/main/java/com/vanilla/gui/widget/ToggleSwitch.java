package com.vanilla.gui.widget;

import com.vanilla.gui.Theme;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/**
 * Pill-style sliding toggle, custom-painted. Smooth transition animation
 * driven by a short Timer — no deps, no LAF reliance.
 */
public final class ToggleSwitch extends JComponent {

    private final BooleanSupplier state;
    private final Consumer<Boolean> onToggle;
    private float anim;      // 0..1

    public ToggleSwitch(BooleanSupplier state, Consumer<Boolean> onToggle) {
        this.state = state;
        this.onToggle = onToggle;
        this.anim = state.getAsBoolean() ? 1f : 0f;
        setPreferredSize(new Dimension(40, 20));
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                boolean next = !state.getAsBoolean();
                onToggle.accept(next);
                animate();
            }
        });
    }

    public void animate() {
        Timer t = new Timer(16, null);
        float target = state.getAsBoolean() ? 1f : 0f;
        t.addActionListener(e -> {
            anim += (target - anim) * 0.3f;
            if (Math.abs(anim - target) < 0.02f) { anim = target; t.stop(); }
            repaint();
        });
        t.start();
    }

    @Override protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        int w = getWidth(), h = getHeight();
        Color track = lerp(new Color(60, 62, 70), Theme.ACCENT_DIM, anim);
        g.setColor(track);
        g.fillRoundRect(0, 0, w, h, h, h);

        int knob = h - 4;
        int x = 2 + (int) ((w - knob - 4) * anim);
        g.setColor(anim > 0.5f ? Theme.ACCENT : new Color(190, 190, 195));
        g.fillOval(x, 2, knob, knob);
        g.dispose();
    }

    private static Color lerp(Color a, Color b, float t) {
        return new Color(
                (int)(a.getRed()   + (b.getRed()   - a.getRed())   * t),
                (int)(a.getGreen() + (b.getGreen() - a.getGreen()) * t),
                (int)(a.getBlue()  + (b.getBlue()  - a.getBlue())  * t)
        );
    }
}
