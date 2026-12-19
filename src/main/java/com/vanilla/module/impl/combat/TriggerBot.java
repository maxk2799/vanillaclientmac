package com.vanilla.module.impl.combat;

import com.vanilla.hook.MinecraftAccess;
import com.vanilla.module.Category;
import com.vanilla.module.Module;
import com.vanilla.module.ModuleManager;
import com.vanilla.setting.BooleanSetting;
import com.vanilla.setting.NumberSetting;
import com.vanilla.util.HumanClick;
import com.vanilla.util.Reflect;

/**
 * Fires an attack when the crosshair is already on a valid entity. Unlike
 * Killaura this doesn't move the camera — just waits for the user's own
 * aim to land and then clicks, through a HumanClick distribution so the
 * click pattern isn't a sub-50ms spike that looks exactly like a bot.
 *
 * Also adds a small reaction-time delay (90–180ms configurable) between
 * crosshair-landing and click, so trigger-ins don't look instantaneous.
 */
public final class TriggerBot extends Module implements ModuleManager.Tickable {

    private final BooleanSetting playersOnly = add(new BooleanSetting("playersOnly", true));
    private final NumberSetting  reactionMs  = add(new NumberSetting("reactionMs",  110.0, 60.0, 400.0, 10.0));
    private final NumberSetting  cps         = add(new NumberSetting("targetCps",   10.0, 2.0, 15.0, 0.5));

    private HumanClick clicker;
    private long crosshairSince = 0L;
    private Object lastSeen = null;

    public TriggerBot() { super("TriggerBot", Category.COMBAT, "Delayed click when crosshair lands on target"); }

    @Override protected void onEnable()  { clicker = new HumanClick(cps.asDouble()); }
    @Override protected void onDisable() { clicker = null; crosshairSince = 0L; lastSeen = null; }

    @Override
    public void onTick() {
        if (clicker == null) return;
        Object mc = MinecraftAccess.mc();
        if (mc == null) return;
        Object crosshair = Reflect.get(mc, "crosshairTarget");
        if (crosshair == null) { crosshairSince = 0L; lastSeen = null; return; }
        Object type = Reflect.callAny(crosshair, "getType");
        if (type == null || !"ENTITY".equals(type.toString())) { crosshairSince = 0L; lastSeen = null; return; }

        Object ent = Reflect.callAny(crosshair, "getEntity");
        if (ent == null) { crosshairSince = 0L; lastSeen = null; return; }
        if (playersOnly.get() && !ent.getClass().getSimpleName().contains("Player")) return;

        if (ent != lastSeen) { lastSeen = ent; crosshairSince = System.currentTimeMillis(); return; }
        if (System.currentTimeMillis() - crosshairSince < (long) reactionMs.asDouble()) return;
        if (!clicker.ready()) return;

        Reflect.call(mc, "doAttack", new Class[]{}, new Object[]{});
        clicker.consume();
    }
}
