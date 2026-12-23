package com.vanilla.fabric;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import com.vanilla.Vanilla;
import com.vanilla.gui.ClickGUI;
import com.vanilla.loader.Log;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

public class VanillaFabricClient implements ClientModInitializer {
    
    private KeyBinding toggleGuiKey;
    private KeyBinding killKey;
    
    @Override
    public void onInitializeClient() {
        Log.info("Vanilla Client initializing client side...");
        
        // Initialize GUI
        Vanilla.GUI.initialise();
        
        // Create InputUtil.Key objects
        InputUtil.Key rightShiftKey = InputUtil.fromKeyCode(GLFW.GLFW_KEY_RIGHT_SHIFT, "");
        InputUtil.Key endKey = InputUtil.fromKeyCode(GLFW.GLFW_KEY_END, "");
        
        // Register keybindings with 2 parameters
        toggleGuiKey = KeyBindingHelper.registerKeyBinding(
            new KeyBinding("key.vanilla.toggle_gui", rightShiftKey),
            "Vanilla"
        );
        
        killKey = KeyBindingHelper.registerKeyBinding(
            new KeyBinding("key.vanilla.kill", endKey),
            "Vanilla"
        );
        
        Log.info("Keybindings registered!");
        Log.info("Toggle GUI key: " + toggleGuiKey.getBoundKey());
        Log.info("Kill key: " + killKey.getBoundKey());
        
        // Tick event
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            // Update keybindings
            KeyBinding.updateKeyBindings();
            
            // Check if keys were pressed
            if (toggleGuiKey.wasPressed()) {
                Log.info("RIGHT SHIFT WAS PRESSED! Toggling GUI");
                Vanilla.GUI.toggle();
                Log.info("GUI toggled: " + (Vanilla.GUI.isOpen ? "OPEN" : "CLOSED"));
            }
            
            if (killKey.wasPressed()) {
                Log.info("END KEY WAS PRESSED! Killing client");
                Vanilla.die();
            }
            
            // Update modules
            Vanilla.onClientTick();
        });
        
        Log.info("Vanilla Client loaded successfully!");
        Log.info("Press Right Shift to open GUI");
    }
}
