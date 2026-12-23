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
        if (frame != null && frame.isVisible()) {
            frame.setVisible(false);
            isOpen = false;
            Log.info("GUI closed");
        } else {
            open();
        }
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
            frame = new JFrame("Vanilla " + Vanilla.VERSION);
            frame.setDefaultCloseOperation(JFrame.HIDE_ON_CLOSE);
            frame.setSize(400, 500);
            frame.setLocationRelativeTo(null);
            frame.setAlwaysOnTop(true);
            
            JPanel panel = new JPanel(new GridLayout(0, 1, 5, 5));
            panel.setBackground(new Color(30, 30, 30));
            panel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
            
            JLabel title = new JLabel("VANILLA CLIENT", SwingConstants.CENTER);
            title.setForeground(Color.WHITE);
            title.setFont(new Font("Arial", Font.BOLD, 24));
            panel.add(title);
            
            JLabel status = new JLabel("Modules: " + Vanilla.MODULES.all().size(), SwingConstants.CENTER);
            status.setForeground(new Color(200, 200, 200));
            panel.add(status);
            
            JButton closeBtn = new JButton("Close");
            closeBtn.addActionListener(e -> {
                frame.setVisible(false);
                isOpen = false;
            });
            panel.add(closeBtn);
            
            frame.setContentPane(panel);
            frame.setVisible(true);
            isOpen = true;
            Log.info("GUI built and opened");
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
