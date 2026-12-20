package com.vanilla.loader;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

/** Window-drag behaviour for borderless Swing frames. Click-drag the given
 *  component to move the window. */
public final class DraggableSupport {

    private DraggableSupport() {}

    public static void enable(Window window, JComponent grabHandle) {
        final Point[] start = { null };
        grabHandle.addMouseListener(new MouseAdapter() {
            @Override public void mousePressed(MouseEvent e) {
                start[0] = e.getPoint();
            }
            @Override public void mouseReleased(MouseEvent e) {
                start[0] = null;
            }
        });
        grabHandle.addMouseMotionListener(new MouseAdapter() {
            @Override public void mouseDragged(MouseEvent e) {
                if (start[0] == null) return;
                Point p = e.getLocationOnScreen();
                window.setLocation(p.x - start[0].x, p.y - start[0].y);
            }
        });
    }
}
