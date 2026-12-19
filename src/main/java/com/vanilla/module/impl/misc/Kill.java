package com.vanilla.module.impl.misc;

import com.vanilla.Vanilla;
import com.vanilla.module.Category;
import com.vanilla.module.Module;
import com.vanilla.setting.KeybindSetting;

/**
 * Panic / kill switch. Flipping this on tears the whole client back out of
 * the JVM — reverts ASM-patched bytecode via Instrumentation.redefineClasses,
 * drops the Netty handler, unregisters every module, and burns references so
 * the agent is effectively invisible on the next tick.
 *
 * Bound to End (GLFW 269) by default. Fires once then disables itself.
 */
public final class Kill extends Module {

    public Kill() {
        super("Kill", Category.MISC, "Panic: tear the client out of the running JVM");
        bind().set(269); // GLFW_KEY_END
    }

    @Override
    protected void onEnable() {
        System.out.println("[vanilla] kill triggered.");
        Vanilla.die();
    }
}
