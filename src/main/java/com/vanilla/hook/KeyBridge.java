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

        // Either shift opens/closes the click GUI.
        // GLFW_KEY_LEFT_SHIFT = 340, GLFW_KEY_RIGHT_SHIFT = 344
        if (glfwKey == 340 || glfwKey == 344) {
            try { Vanilla.GUI.toggle(); } catch (Throwable ignored) {}
            return;
        }

        // Per-module binds. KeybindSetting stores a GLFW keycode.
        for (Module m : Vanilla.MODULES.all()) {
            int b = m.bind().key();
            if (b == 0) continue;
            if (b == glfwKey) {
                try { m.toggle(); } catch (Throwable ignored) {}
            }
        }
    }
}
