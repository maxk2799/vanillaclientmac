package com.vanilla.fabric;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import com.vanilla.Vanilla;
import com.vanilla.gui.ClickGUI;
import com.vanilla.loader.Log;
import net.minecraft.client.option.KeyBinding;
import org.lwjgl.glfw.GLFW;

public class VanillaFabricClient implements ClientModInitializer {
    
    private KeyBinding toggleGuiKey;
    private KeyBinding killKey;
    
    @Override
    public void onInitializeClient() {
        Log.info("Vanilla Client initializing client side...");
        
        // Initialize GUI
        Vanilla.GUI.initialise();
        
        // Create KeyBinding with 2 params: (translationKey, keyCode)
        KeyBinding toggleBinding = new KeyBinding("key.vanilla.toggle_gui", GLFW.GLFW_KEY_RIGHT_SHIFT);
        KeyBinding killBinding = new KeyBinding("key.vanilla.kill", GLFW.GLFW_KEY_END);
        
        // Register with category
        toggleGuiKey = KeyBindingHelper.registerKeyBinding(toggleBinding, "Vanilla");
        killKey = KeyBindingHelper.registerKeyBinding(killBinding, "Vanilla");
        
        Log.info("Keybindings registered!");
        
        // Tick event
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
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
