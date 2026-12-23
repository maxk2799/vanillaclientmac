package com.vanilla.fabric;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import com.vanilla.Vanilla;
import com.vanilla.gui.ClickGUI;
import com.vanilla.loader.Log;
import org.lwjgl.glfw.GLFW;

public class VanillaFabricClient implements ClientModInitializer {
    
    @Override
    public void onInitializeClient() {
        Log.info("Vanilla Client initializing client side...");
        
        // Register client started event to initialize after Minecraft is ready
        ClientLifecycleEvents.CLIENT_STARTED.register(client -> {
            try {
                Log.info("Client started, initializing Vanilla...");
                
                // Initialize GUI
                Vanilla.GUI.initialise();
                
                Log.info("Vanilla Client initialized!");
                Log.info("Press Right Shift to open GUI");
            } catch (Exception e) {
                Log.error("Failed to initialize Vanilla Client", e);
                e.printStackTrace();
            }
        });
        
        // Tick event - check key presses and update modules
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            // Check for Right Shift using GLFW directly
            if (client.getWindow() != null) {
                int keyCode = GLFW.GLFW_KEY_RIGHT_SHIFT;
                int action = GLFW.glfwGetKey(client.getWindow().getHandle(), keyCode);
                
                if (action == GLFW.GLFW_PRESS) {
                    Log.info("RIGHT SHIFT PRESSED! Toggling GUI");
                    Vanilla.GUI.toggle();
                    Log.info("GUI toggled: " + (Vanilla.GUI.isOpen ? "OPEN" : "CLOSED"));
                }
            }
            
            // Update modules
            Vanilla.onClientTick();
        });
        
        Log.info("Vanilla Client loaded successfully!");
    }
}
