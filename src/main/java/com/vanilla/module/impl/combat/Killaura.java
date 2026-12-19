package com.vanilla.module.impl.combat;

import com.vanilla.hook.MinecraftAccess;
import com.vanilla.hook.PacketHook;
import com.vanilla.module.Category;
import com.vanilla.module.Module;
import com.vanilla.module.ModuleManager;
import com.vanilla.setting.BooleanSetting;
import com.vanilla.setting.ModeSetting;
import com.vanilla.setting.NumberSetting;
import com.vanilla.util.HumanClick;
import com.vanilla.util.HumanRotate;
import com.vanilla.util.Reflect;
import com.vanilla.util.RotationUtil;

import java.util.List;

/**
 * Anti-cheat-aware killaura. Each tick:
 *   1. Pick target (closest / lowestHp / angle). Never changes target
 *      across consecutive ticks faster than 300ms (rapid target switch
 *      is a flag).
 *   2. Compute aim point: hitbox center + randomised in-hitbox offset
 *      (shoulder / chest / head drift from HumanRotate). Not the
 *      exact center — perfect precision is a flag.
 *   3. Step rotation toward aim via HumanRotate (ease-out curve + max
 *      step cap — no snap). Rotation goes out as a silent packet so
 *      the client view doesn't move.
 *   4. Only attack when rotation is on target (within 1.5°) AND the
 *      vanilla attack cooldown is fully charged (getAttackCooldownProgress
 *      == 1.0f). Attacking on cooldown is one of the easiest flags.
 *   5. Click is scheduled through HumanClick so sustained aura can't be
 *      distinguished from a human fighting back.
 *
 * `range` capped at 3.1 by default — vanilla reach is 3.0 for melee. Grim
 * allows ~3.15 lenience; stay inside it.
 */
public final class Killaura extends Module implements ModuleManager.Tickable {

    private final NumberSetting  range     = add(new NumberSetting("range",     3.1, 2.8, 4.5, 0.05));
    private final NumberSetting  cps       = add(new NumberSetting("targetCps", 8.0, 2.0, 15.0, 0.5));
    private final NumberSetting  fov       = add(new NumberSetting("fov",       120.0, 30.0, 360.0, 10.0));
    private final ModeSetting    target    = add(new ModeSetting("target",    "closest", "closest", "lowestHp", "angle"));
    private final BooleanSetting players   = add(new BooleanSetting("players",  true));
    private final BooleanSetting mobs      = add(new BooleanSetting("mobs",     false));
    private final BooleanSetting silent    = add(new BooleanSetting("silent",   true));
    private final BooleanSetting respectCd = add(new BooleanSetting("respectCooldown", true));

    private HumanClick  clicker;
    private HumanRotate rotator;
    private Object      lockedTarget;
    private long        lockedAt;
    private float       stagedYaw, stagedPitch;

    public Killaura() { super("Killaura", Category.COMBAT, "Human-profile auto-swing"); }

    @Override protected void onEnable() {
        clicker = new HumanClick(cps.asDouble());
        rotator = new HumanRotate(25f /*deg per tick max*/, 0.45f /*ease factor*/);
        lockedTarget = null;
    }

    @Override protected void onDisable() {
        clicker = null;
        rotator = null;
        lockedTarget = null;
    }

    @Override
    public void onTick() {
        if (clicker == null) return;

        Object player = MinecraftAccess.player();
        if (player == null) return;
        double[] ep = MinecraftAccess.playerPos();
        float[]  er = MinecraftAccess.playerRotation();

        Object candidate = pickTarget(player, ep, er);

        // sticky target: don't switch faster than 300ms
        if (candidate != lockedTarget
                && System.currentTimeMillis() - lockedAt < 300
                && isAlive(lockedTarget)
                && inRange(ep, lockedTarget)) {
            candidate = lockedTarget;
        }
        if (candidate != lockedTarget) {
            lockedTarget = candidate;
            lockedAt = System.currentTimeMillis();
            clicker.pause(); // rearming after a switch delays click, like a human
        }
        if (lockedTarget == null) return;

        // compute aim point with in-hitbox region offset
        double[] tp = entityPos(lockedTarget);
        double[] off = rotator.hitboxOffset();
        float[] desired = RotationUtil.faceTarget(
                ep[0], ep[1] + 1.62, ep[2],
                tp[0] + off[0], tp[1] + off[1], tp[2] + off[2]);

        // step rotation (not snap)
        float[] stepped = rotator.step(stagedYaw == 0 ? er[0] : stagedYaw,
                                       stagedPitch == 0 ? er[1] : stagedPitch,
                                       desired[0], desired[1]);
        stagedYaw   = stepped[0];
        stagedPitch = stepped[1];

        if (silent.get()) sendSilentRotation(stagedYaw, stagedPitch);
        else setPlayerRotation(player, stagedYaw, stagedPitch);

        // attack only when we're actually looking at the target AND cooldown ready
        if (!HumanRotate.onTarget(stagedYaw, stagedPitch, desired[0], desired[1])) return;
        if (respectCd.get() && !cooldownReady(player)) return;
        if (!clicker.ready()) return;

        attack(lockedTarget);
        swing();
        clicker.consume();
    }

    private boolean inRange(double[] ep, Object e) {
        if (e == null) return false;
        double[] tp = entityPos(e);
        return RotationUtil.dist3(ep[0], ep[1], ep[2], tp[0], tp[1], tp[2]) <= range.asDouble();
    }

    private Object pickTarget(Object self, double[] ep, float[] er) {
        List<Object> ents = MinecraftAccess.worldEntities();
        Object best = null;
        double bestScore = Double.MAX_VALUE;
        for (Object e : ents) {
            if (e == self) continue;
            if (!filterByType(e)) continue;
            if (!isAlive(e)) continue;
            if (!inRange(ep, e)) continue;

            double[] ep2 = entityPos(e);
            float[] dirTo = RotationUtil.faceTarget(ep[0], ep[1] + 1.62, ep[2], ep2[0], ep2[1] + 1.0, ep2[2]);
            float ang = Math.abs(RotationUtil.wrap(dirTo[0] - er[0]));
            if (ang > fov.asDouble() / 2.0) continue;

            double score;
            switch (target.get()) {
                case "lowestHp" -> score = health(e);
                case "angle"    -> score = ang;
                default         -> score = RotationUtil.dist3(ep[0], ep[1], ep[2], ep2[0], ep2[1], ep2[2]);
            }
            if (score < bestScore) { bestScore = score; best = e; }
        }
        return best;
    }

    private boolean filterByType(Object e) {
        String n = e.getClass().getSimpleName();
        if (n.contains("Player")) return players.get();
        if (n.contains("Item") || n.contains("Xp") || n.contains("Experience")) return false;
        return mobs.get();
    }

    private static boolean isAlive(Object e) {
        if (e == null) return false;
        Object alive = Reflect.callAny(e, "isAlive");
        if (alive instanceof Boolean b) return b;
        Object hp = Reflect.callAny(e, "getHealth");
        return !(hp instanceof Number n) || n.floatValue() > 0f;
    }

    private static float health(Object e) {
        Object hp = Reflect.callAny(e, "getHealth");
        return hp instanceof Number n ? n.floatValue() : Float.MAX_VALUE;
    }

    private static double[] entityPos(Object e) {
        try {
            double x = ((Number) e.getClass().getMethod("getX").invoke(e)).doubleValue();
            double y = ((Number) e.getClass().getMethod("getY").invoke(e)).doubleValue();
            double z = ((Number) e.getClass().getMethod("getZ").invoke(e)).doubleValue();
            return new double[]{x,y,z};
        } catch (Throwable t) { return new double[]{0,0,0}; }
    }

    private static boolean cooldownReady(Object player) {
        Object v = Reflect.callAny(player, "getAttackCooldownProgress", "getCooledAttackStrength");
        if (v instanceof Number n) return n.floatValue() >= 0.95f;
        return true;
    }

    private static void setPlayerRotation(Object player, float yaw, float pitch) {
        try {
            player.getClass().getMethod("setYaw",   float.class).invoke(player, yaw);
            player.getClass().getMethod("setPitch", float.class).invoke(player, pitch);
        } catch (Throwable ignored) {}
    }

    private static void sendSilentRotation(float yaw, float pitch) {
        KillauraBridge.sendRot(yaw, pitch);
    }

    private static void attack(Object target) {
        Object mc = MinecraftAccess.mc();
        if (mc == null || target == null) return;
        try {
            Object interactionManager = Reflect.get(mc, "interactionManager");
            if (interactionManager != null) {
                Reflect.call(interactionManager, "attackEntity",
                        new Class[]{ MinecraftAccess.player().getClass(), target.getClass() },
                        MinecraftAccess.player(), target);
            }
        } catch (Throwable ignored) {}
    }

    private static void swing() {
        Object player = MinecraftAccess.player();
        if (player == null) return;
        Reflect.callAny(player, "swingHand", "swing");
    }
}
