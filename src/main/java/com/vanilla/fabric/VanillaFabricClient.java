package com.vanilla.fabric;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import com.vanilla.Vanilla;
import com.vanilla.gui.ClickGUI;
import com.vanilla.loader.Log;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.GameOptions;
import net.minecraft.client.option.KeyBinding;
import org.lwjgl.glfw.GLFW;

public class VanillaFabricClient implements ClientModInitializer {
    
    private static KeyBinding toggleGuiKey;
    
    @Override
    public void onInitializeClient() {
        Log.info("Vanilla Client initializing client side...");
        
        // Register client started event to initialize after Minecraft is ready
        ClientLifecycleEvents.CLIENT_STARTED.register(client -> {
            try {
                Log.info("Client started, initializing Vanilla...");
                
                // Initialize GUI
                Vanilla.GUI.initialise();
                
                // Create key binding
                toggleGuiKey = new KeyBinding(
                    "key.vanilla.toggle_gui",
                    GLFW.GLFW_KEY_RIGHT_SHIFT,
                    "Vanilla Client"
                );
                
                // Register the key binding using reflection
                java.lang.reflect.Field allKeysField = GameOptions.class.getDeclaredField("allKeys");
                allKeysField.setAccessible(true);
                KeyBinding[] currentKeys = (KeyBinding[]) allKeysField.get(client.options);
                
                KeyBinding[] newKeys = new KeyBinding[currentKeys.length + 1];
                System.arraycopy(currentKeys, 0, newKeys, 0, currentKeys.length);
                newKeys[currentKeys.length] = toggleGuiKey;
                
                allKeysField.set(client.options, newKeys);
                
                Log.info("KeyBinding registered successfully!");
                Log.info("Press Right Shift to open GUI");
            } catch (Exception e) {
                Log.error("Failed to initialize Vanilla Client", e);
                e.printStackTrace();
            }
        });
        
        // Tick event - check key presses and update modules
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (toggleGuiKey != null && toggleGuiKey.wasPressed()) {
                Log.info("RIGHT SHIFT WAS PRESSED! Toggling GUI");
                Vanilla.GUI.toggle();
                Log.info("GUI toggled: " + (Vanilla.GUI.isOpen ? "OPEN" : "CLOSED"));
            }
            
            // Update modules
            Vanilla.onClientTick();
        });
        
        Log.info("Vanilla Client loaded successfully!");
    }
}
