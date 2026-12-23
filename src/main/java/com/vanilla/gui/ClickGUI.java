package com.vanilla.gui;

import com.vanilla.Vanilla;
import com.vanilla.loader.Log;
import javax.swing.*;
import java.awt.*;

public final class ClickGUI {
    private JFrame frame;
    public boolean isOpen = false;
    
    public void initialise() {
        Log.info("ClickGUI ready");
    }
    
    public void toggle() {
        SwingUtilities.invokeLater(() -> {
            if (frame != null && frame.isVisible()) {
                frame.setVisible(false);
                isOpen = false;
                Log.info("GUI closed");
            } else {
                open();
            }
        });
    }
    
    private void open() {
        if (frame != null) {
            frame.setVisible(true);
            frame.toFront();
            isOpen = true;
            Log.info("GUI opened");
            return;
        }
        
        try {
            frame = new JFrame("Vanilla");
            frame.setDefaultCloseOperation(JFrame.HIDE_ON_CLOSE);
            frame.setSize(300, 100);
            frame.setLocationRelativeTo(null);
            frame.setAlwaysOnTop(true);
            
            JLabel label = new JLabel("VANILLA CLIENT\nLoaded!", SwingConstants.CENTER);
            label.setFont(new Font("Arial", Font.BOLD, 16));
            label.setForeground(Color.WHITE);
            
            JPanel panel = new JPanel();
            panel.setBackground(new Color(50, 50, 50));
            panel.add(label);
            
            frame.setContentPane(panel);
            frame.setVisible(true);
            isOpen = true;
            Log.info("GUI opened successfully");
        } catch (Exception e) {
            Log.error("Failed to open GUI", e);
        }
    }
    
    public void dispose() {
        if (frame != null) {
            frame.dispose();
            frame = null;
            isOpen = false;
        }
    }
    
    public void render() {}
}
