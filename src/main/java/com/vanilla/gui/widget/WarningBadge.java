package com.vanilla.gui.widget;

import com.vanilla.gui.Theme;

import javax.swing.*;
import java.awt.*;
import java.util.function.Supplier;

/** Small ⚠ icon with a tooltip. Rendered in orange when supplier returns non-null. */
public final class WarningBadge extends JComponent {

    private final Supplier<String> textFn;

    public WarningBadge(Supplier<String> textFn) {
        this.textFn = textFn;
        setPreferredSize(new Dimension(18, 18));
        ToolTipManager.sharedInstance().registerComponent(this);
    }

    @Override public String getToolTipText(java.awt.event.MouseEvent e) {
        return textFn.get();
    }

    @Override protected void paintComponent(Graphics g0) {
        String t = textFn.get();
        if (t == null) return;
        Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(Theme.WARN);
        g.setFont(Theme.BODY_B);
        g.drawString("⚠", 2, 14);
        g.dispose();
    }

    public boolean isActive() { return textFn.get() != null; }
}
