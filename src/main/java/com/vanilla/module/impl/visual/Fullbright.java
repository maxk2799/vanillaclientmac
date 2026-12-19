package com.vanilla.module.impl.visual;

import com.vanilla.hook.MinecraftAccess;
import com.vanilla.module.Category;
import com.vanilla.module.Module;
import com.vanilla.module.ModuleManager;
import com.vanilla.util.Reflect;

/**
 * Pins the game's gamma value at 100 so caves and night render as if lit
 * everywhere. Rewrites the GameOptions.gamma field each tick so the Options
 * menu can't drag it back down.
 */
public final class Fullbright extends Module implements ModuleManager.Tickable {

    public Fullbright() { super("Fullbright", Category.VISUAL, "Max gamma override"); }

    @Override public void onTick() {
        Object mc = MinecraftAccess.mc();
        if (mc == null) return;
        Object opts = Reflect.get(mc, "options");
        if (opts == null) return;
        Object gamma = Reflect.get(opts, "gamma");
        try {
            // SimpleOption<Double> — call setValue(100.0)
            Reflect.call(gamma, "setValue", new Class[]{ Object.class }, 100.0);
        } catch (Throwable ignored) {}
    }
}
