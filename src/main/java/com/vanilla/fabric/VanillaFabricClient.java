package com.vanilla.fabric;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import com.vanilla.Vanilla;
import com.vanilla.gui.ClickGUI;
import com.vanilla.loader.Log;
import org.lwjgl.glfw.GLFW;

public class VanillaFabricClient implements ClientModInitializer {
    
    private static boolean lastRightShift = false;
    private static boolean lastEnd = false;
    
    @Override
    public void onInitializeClient() {
        Log.info("Vanilla Client initializing client side...");
        
        // Initialize GUI
        Vanilla.GUI.initialise();
        
        // Tick event - check for key presses
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            long window = client.getWindow().getHandle();
            
            // Check Right Shift - detect when pressed (not held)
            boolean rightShift = GLFW.glfwGetKey(window, GLFW.GLFW_KEY_RIGHT_SHIFT) == GLFW.GLFW_PRESS;
            if (rightShift && !lastRightShift) {
                Vanilla.GUI.toggle();
                Log.info("GUI toggled: " + (Vanilla.GUI.isOpen ? "OPEN" : "CLOSED"));
            }
            lastRightShift = rightShift;
            
            // Check End key - detect when pressed (not held)
            boolean end = GLFW.glfwGetKey(window, GLFW.GLFW_KEY_END) == GLFW.GLFW_PRESS;
            if (end && !lastEnd) {
                Vanilla.die();
                Log.info("Client killed");
            }
            lastEnd = end;
            
            // Update modules
            Vanilla.onClientTick();
        });
        
        Log.info("Vanilla Client loaded successfully!");
        Log.info("Press Right Shift to open GUI");
    }
}
