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
        
        // Register Right Shift keybinding - 4 param constructor (name, type, code, category)
        toggleGuiKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
            "key.vanilla.toggle_gui",
            InputUtil.Type.KEYSYM,
            GLFW.GLFW_KEY_RIGHT_SHIFT,
            "key.categories.vanilla"
        ));
        
        // Register End keybinding for kill
        killKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
            "key.vanilla.kill",
            InputUtil.Type.KEYSYM,
            GLFW.GLFW_KEY_END,
            "key.categories.vanilla"
        ));
        
        // Tick event - check for key presses
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (toggleGuiKey.wasPressed()) {
                Vanilla.GUI.toggle();
                Log.info("GUI toggled: " + (Vanilla.GUI.isOpen ? "OPEN" : "CLOSED"));
            }
            
            while (killKey.wasPressed()) {
                Vanilla.die();
                Log.info("Client killed");
            }
            
            // Update modules
            Vanilla.onClientTick();
        });
        
        Log.info("Vanilla Client loaded successfully!");
        Log.info("Press Right Shift to open GUI");
    }
}
