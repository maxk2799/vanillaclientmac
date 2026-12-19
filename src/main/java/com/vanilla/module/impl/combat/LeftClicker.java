package com.vanilla.module.impl.combat;

import com.vanilla.hook.MinecraftAccess;
import com.vanilla.module.Category;
import com.vanilla.module.Module;
import com.vanilla.module.ModuleManager;
import com.vanilla.setting.NumberSetting;
import com.vanilla.util.Reflect;
import com.vanilla.util.TimerUtil;

/**
 * AutoClicker for the left mouse button. Works at the Minecraft input layer,
 * so it swings and does regular raycast hits — no cheated reach, just
 * frequency. Clamped to 1–20 CPS.
 */
public final class LeftClicker extends Module implements ModuleManager.Tickable {

    private final NumberSetting cps  = add(new NumberSetting("cps",  12.0, 1.0, 20.0, 0.5));
    private final NumberSetting jitr = add(new NumberSetting("jitter", 1.5, 0.0, 5.0, 0.1));

    private final TimerUtil clock = new TimerUtil();
    private final java.util.Random rng = new java.util.Random();

    public LeftClicker() { super("LeftClicker", Category.COMBAT, "Auto left-click"); }

    @Override
    public void onTick() {
        double jitter = (rng.nextDouble() * 2 - 1) * jitr.asDouble();
        long gap = (long) Math.max(25, 1000.0 / (cps.asDouble() + jitter));
        if (!clock.hasPassed(gap)) return;
        clock.reset();

        Object mc = MinecraftAccess.mc();
        if (mc == null) return;
        Reflect.call(mc, "doAttack", new Class[]{}, new Object[]{});
    }
}
