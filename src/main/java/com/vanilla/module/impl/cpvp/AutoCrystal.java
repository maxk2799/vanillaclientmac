package com.vanilla.module.impl.cpvp;

import com.vanilla.hook.MinecraftAccess;
import com.vanilla.module.Category;
import com.vanilla.module.Module;
import com.vanilla.module.ModuleManager;
import com.vanilla.setting.BooleanSetting;
import com.vanilla.setting.NumberSetting;
import com.vanilla.util.Reflect;
import com.vanilla.util.RotationUtil;
import com.vanilla.util.TimerUtil;

import java.util.List;

/**
 * Crystal PvP automation. Every tick we do three jobs:
 *   1. Scan the world for an existing EndCrystal entity near an enemy and
 *      attack it.
 *   2. If no crystal is near an enemy, find the best obsidian/bedrock face
 *      adjacent to them and place one there.
 *   3. Observe target death — bail early if nothing nearby.
 *
 * Placement priority: faces that put the explosion closest to the enemy's
 * feet while keeping us outside its own damage cone. Damage model is a
 * simplified mojang explosion: 6*(1-(distance/12)) raw damage, then halved
 * by exposure.
 */
public final class AutoCrystal extends Module implements ModuleManager.Tickable {

    private final NumberSetting range     = add(new NumberSetting("range",     5.0, 2.0, 8.0, 0.1));
    private final NumberSetting placeRange= add(new NumberSetting("placeRange",4.5, 2.0, 6.0, 0.1));
    private final NumberSetting minDmg    = add(new NumberSetting("minDamage", 6.0, 2.0, 20.0, 0.5));
    private final NumberSetting maxSelf   = add(new NumberSetting("maxSelf",   4.0, 0.0, 20.0, 0.5));
    private final NumberSetting delay     = add(new NumberSetting("delay",     50.0, 0.0, 500.0, 10.0));
    private final BooleanSetting rotate   = add(new BooleanSetting("rotate",    true));
    private final BooleanSetting antiWeak = add(new BooleanSetting("antiWeak",  true));

    private final TimerUtil clock = new TimerUtil();

    public AutoCrystal() { super("AutoCrystal", Category.CPVP, "Place + break crystals on enemies"); }

    @Override
    public void onTick() {
        if (!clock.hasPassed((long) delay.asDouble())) return;

        Object self = MinecraftAccess.player();
        if (self == null) return;
        double[] sp = MinecraftAccess.playerPos();

        Object enemy = pickEnemy(self, sp);
        if (enemy == null) return;

        Object crystal = pickCrystalToBreak(self, sp, enemy);
        if (crystal != null) {
            if (rotate.get()) silentFace(crystal);
            Object mc = MinecraftAccess.mc();
            if (mc != null) {
                Object im = Reflect.get(mc, "interactionManager");
                if (im != null) Reflect.call(im, "attackEntity",
                        new Class[]{ self.getClass(), crystal.getClass() }, self, crystal);
            }
            clock.reset();
            return;
        }

        double[] face = pickPlacementFace(self, sp, enemy);
        if (face == null) return;
        if (rotate.get()) silentFaceRaw(face[0], face[1], face[2]);
        placeCrystalOn((int) face[0], (int) face[1], (int) face[2]);
        clock.reset();
    }

    private Object pickEnemy(Object self, double[] sp) {
        List<Object> ents = MinecraftAccess.worldEntities();
        Object best = null;
        double bestDist = Double.MAX_VALUE;
        for (Object e : ents) {
            if (e == self) continue;
            if (!e.getClass().getSimpleName().contains("Player")) continue;
            Object alive = Reflect.callAny(e, "isAlive");
            if (alive instanceof Boolean b && !b) continue;
            double[] ep = entityPos(e);
            double d = RotationUtil.dist3(sp[0], sp[1], sp[2], ep[0], ep[1], ep[2]);
            if (d > 8.0) continue;
            if (d < bestDist) { bestDist = d; best = e; }
        }
        return best;
    }

    private Object pickCrystalToBreak(Object self, double[] sp, Object enemy) {
        List<Object> ents = MinecraftAccess.worldEntities();
        double[] ep = entityPos(enemy);
        for (Object e : ents) {
            if (!e.getClass().getSimpleName().contains("EndCrystal")) continue;
            double[] cp = entityPos(e);
            if (RotationUtil.dist3(sp[0], sp[1], sp[2], cp[0], cp[1], cp[2]) > range.asDouble()) continue;
            double dmg = explosionDamage(cp[0], cp[1], cp[2], ep[0], ep[1] + 1.0, ep[2]);
            double self_ = explosionDamage(cp[0], cp[1], cp[2], sp[0], sp[1] + 1.0, sp[2]);
            if (dmg < minDmg.asDouble()) continue;
            if (self_ > maxSelf.asDouble()) continue;
            return e;
        }
        return null;
    }

    private double[] pickPlacementFace(Object self, double[] sp, Object enemy) {
        double[] ep = entityPos(enemy);
        int bx = (int) Math.floor(ep[0]);
        int bz = (int) Math.floor(ep[2]);
        double best = minDmg.asDouble();
        double[] winner = null;
        for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) for (int dy = -1; dy <= 1; dy++) {
            int x = bx + dx, y = (int) ep[1] + dy, z = bz + dz;
            if (!isObsidianOrBedrock(x, y, z)) continue;
            if (!airAt(x, y + 1, z)) continue;
            if (RotationUtil.dist3(sp[0], sp[1], sp[2], x + .5, y + 1.0, z + .5) > placeRange.asDouble()) continue;

            double dmg = explosionDamage(x + .5, y + 1.0, z + .5, ep[0], ep[1] + 1.0, ep[2]);
            double self_ = explosionDamage(x + .5, y + 1.0, z + .5, sp[0], sp[1] + 1.0, sp[2]);
            if (dmg < minDmg.asDouble() || self_ > maxSelf.asDouble()) continue;
            if (antiWeak.get() && dmg < self_ * 1.2) continue;
            if (dmg > best) { best = dmg; winner = new double[]{ x, y, z }; }
        }
        return winner;
    }

    private boolean isObsidianOrBedrock(int x, int y, int z) {
        Object state = blockStateAt(x, y, z);
        if (state == null) return false;
        String n = state.toString().toLowerCase();
        return n.contains("obsidian") || n.contains("bedrock");
    }

    private boolean airAt(int x, int y, int z) {
        Object state = blockStateAt(x, y, z);
        if (state == null) return true;
        Object air = Reflect.callAny(state, "isAir");
        return air instanceof Boolean b && b;
    }

    private Object blockStateAt(int x, int y, int z) {
        Object world = MinecraftAccess.world();
        if (world == null) return null;
        try {
            Class<?> bp = Class.forName("net.minecraft.util.math.BlockPos");
            Object pos = bp.getConstructor(int.class, int.class, int.class).newInstance(x, y, z);
            return Reflect.call(world, "getBlockState", new Class[]{ bp }, pos);
        } catch (Throwable t) { return null; }
    }

    private static double explosionDamage(double cx, double cy, double cz, double px, double py, double pz) {
        double d = RotationUtil.dist3(cx, cy, cz, px, py, pz);
        if (d > 12.0) return 0;
        // simplified crystal explosion (6 power → ~12 damage at point-blank)
        double raw = (1.0 - d / 12.0) * 12.0;
        return Math.max(0, raw);
    }

    private static double[] entityPos(Object e) {
        try {
            double x = ((Number) e.getClass().getMethod("getX").invoke(e)).doubleValue();
            double y = ((Number) e.getClass().getMethod("getY").invoke(e)).doubleValue();
            double z = ((Number) e.getClass().getMethod("getZ").invoke(e)).doubleValue();
            return new double[]{x,y,z};
        } catch (Throwable t) { return new double[]{0,0,0}; }
    }

    private static void silentFace(Object target) {
        double[] tp = entityPos(target);
        silentFaceRaw(tp[0], tp[1], tp[2]);
    }

    private static void silentFaceRaw(double x, double y, double z) {
        double[] sp = MinecraftAccess.playerPos();
        float[] rot = RotationUtil.faceTarget(sp[0], sp[1] + 1.62, sp[2], x, y, z);
        // reuse Killaura's silent-rotation helper via its packet path
        com.vanilla.module.impl.combat.KillauraBridge.sendRot(rot[0], rot[1]);
    }

    private static void placeCrystalOn(int x, int y, int z) {
        try {
            Class<?> bp = Class.forName("net.minecraft.util.math.BlockPos");
            Object pos = bp.getConstructor(int.class, int.class, int.class).newInstance(x, y, z);

            Class<?> dir = Class.forName("net.minecraft.util.math.Direction");
            Object up = dir.getField("UP").get(null);

            Class<?> vec3d = Class.forName("net.minecraft.util.math.Vec3d");
            Object hit = vec3d.getConstructor(double.class, double.class, double.class)
                              .newInstance(x + 0.5, y + 1.0, z + 0.5);

            Class<?> result = Class.forName("net.minecraft.util.hit.BlockHitResult");
            Object bhr = result.getConstructor(vec3d, dir, bp, boolean.class)
                               .newInstance(hit, up, pos, false);

            Class<?> hand = Class.forName("net.minecraft.util.Hand");
            Object mainHand = hand.getEnumConstants()[0];

            Object mc = MinecraftAccess.mc();
            Object im = Reflect.get(mc, "interactionManager");
            if (im == null) return;
            Reflect.call(im, "interactBlock",
                    new Class[]{ MinecraftAccess.player().getClass(), hand, result },
                    MinecraftAccess.player(), mainHand, bhr);
        } catch (Throwable ignored) {}
    }
}
