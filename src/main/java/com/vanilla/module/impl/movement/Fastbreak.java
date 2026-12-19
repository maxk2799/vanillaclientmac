package com.vanilla.module.impl.movement;

import com.vanilla.hook.MinecraftAccess;
import com.vanilla.module.Category;
import com.vanilla.module.Module;
import com.vanilla.module.ModuleManager;
import com.vanilla.setting.NumberSetting;
import com.vanilla.util.Reflect;

/**
 * Multiplies the client's block-breaking delta. Server still enforces its
 * own break time, so this mostly helps on self-hosted / vanilla survival.
 */
public final class Fastbreak extends Module implements ModuleManager.Tickable {

    private final NumberSetting mult = add(new NumberSetting("multiplier", 2.5, 1.0, 10.0, 0.1));

    public Fastbreak() { super("Fastbreak", Category.MOVEMENT, "Speed up block breaking"); }

    @Override public void onTick() {
        Object mc = MinecraftAccess.mc();
        Object im = Reflect.get(mc, "interactionManager");
        if (im == null) return;
        try {
            // ClientPlayerInteractionManager.blockBreakingCooldown
            var f = im.getClass().getDeclaredField("blockBreakingCooldown");
            f.setAccessible(true);
            int cur = f.getInt(im);
            if (cur > 0) f.setInt(im, Math.max(0, (int) (cur / mult.asDouble())));
        } catch (Throwable ignored) {}
    }
}
