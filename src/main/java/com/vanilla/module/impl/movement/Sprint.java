package com.vanilla.module.impl.movement;

import com.vanilla.hook.MinecraftAccess;
import com.vanilla.module.Category;
import com.vanilla.module.Module;
import com.vanilla.module.ModuleManager;

public final class Sprint extends Module implements ModuleManager.Tickable {
    public Sprint() { super("Sprint", Category.MOVEMENT, "Force player to sprint forward"); }

    @Override public void onTick() {
        Object p = MinecraftAccess.player();
        if (p == null) return;
        try { p.getClass().getMethod("setSprinting", boolean.class).invoke(p, true); } catch (Throwable ignored) {}
    }
}
