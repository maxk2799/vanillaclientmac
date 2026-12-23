package com.vanilla.fabric;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import com.vanilla.Vanilla;
import com.vanilla.gui.ClickGUI;
import com.vanilla.loader.Log;
import org.lwjgl.glfw.GLFW;

public class VanillaFabricClient implements ClientModInitializer {
    
    private static boolean lastShift = false;
    
    @Override
    public void onInitializeClient() {
        Log.info("Vanilla Client initializing client side...");
        
        // Initialize GUI
        Vanilla.GUI.initialise();
        
        // Tick event
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            // Poll GLFW events
            GLFW.glfwPollEvents();
            
            long window = client.getWindow().getHandle();
            
            // Check both shift keys
            int leftShift = GLFW.glfwGetKey(window, GLFW.GLFW_KEY_LEFT_SHIFT);
            int rightShift = GLFW.glfwGetKey(window, GLFW.GLFW_KEY_RIGHT_SHIFT);
            
            Log.info("Left: " + leftShift + ", Right: " + rightShift + " (PRESS=" + GLFW.GLFW_PRESS + ")");
            
            boolean shiftPressed = (leftShift == GLFW.GLFW_PRESS || rightShift == GLFW.GLFW_PRESS) && !lastShift;
            if (shiftPressed) {
                Log.info("SHIFT PRESSED! Toggling GUI");
                Vanilla.GUI.toggle();
                Log.info("GUI: " + (Vanilla.GUI.isOpen ? "OPEN" : "CLOSED"));
            }
            lastShift = (leftShift == GLFW.GLFW_PRESS || rightShift == GLFW.GLFW_PRESS);
            
            // Update modules
            Vanilla.onClientTick();
        });
        
        Log.info("Vanilla Client loaded!");
        Log.info("Press Shift to open GUI");
    }
}
