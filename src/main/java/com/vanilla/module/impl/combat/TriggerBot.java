package com.vanilla.module.impl.combat;

import com.vanilla.hook.MinecraftAccess;
import com.vanilla.module.Category;
import com.vanilla.module.Module;
import com.vanilla.module.ModuleManager;
import com.vanilla.setting.BooleanSetting;
import com.vanilla.util.Reflect;
import com.vanilla.util.TimerUtil;

/**
 * Fires an attack when the crosshair is already on a valid entity. Unlike
 * Killaura this doesn't move the camera — it just waits for the user's own
 * aim to land and then clicks.
 */
public final class TriggerBot extends Module implements ModuleManager.Tickable {

    private final BooleanSetting playersOnly = add(new BooleanSetting("playersOnly", true));
    private final TimerUtil clock = new TimerUtil();

    public TriggerBot() { super("TriggerBot", Category.COMBAT, "Click when crosshair lands on a target"); }

    @Override
    public void onTick() {
        if (!clock.hasPassed(60)) return;
        Object mc = MinecraftAccess.mc();
        if (mc == null) return;
        Object crosshair = Reflect.get(mc, "crosshairTarget");
        if (crosshair == null) return;
        // HitResult.Type.ENTITY ordinal == 1
        Object type = Reflect.callAny(crosshair, "getType");
        if (type == null || !"ENTITY".equals(type.toString())) return;

        Object ent = Reflect.callAny(crosshair, "getEntity");
        if (ent == null) return;
        if (playersOnly.get() && !ent.getClass().getSimpleName().contains("Player")) return;

        Reflect.call(mc, "doAttack", new Class[]{}, new Object[]{});
        clock.reset();
    }
}
