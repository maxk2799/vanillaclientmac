package com.vanilla.fabric;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import com.vanilla.Vanilla;
import com.vanilla.gui.ClickGUI;
import com.vanilla.loader.Log;
import org.lwjgl.glfw.GLFW;

public class VanillaFabricClient implements ClientModInitializer {
    
    private static boolean lastRightShift = false;
    
    @Override
    public void onInitializeClient() {
        Log.info("Vanilla Client initializing client side...");
        
        // Initialize GUI
        Vanilla.GUI.initialise();
        
        // Tick event
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            long window = client.getWindow().getHandle();
            
            // Try different key codes for Right Shift
            int rightShift1 = GLFW.glfwGetKey(window, 344); // GLFW_KEY_RIGHT_SHIFT
            int rightShift2 = GLFW.glfwGetKey(window, 42);  // Alternative code
            
            Log.info("Right Shift (344): " + rightShift1 + ", Alt (42): " + rightShift2);
            
            boolean pressed = (rightShift1 == GLFW.GLFW_PRESS || rightShift2 == GLFW.GLFW_PRESS) && !lastRightShift;
            if (pressed) {
                Log.info("RIGHT SHIFT DETECTED! Toggling GUI");
                Vanilla.GUI.toggle();
                Log.info("GUI toggled: " + (Vanilla.GUI.isOpen ? "OPEN" : "CLOSED"));
            }
            lastRightShift = (rightShift1 == GLFW.GLFW_PRESS || rightShift2 == GLFW.GLFW_PRESS);
            
            // Update modules
            Vanilla.onClientTick();
        });
        
        Log.info("Vanilla Client loaded successfully!");
        Log.info("Press Right Shift to open GUI");
    }
}
