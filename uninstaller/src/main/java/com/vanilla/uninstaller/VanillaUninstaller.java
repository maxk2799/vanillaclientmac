package com.vanilla.uninstaller;

import javax.swing.*;
import java.awt.*;
import java.io.File;

public class VanillaUninstaller {
    
    public static void main(String[] args) {
        SwingUtilities.invokeLater(VanillaUninstaller::createAndShowGUI);
    }
    
    private static void createAndShowGUI() {
        JFrame frame = new JFrame("Vanilla Client Uninstaller");
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setSize(450, 350);
        frame.setLocationRelativeTo(null);
        frame.setResizable(false);
        
        JPanel panel = new JPanel(new BorderLayout(10, 10));
        panel.setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));
        panel.setBackground(new Color(20, 20, 25));
        
        // Header
        JPanel header = new JPanel(new BorderLayout());
        header.setBackground(new Color(30, 30, 40));
        header.setPreferredSize(new Dimension(450, 60));
        
        JLabel title = new JLabel("VANILLA UNINSTALLER", SwingConstants.CENTER);
        title.setForeground(new Color(100, 200, 255));
        title.setFont(new Font("Segoe UI", Font.BOLD, 22));
        header.add(title, BorderLayout.CENTER);
        
        // Content
        JPanel content = new JPanel();
        content.setLayout(new BoxLayout(content, BoxLayout.Y_AXIS));
        content.setBackground(new Color(20, 20, 25));
        
        JLabel info = new JLabel("This will remove all Vanilla Client files from your Mac.", SwingConstants.CENTER);
        info.setForeground(new Color(200, 200, 200));
        info.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        info.setAlignmentX(Component.CENTER_ALIGNMENT);
        content.add(info);
        content.add(Box.createVerticalStrut(20));
        
        JTextArea logArea = new JTextArea();
        logArea.setBackground(new Color(25, 25, 35));
        logArea.setForeground(new Color(180, 180, 180));
        logArea.setFont(new Font("Monaco", Font.PLAIN, 12));
        logArea.setLineWrap(true);
        logArea.setWrapStyleWord(true);
        logArea.setEditable(false);
        logArea.setBorder(BorderFactory.createLineBorder(new Color(40, 40, 50)));
        
        JScrollPane scrollPane = new JScrollPane(logArea);
        scrollPane.setPreferredSize(new Dimension(400, 150));
        scrollPane.setBorder(null);
        content.add(scrollPane);
        content.add(Box.createVerticalStrut(15));
        
        // Buttons
        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 0));
        buttonPanel.setBackground(new Color(20, 20, 25));
        
        JButton uninstallBtn = new JButton("Uninstall");
        uninstallBtn.setPreferredSize(new Dimension(120, 35));
        uninstallBtn.setBackground(new Color(200, 50, 50));
        uninstallBtn.setForeground(Color.WHITE);
        uninstallBtn.setFont(new Font("Segoe UI", Font.BOLD, 14));
        uninstallBtn.setBorderPainted(false);
        uninstallBtn.setCursor(new Cursor(Cursor.HAND_CURSOR));
        
        JButton cancelBtn = new JButton("Cancel");
        cancelBtn.setPreferredSize(new Dimension(120, 35));
        cancelBtn.setBackground(new Color(60, 60, 70));
        cancelBtn.setForeground(Color.WHITE);
        cancelBtn.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        cancelBtn.setBorderPainted(false);
        cancelBtn.setCursor(new Cursor(Cursor.HAND_CURSOR));
        
        uninstallBtn.addActionListener(e -> {
            logArea.append("Starting uninstall...\n\n");
            uninstall(logArea);
            uninstallBtn.setEnabled(false);
        });
        
        cancelBtn.addActionListener(e -> frame.dispose());
        
        buttonPanel.add(uninstallBtn);
        buttonPanel.add(cancelBtn);
        content.add(buttonPanel);
        
        panel.add(header, BorderLayout.NORTH);
        panel.add(content, BorderLayout.CENTER);
        
        frame.setContentPane(panel);
        frame.setVisible(true);
    }
    
    private static void uninstall(JTextArea log) {
        new Thread(() -> {
            try {
                // Remove from Applications
                File appDir = new File("/Applications/Vanilla.app");
                if (appDir.exists()) {
                    log.append("Removing /Applications/Vanilla.app... ");
                    deleteRecursively(appDir);
                    log.append("✓\n");
                } else {
                    log.append("○ Application not found\n");
                }
                
                // Remove support files
                File supportDir = new File(System.getProperty("user.home") + "/Library/Application Support/Vanilla");
                if (supportDir.exists()) {
                    log.append("Removing Application Support... ");
                    deleteRecursively(supportDir);
                    log.append("✓\n");
                } else {
                    log.append("○ Support files not found\n");
                }
                
                // Remove cache
                File cacheDir = new File(System.getProperty("user.home") + "/Library/Caches/Vanilla");
                if (cacheDir.exists()) {
                    log.append("Removing Cache... ");
                    deleteRecursively(cacheDir);
                    log.append("✓\n");
                } else {
                    log.append("○ Cache not found\n");
                }
                
                // Remove logs
                File logDir = new File(System.getProperty("user.home") + "/Library/Logs/Vanilla");
                if (logDir.exists()) {
                    log.append("Removing Logs... ");
                    deleteRecursively(logDir);
                    log.append("✓\n");
                } else {
                    log.append("○ Logs not found\n");
                }
                
                // Remove preferences
                File prefFile = new File(System.getProperty("user.home") + "/Library/Preferences/com.vanilla.client.plist");
                if (prefFile.exists()) {
                    log.append("Removing Preferences... ");
                    prefFile.delete();
                    log.append("✓\n");
                } else {
                    log.append("○ Preferences not found\n");
                }
                
                log.append("\n✓ Uninstall complete!\n");
                log.append("All Vanilla Client files have been removed.\n");
                
            } catch (Exception e) {
                log.append("\n✗ Error: " + e.getMessage() + "\n");
            }
        }).start();
    }
    
    private static void deleteRecursively(File file) {
        if (file.isDirectory()) {
            File[] children = file.listFiles();
            if (children != null) {
                for (File child : children) {
                    deleteRecursively(child);
                }
            }
        }
        file.delete();
    }
}
