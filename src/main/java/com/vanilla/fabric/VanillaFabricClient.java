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
    private static int tickCount = 0;
    
    @Override
    public void onInitializeClient() {
        Log.info("Vanilla Client initializing client side...");
        
        // Initialize GUI
        Vanilla.GUI.initialise();
        
        // Tick event - check for key presses
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            tickCount++;
            
            // Log every 100 ticks to verify we're running
            if (tickCount % 100 == 0) {
                Log.info("Tick " + tickCount + " - GUI open: " + Vanilla.GUI.isOpen);
            }
            
            long window = client.getWindow().getHandle();
            Log.info("Window handle: " + window);
            
            // Check Right Shift (key code 344)
            int rightShiftState = GLFW.glfwGetKey(window, 344);
            Log.info("Right Shift state: " + rightShiftState + " (PRESS=" + GLFW.GLFW_PRESS + ")");
            
            boolean rightShift = rightShiftState == GLFW.GLFW_PRESS;
            if (rightShift && !lastRightShift) {
                Log.info("RIGHT SHIFT PRESSED! Toggling GUI");
                Vanilla.GUI.toggle();
                Log.info("GUI toggled: " + (Vanilla.GUI.isOpen ? "OPEN" : "CLOSED"));
            }
            lastRightShift = rightShift;
            
            // Check End key (key code 348)
            int endState = GLFW.glfwGetKey(window, 348);
            boolean end = endState == GLFW.GLFW_PRESS;
            if (end && !lastEnd) {
                Log.info("END KEY PRESSED! Killing client");
                Vanilla.die();
            }
            lastEnd = end;
            
            // Update modules
            Vanilla.onClientTick();
        });
        
        Log.info("Vanilla Client loaded successfully!");
        Log.info("Press Right Shift (code 344) to open GUI");
    }
}
