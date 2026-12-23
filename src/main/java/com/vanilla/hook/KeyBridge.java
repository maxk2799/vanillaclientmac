package com.vanilla.hook;

import com.vanilla.Vanilla;
import com.vanilla.module.Module;

/**
 * Agent-side key dispatch. ASM transformer patches MC's Keyboard.onKey
 * to call KeyBridge.onKey(glfwKeyCode, action) on every key event.
 */
public final class KeyBridge {

    private KeyBridge() {}

    public static void onKey(int glfwKey, int action) {
        // Only fire on PRESS (action = 1)
        if (action != 1) return;

        // Right Shift - GLFW_KEY_RIGHT_SHIFT = 344
        if (glfwKey == 344) {
            try {
                com.vanilla.loader.Log.info("Right Shift pressed - toggling GUI");
                Vanilla.GUI.toggle();
                com.vanilla.loader.Log.info("GUI state: " + (Vanilla.GUI.isOpen ? "OPEN" : "CLOSED"));
            } catch (Throwable t) {
                com.vanilla.loader.Log.error("Failed to toggle GUI", t);
            }
            return;
        }

        // End key to kill - GLFW_KEY_END = 348
        if (glfwKey == 348) {
            try {
                com.vanilla.loader.Log.info("End key pressed - killing client");
                Vanilla.die();
            } catch (Throwable t) {
                com.vanilla.loader.Log.error("Failed to kill client", t);
            }
            return;
        }

        // Per-module binds
        for (Module m : Vanilla.MODULES.all()) {
            int b = m.bind().key();
            if (b == 0) continue;
            if (b == glfwKey) {
                try {
                    m.toggle();
                    com.vanilla.loader.Log.info("Module toggled: " + m.name);
                } catch (Throwable t) {
                    com.vanilla.loader.Log.error("Failed to toggle module " + m.name, t);
                }
            }
        }
    }
}
