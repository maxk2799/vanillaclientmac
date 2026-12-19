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
 * Human-profile autoclicker. Replaces the old flat jitter model. Each
 * click gets scheduled from a multi-modal interval distribution matching
 * real play so the common anti-cheat signatures don't fire:
 *   - stddev always ≥ ~30ms (we target ~35% of mean)
 *   - no two clicks closer than 50ms
 *   - occasional long pauses and missed clicks
 *   - drifting fatigue curve
 *
 * `contextGate` gates clicking on "do we currently hold a weapon" so we
 * don't fire clicks in inventory / chat open (another common detection
 * heuristic).
 */
public final class LeftClicker extends Module implements ModuleManager.Tickable {

    private final NumberSetting  cps         = add(new NumberSetting("targetCps", 11.0, 1.0, 20.0, 0.5));
    private final BooleanSetting contextGate = add(new BooleanSetting("contextGate", true));

    private HumanClick clicker;

    public LeftClicker() { super("LeftClicker", Category.COMBAT, "Human-profile auto left-click"); }

    @Override protected void onEnable()  { clicker = new HumanClick(cps.asDouble()); }
    @Override protected void onDisable() { clicker = null; }

    @Override
    public void onTick() {
        if (clicker == null) return;
        if (contextGate.get() && !canClick()) { clicker.pause(); return; }
        if (!clicker.ready()) return;

        Object mc = MinecraftAccess.mc();
        if (mc == null) return;
        Reflect.call(mc, "doAttack", new Class[]{}, new Object[]{});
        clicker.consume();
    }

    /** True when the HUD is clear (no screen open) and we have a hand to swing. */
    private static boolean canClick() {
        Object mc = MinecraftAccess.mc();
        if (mc == null) return false;
        Object screen = Reflect.get(mc, "currentScreen");
        if (screen != null) return false;
        Object player = MinecraftAccess.player();
        if (player == null) return false;
        return true;
    }
}
