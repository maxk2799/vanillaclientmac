package com.vanilla.fabric;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import com.vanilla.Vanilla;
import com.vanilla.loader.Log;
import net.minecraft.client.MinecraftClient;
import org.lwjgl.glfw.GLFW;

public class VanillaFabricClient implements ClientModInitializer {
    
    private static boolean lastRightShift = false;
    
    @Override
    public void onInitializeClient() {
        Log.info("Vanilla Client loading...");
        Vanilla.boot();
        
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.getWindow() != null) {
                int action = GLFW.glfwGetKey(client.getWindow().getHandle(), GLFW.GLFW_KEY_RIGHT_SHIFT);
                boolean isPressed = action == GLFW.GLFW_PRESS;
                
                // Detect key press (transition from not pressed to pressed)
                if (isPressed && !lastRightShift) {
                    Log.info("Right Shift pressed!");
                    Vanilla.GUI.toggle();
                }
                lastRightShift = isPressed;
            }
            
            Vanilla.onClientTick();
        });
        
        Log.info("Vanilla Client loaded!");
    }
}
