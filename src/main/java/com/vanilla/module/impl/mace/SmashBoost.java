package com.vanilla.module.impl.mace;

import com.vanilla.event.impl.PacketEvent;
import com.vanilla.hook.MinecraftAccess;
import com.vanilla.module.Category;
import com.vanilla.module.Module;
import com.vanilla.module.ModuleManager;
import com.vanilla.setting.NumberSetting;
import com.vanilla.util.Reflect;
import com.vanilla.util.TimerUtil;

/**
 * Densifier variant for Mace: when a mace hit lands, Smash Attack enchant
 * does an AoE burst. We pre-align close targets using the standard crystal
 * attack flow so a single swing counts for multiple nearby entities.
 */
public final class SmashBoost extends Module implements ModuleManager.Tickable {

    private final NumberSetting radius = add(new NumberSetting("radius", 3.0, 1.0, 5.0, 0.1));
    private final TimerUtil clock = new TimerUtil();

    public SmashBoost() { super("SmashBoost", Category.MACE, "Line up smash AoE on multi-hit"); }

    @Override
    public void onTick() {
        if (!clock.hasPassed(150)) return;
        clock.reset();

        Object self = MinecraftAccess.player();
        if (self == null) return;

        double[] sp = MinecraftAccess.playerPos();
        Object mc = MinecraftAccess.mc();
        Object im = Reflect.get(mc, "interactionManager");
        if (im == null) return;

        for (Object e : MinecraftAccess.worldEntities()) {
            if (e == self) continue;
            if (!e.getClass().getSimpleName().contains("Player")) continue;
            double[] ep = entityPos(e);
            double d = com.vanilla.util.RotationUtil.dist3(sp[0], sp[1], sp[2], ep[0], ep[1], ep[2]);
            if (d > radius.asDouble()) continue;
            Reflect.call(im, "attackEntity",
                    new Class[]{ self.getClass(), e.getClass() }, self, e);
        }
    }

    private static double[] entityPos(Object e) {
        try {
            double x = ((Number) e.getClass().getMethod("getX").invoke(e)).doubleValue();
            double y = ((Number) e.getClass().getMethod("getY").invoke(e)).doubleValue();
            double z = ((Number) e.getClass().getMethod("getZ").invoke(e)).doubleValue();
            return new double[]{x,y,z};
        } catch (Throwable t) { return new double[]{0,0,0}; }
    }
}
