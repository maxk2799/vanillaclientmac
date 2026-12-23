package com.vanilla.fabric;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import com.vanilla.Vanilla;
import com.vanilla.loader.Log;
import net.minecraft.client.MinecraftClient;
import org.lwjgl.glfw.GLFW;

import java.lang.reflect.Field;

public class VanillaFabricClient implements ClientModInitializer {
    
    private static boolean lastRightShift = false;
    private static boolean lastMouseClick = false;
    
    @Override
    public void onInitializeClient() {
        Log.info("Vanilla Client loading...");
        Vanilla.boot();
        
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            // Check right shift
            if (client.getWindow() != null) {
                int action = GLFW.glfwGetKey(client.getWindow().getHandle(), GLFW.GLFW_KEY_RIGHT_SHIFT);
                boolean isPressed = action == GLFW.GLFW_PRESS;
                
                if (isPressed && !lastRightShift) {
                    Log.info("Right Shift pressed!");
                    Vanilla.GUI.toggle();
                }
                lastRightShift = isPressed;
            }
            
            // Check mouse click on GUI
            if (Vanilla.GUI.isOpen()) {
                MinecraftClient mc = MinecraftClient.getInstance();
                try {
                    Field pressedField = mc.mouse.getClass().getDeclaredField("button");
                    pressedField.setAccessible(true);
                    boolean isClicking = pressedField.getInt(mc.mouse) == 0;
                    
                    if (isClicking && !lastMouseClick) {
                        Field xField = mc.mouse.getClass().getDeclaredField("x");
                        Field yField = mc.mouse.getClass().getDeclaredField("y");
                        xField.setAccessible(true);
                        yField.setAccessible(true);
                        Vanilla.GUI.onMouseClick((int)xField.getDouble(mc.mouse), (int)yField.getDouble(mc.mouse));
                    }
                    lastMouseClick = isClicking;
                } catch (Exception e) {
                    Log.error("Mouse click error", e);
                }
            }
            
            Vanilla.onClientTick();
        });
        
        Log.info("Vanilla Client loaded!");
    }
}
