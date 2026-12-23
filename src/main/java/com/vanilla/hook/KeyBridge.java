package com.vanilla.hook;

import com.vanilla.Vanilla;
import com.vanilla.module.Module;

/**
 * Agent-side key dispatch. Our ASM transformer patches MC's Keyboard.onKey
 * (or equivalent) to call KeyBridge.onKey(glfwKeyCode, action) on every key
 * event the game receives — this is the ONLY path that works, because MC
 * uses LWJGL/GLFW for input rather than AWT. The AWT KeyEventDispatcher
 * never fires for key events MC consumes.
 *
 * action: 1 = GLFW_PRESS, 0 = GLFW_RELEASE, 2 = GLFW_REPEAT.
 * We only fire on PRESS to avoid double-triggering on key repeat.
 */
public final class KeyBridge {

    private KeyBridge() {}

    public static void onKey(int glfwKey, int action) {
        if (action != 1) return;

        // Right Shift only — left shift collides with sneak/chat binds.
        // GLFW_KEY_RIGHT_SHIFT = 344
        if (glfwKey == 344) {
            try {
                com.vanilla.loader.Log.info("Right Shift pressed - toggling GUI");
                Vanilla.GUI.toggle();
                com.vanilla.loader.Log.info("GUI toggle called, visible: " + Vanilla.GUI.isOpen());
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

        // Per-module binds. KeybindSetting stores a GLFW keycode.
        for (Module m : Vanilla.MODULES.all()) {
            int b = m.bind().key();
            if (b == 0) continue;
            if (b == glfwKey) {
                try {
                    m.toggle();
                    com.vanilla.loader.Log.info("Module toggled: " + m.name());
                } catch (Throwable t) {
                    com.vanilla.loader.Log.error("Failed to toggle module " + m.name(), t);
                }
            }
        }
    }
}
