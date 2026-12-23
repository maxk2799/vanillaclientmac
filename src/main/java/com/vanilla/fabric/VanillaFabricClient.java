package com.vanilla.fabric;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import com.vanilla.Vanilla;
import com.vanilla.gui.ClickGUI;
import com.vanilla.loader.Log;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.GameOptions;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

public class VanillaFabricClient implements ClientModInitializer {
    
    private KeyBinding toggleGuiKey;
    
    @Override
    public void onInitializeClient() {
        Log.info("Vanilla Client initializing client side...");
        
        // Initialize GUI
        Vanilla.GUI.initialise();
        
        // Create key binding with 4 params: (translationKey, type, keyCode, category)
        toggleGuiKey = new KeyBinding(
            "key.vanilla.toggle_gui",
            InputUtil.Type.KEYSYM,
            GLFW.GLFW_KEY_RIGHT_SHIFT,
            "Vanilla Client"
        );
        
        // Register the key binding using reflection
        try {
            java.lang.reflect.Field allKeysField = GameOptions.class.getDeclaredField("allKeys");
            allKeysField.setAccessible(true);
            KeyBinding[] currentKeys = (KeyBinding[]) allKeysField.get(MinecraftClient.getInstance().options);
            
            KeyBinding[] newKeys = new KeyBinding[currentKeys.length + 1];
            System.arraycopy(currentKeys, 0, newKeys, 0, currentKeys.length);
            newKeys[currentKeys.length] = toggleGuiKey;
            
            allKeysField.set(MinecraftClient.getInstance().options, newKeys);
            
            Log.info("KeyBinding registered successfully!");
        } catch (Exception e) {
            Log.error("Failed to register keybinding", e);
            e.printStackTrace();
        }
        
        // Tick event
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            // Check if key was pressed
            if (toggleGuiKey.wasPressed()) {
                Log.info("RIGHT SHIFT WAS PRESSED! Toggling GUI");
                Vanilla.GUI.toggle();
                Log.info("GUI toggled: " + (Vanilla.GUI.isOpen ? "OPEN" : "CLOSED"));
            }
            
            // Update modules
            Vanilla.onClientTick();
        });
        
        Log.info("Vanilla Client loaded successfully!");
        Log.info("Press Right Shift to open GUI");
    }
}
