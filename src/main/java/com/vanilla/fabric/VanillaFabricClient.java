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
        
        // Tick event
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            // Check all shift keys using InputUtil
            boolean leftShift = InputUtil.isKeyPressed(client.getWindow().getHandle(), 42);
            boolean rightShift = InputUtil.isKeyPressed(client.getWindow().getHandle(), 344);
            
            Log.info("Left Shift (42): " + leftShift + ", Right Shift (344): " + rightShift);
            
            boolean anyShift = (leftShift || rightShift) && !lastRightShift;
            if (anyShift) {
                Log.info("SHIFT WAS PRESSED! Toggling GUI");
                Vanilla.GUI.toggle();
                Log.info("GUI toggled: " + (Vanilla.GUI.isOpen ? "OPEN" : "CLOSED"));
            }
            lastRightShift = (leftShift || rightShift);
            
            // Update modules
            Vanilla.onClientTick();
        });
        
        Log.info("Vanilla Client loaded successfully!");
        Log.info("Press any Shift to open GUI");
    }
}
