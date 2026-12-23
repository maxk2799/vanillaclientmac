package com.vanilla.fabric;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import com.vanilla.Vanilla;
import com.vanilla.gui.ClickGUI;
import com.vanilla.loader.Log;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.InputUtil;

public class VanillaFabricClient implements ClientModInitializer {
    
    private static boolean lastRightShift = false;
    
    @Override
    public void onInitializeClient() {
        Log.info("Vanilla Client initializing client side...");
        
        // Initialize GUI
        Vanilla.GUI.initialise();
        
        // Create InputUtil.Key for Right Shift
        InputUtil.Key rightShiftKey = InputUtil.fromKeyCode(344, "SHIFT");
        
        // Tick event
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            // Use Minecraft's InputUtil to check key state
            boolean pressed = rightShiftKey.isPressed();
            
            Log.info("Right Shift pressed: " + pressed + ", last: " + lastRightShift);
            
            if (pressed && !lastRightShift) {
                Log.info("RIGHT SHIFT WAS PRESSED! Toggling GUI");
                Vanilla.GUI.toggle();
                Log.info("GUI toggled: " + (Vanilla.GUI.isOpen ? "OPEN" : "CLOSED"));
            }
            lastRightShift = pressed;
            
            // Update modules
            Vanilla.onClientTick();
        });
        
        Log.info("Vanilla Client loaded successfully!");
        Log.info("Press Right Shift to open GUI");
    }
}
