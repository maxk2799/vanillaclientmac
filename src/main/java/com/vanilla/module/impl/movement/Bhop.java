package com.vanilla.module.impl.movement;

import com.vanilla.hook.MinecraftAccess;
import com.vanilla.module.Category;
import com.vanilla.module.Module;
import com.vanilla.module.ModuleManager;
import com.vanilla.util.Reflect;

/**
 * Jumps the instant the player hits ground while holding W. Combines with
 * sprint to approximate a legacy b-hop.
 */
public final class Bhop extends Module implements ModuleManager.Tickable {
    public Bhop() { super("Bhop", Category.MOVEMENT, "Hop on landing"); }

    @Override public void onTick() {
        Object p = MinecraftAccess.player();
        if (p == null) return;
        Object onGround = Reflect.callAny(p, "isOnGround");
        if (!(onGround instanceof Boolean b) || !b) return;
        try { p.getClass().getMethod("jump").invoke(p); } catch (Throwable ignored) {}
    }
}
