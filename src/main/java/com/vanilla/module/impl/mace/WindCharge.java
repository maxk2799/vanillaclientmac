package com.vanilla.module.impl.mace;

import com.vanilla.hook.MinecraftAccess;
import com.vanilla.module.Category;
import com.vanilla.module.Module;
import com.vanilla.module.ModuleManager;
import com.vanilla.setting.NumberSetting;
import com.vanilla.util.Reflect;
import com.vanilla.util.TimerUtil;

/**
 * Auto-throws Wind Charges downward whenever we're above a surface, giving
 * the mace a cheap launch assist. Throws from off-hand so it doesn't fight
 * with a mace swing in main.
 */
public final class WindCharge extends Module implements ModuleManager.Tickable {

    private final NumberSetting cooldown = add(new NumberSetting("cooldown", 200.0, 80.0, 1000.0, 20.0));
    private final TimerUtil clock = new TimerUtil();

    public WindCharge() { super("WindCharge", Category.MACE, "Auto-throw wind charges for height"); }

    @Override
    public void onTick() {
        if (!clock.hasPassed((long) cooldown.asDouble())) return;
        Object p = MinecraftAccess.player();
        if (p == null) return;
        Object onGround = Reflect.callAny(p, "isOnGround");
        if (!(onGround instanceof Boolean b) || !b) return;

        try {
            Object mc = MinecraftAccess.mc();
            Object im = Reflect.get(mc, "interactionManager");
            Class<?> hand = Class.forName("net.minecraft.util.Hand");
            Object off = hand.getEnumConstants()[1];
            Reflect.call(im, "interactItem", new Class[]{ p.getClass(), hand }, p, off);
            clock.reset();
        } catch (Throwable ignored) {}
    }
}
