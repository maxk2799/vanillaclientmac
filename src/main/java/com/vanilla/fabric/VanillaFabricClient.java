package com.vanilla.fabric;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import com.vanilla.Vanilla;
import com.vanilla.loader.Log;
import net.minecraft.client.MinecraftClient;
import org.lwjgl.glfw.GLFW;

public class VanillaFabricClient implements ClientModInitializer {
    
    private static boolean lastRightShift = false;
    private static int checkCount = 0;
    
    @Override
    public void onInitializeClient() {
        Log.info("Vanilla Client loading...");
        Vanilla.boot();
        
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            checkCount++;
            
            if (checkCount == 1) {
                Log.info("Tick handler started");
            }
            
            if (client.getWindow() != null) {
                long handle = client.getWindow().getHandle();
                if (handle != 0) {
                    int rightShift = GLFW.glfwGetKey(handle, GLFW.GLFW_KEY_RIGHT_SHIFT);
                    int leftShift = GLFW.glfwGetKey(handle, GLFW.GLFW_KEY_LEFT_SHIFT);
                    
                    boolean isPressed = rightShift == GLFW.GLFW_PRESS;
                    
                    if (checkCount <= 5) {
                        Log.info("Window handle: " + handle + ", RightShift: " + rightShift + ", LeftShift: " + leftShift);
                    }
                    
                    if (isPressed && !lastRightShift) {
                        Log.info(">>> RIGHT SHIFT PRESSED! <<<");
                        Vanilla.GUI.toggle();
                        Log.info("GUI state: " + Vanilla.GUI.isOpen);
                    }
                    lastRightShift = isPressed;
                }
            }
            
            Vanilla.onClientTick();
        });
        
        Log.info("Vanilla Client loaded!");
    }
}
