package com.vanilla;

import javax.swing.*;
import java.awt.*;

/**
 * Simple launcher - just shows the ClickGUI without injection.
 * Use this to test if the cheats work.
 */
public class SimpleLauncher {
    
    public static void main(String[] args) {
        System.out.println("Vanilla Client - Simple Launcher");
        System.out.println("Version: " + Vanilla.VERSION);
        System.out.println("Target: " + Vanilla.TARGET_MC);
        System.out.println();
        
        // Initialize modules
        Vanilla.MODULES.initialise();
        
        // Show info
        System.out.println("Modules loaded: " + Vanilla.MODULES.all().size());
        System.out.println();
        System.out.println("Press Right Shift to open ClickGUI");
        System.out.println("Press End to exit");
        System.out.println();
        
        // Start GUI
        SwingUtilities.invokeLater(() -> {
            Vanilla.GUI.initialise();
            Vanilla.GUI.toggle();
        });
    }
}
