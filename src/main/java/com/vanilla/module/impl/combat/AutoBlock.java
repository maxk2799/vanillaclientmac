package com.vanilla.module.impl.combat;

import com.vanilla.hook.MinecraftAccess;
import com.vanilla.module.Category;
import com.vanilla.module.Module;
import com.vanilla.module.ModuleManager;
import com.vanilla.util.Reflect;

/**
 * Keeps a shield / sword block up whenever we aren't actively swinging. On
 * 1.9+ this is right-click-use on the shield item in the off-hand, or (for
 * legacy sword blocking on fork servers) a use-item on the sword.
 */
public final class AutoBlock extends Module implements ModuleManager.Tickable {

    public AutoBlock() { super("AutoBlock", Category.COMBAT, "Hold block whenever idle"); }

    @Override
    public void onTick() {
        Object mc = MinecraftAccess.mc();
        Object p  = MinecraftAccess.player();
        if (mc == null || p == null) return;

        Object inv = Reflect.get(p, "inventory");
        if (inv == null) return;
        Object offhand = Reflect.get(inv, "offHand");
        if (offhand == null) return;

        try {
            Object interactionManager = Reflect.get(mc, "interactionManager");
            if (interactionManager == null) return;
            // Hand.OFF_HAND = 1 ordinal in the enum
            Class<?> hand = Class.forName("net.minecraft.util.Hand");
            Object off = hand.getEnumConstants()[1];
            Reflect.call(interactionManager, "interactItem",
                    new Class[]{ p.getClass(), hand },
                    p, off);
        } catch (Throwable ignored) {}
    }
}
