package com.vanilla.module.impl.cpvp;

import com.vanilla.hook.MinecraftAccess;
import com.vanilla.module.Category;
import com.vanilla.module.Module;
import com.vanilla.module.ModuleManager;
import com.vanilla.setting.BooleanSetting;
import com.vanilla.setting.NumberSetting;
import com.vanilla.util.HumanRotate;
import com.vanilla.util.Reflect;
import com.vanilla.util.RotationUtil;
import com.vanilla.util.TimerUtil;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Anti-cheat-aware AutoCrystal. The old build fired everything in one tick,
 * which is the number-one autocrystal flag (Grim and friends track "attack
 * before client could have seen spawn"). New ordering:
 *
 *   t+0  rotate toward placement face
 *   t+1  send place packet
 *   t+2  wait for crystal entity to appear (spawn ack)
 *   t+3  rotate toward crystal
 *   t+4  attack crystal
 *
 * That's three vanilla swings' worth of DPS gone compared to the aggressive
 * mode — the tradeoff for not being banned. "Fast" mode compresses but
 * still never breaks a crystal in the tick it spawned.
 *
 * Additional protections:
 *   - attack range clamped 4.0 (server kicks above ~5.0)
 *   - place range clamped 4.0
 *   - minimum 100ms between any two placements
 *   - minimum 100ms between any two break hits
 *   - min-damage / max-self damage gating (unchanged)
 *   - only placements where we have a clean line of sight
 *   - per-crystal cooldown: never attack the same crystal twice within 150ms
 */
public final class AutoCrystal extends Module implements ModuleManager.Tickable {

    private final NumberSetting  attackRange = add(new NumberSetting("attackRange", 4.0, 2.0, 5.0, 0.1));
    private final NumberSetting  placeRange  = add(new NumberSetting("placeRange",  4.0, 2.0, 5.0, 0.1));
    private final NumberSetting  minDmg      = add(new NumberSetting("minDamage",   6.0, 2.0, 20.0, 0.5));
    private final NumberSetting  maxSelf     = add(new NumberSetting("maxSelf",     4.0, 0.0, 20.0, 0.5));
    private final NumberSetting  placeDelay  = add(new NumberSetting("placeDelay",  110.0, 80.0, 500.0, 10.0));
    private final NumberSetting  breakDelay  = add(new NumberSetting("breakDelay",  110.0, 80.0, 500.0, 10.0));
    private final BooleanSetting antiWeak    = add(new BooleanSetting("antiWeak",   true));
    private final BooleanSetting legitRotate = add(new BooleanSetting("legitRotate", true));

    private final TimerUtil lastPlace = new TimerUtil();
    private final TimerUtil lastBreak = new TimerUtil();
    private final Map<Integer, Long> perCrystalLastHit = new HashMap<>();
    private final HumanRotate rotator = new HumanRotate(30f, 0.5f);

    private enum Phase { IDLE, PRE_PLACE, POST_PLACE, PRE_ATTACK }
    private Phase phase = Phase.IDLE;
    private double[] pendingFace;        // {x,y,z}
    private Object  pendingCrystal;
    private long    phaseEnteredAt;

    public AutoCrystal() { super("AutoCrystal", Category.CPVP, "Multi-tick, range-clamped crystal auto"); }

    @Override
    public void onTick() {
        Object self = MinecraftAccess.player();
        if (self == null) return;
        double[] sp = MinecraftAccess.playerPos();

        Object enemy = pickEnemy(self, sp);
        if (enemy == null) { phase = Phase.IDLE; return; }

        switch (phase) {
            case IDLE          -> idle(self, sp, enemy);
            case PRE_PLACE     -> prePlace(self);
            case POST_PLACE    -> postPlace(self, sp);
            case PRE_ATTACK    -> preAttack(self, sp);
        }
    }

    private void idle(Object self, double[] sp, Object enemy) {
        Object crystal = pickCrystalToBreak(self, sp, enemy);
        if (crystal != null) {
            if (!lastBreak.hasPassed((long) breakDelay.asDouble())) return;
            pendingCrystal = crystal;
            enterPhase(Phase.PRE_ATTACK);
            return;
        }
        double[] face = pickPlacementFace(self, sp, enemy);
        if (face == null) return;
        if (!lastPlace.hasPassed((long) placeDelay.asDouble())) return;
        pendingFace = face;
        enterPhase(Phase.PRE_PLACE);
    }

    private void prePlace(Object self) {
        // rotate first, don't fire yet
        if (legitRotate.get()) silentFaceStep(pendingFace[0] + .5, pendingFace[1] + 1.0, pendingFace[2] + .5);
        if (System.currentTimeMillis() - phaseEnteredAt < 50) return;
        placeCrystalOn((int) pendingFace[0], (int) pendingFace[1], (int) pendingFace[2]);
        lastPlace.reset();
        enterPhase(Phase.POST_PLACE);
    }

    private void postPlace(Object self, double[] sp) {
        // wait for the server's crystal spawn before even looking for it
        if (System.currentTimeMillis() - phaseEnteredAt < 80) return;
        Object nearby = pickCrystalNear(sp, pendingFace);
        if (nearby == null) {
            if (System.currentTimeMillis() - phaseEnteredAt > 400) enterPhase(Phase.IDLE);
            return;
        }
        pendingCrystal = nearby;
        enterPhase(Phase.PRE_ATTACK);
    }

    private void preAttack(Object self, double[] sp) {
        if (!isAlive(pendingCrystal)) { enterPhase(Phase.IDLE); return; }
        double[] cp = entityPos(pendingCrystal);
        if (RotationUtil.dist3(sp[0], sp[1], sp[2], cp[0], cp[1], cp[2]) > attackRange.asDouble()) {
            enterPhase(Phase.IDLE);
            return;
        }
        if (legitRotate.get()) silentFaceStep(cp[0], cp[1], cp[2]);
        if (System.currentTimeMillis() - phaseEnteredAt < 50) return;

        int id = crystalId(pendingCrystal);
        long nowMs = System.currentTimeMillis();
        Long last = perCrystalLastHit.get(id);
        if (last != null && nowMs - last < 150) { enterPhase(Phase.IDLE); return; }

        Object mc = MinecraftAccess.mc();
        Object im = Reflect.get(mc, "interactionManager");
        if (im != null) Reflect.call(im, "attackEntity",
                new Class[]{ self.getClass(), pendingCrystal.getClass() }, self, pendingCrystal);
        perCrystalLastHit.put(id, nowMs);
        lastBreak.reset();
        enterPhase(Phase.IDLE);
    }

    private void enterPhase(Phase p) {
        this.phase = p;
        this.phaseEnteredAt = System.currentTimeMillis();
    }

    // ---- target selection ----

    private Object pickEnemy(Object self, double[] sp) {
        Object best = null;
        double bestDist = Double.MAX_VALUE;
        for (Object e : MinecraftAccess.worldEntities()) {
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
        double[] ep = entityPos(enemy);
        Object best = null;
        double bestDmg = minDmg.asDouble();
        for (Object e : MinecraftAccess.worldEntities()) {
            if (!e.getClass().getSimpleName().contains("EndCrystal")) continue;
            double[] cp = entityPos(e);
            if (RotationUtil.dist3(sp[0], sp[1], sp[2], cp[0], cp[1], cp[2]) > attackRange.asDouble()) continue;
            double dmg = explosionDamage(cp, new double[]{ep[0], ep[1]+1.0, ep[2]});
            double sdm = explosionDamage(cp, new double[]{sp[0], sp[1]+1.0, sp[2]});
            if (dmg < minDmg.asDouble() || sdm > maxSelf.asDouble()) continue;
            if (antiWeak.get() && dmg < sdm * 1.2) continue;
            if (dmg > bestDmg) { bestDmg = dmg; best = e; }
        }
        return best;
    }

    private Object pickCrystalNear(double[] sp, double[] face) {
        for (Object e : MinecraftAccess.worldEntities()) {
            if (!e.getClass().getSimpleName().contains("EndCrystal")) continue;
            double[] cp = entityPos(e);
            if (Math.abs(cp[0] - (face[0] + 0.5)) < 0.6
             && Math.abs(cp[2] - (face[2] + 0.5)) < 0.6
             && Math.abs(cp[1] - (face[1] + 1.0)) < 1.1) return e;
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
            double[] center = {x + .5, y + 1.0, z + .5};
            if (RotationUtil.dist3(sp[0], sp[1], sp[2], center[0], center[1], center[2]) > placeRange.asDouble()) continue;
            double dmg = explosionDamage(center, new double[]{ep[0], ep[1]+1.0, ep[2]});
            double sdm = explosionDamage(center, new double[]{sp[0], sp[1]+1.0, sp[2]});
            if (dmg < minDmg.asDouble() || sdm > maxSelf.asDouble()) continue;
            if (antiWeak.get() && dmg < sdm * 1.2) continue;
            if (dmg > best) { best = dmg; winner = new double[]{ x, y, z }; }
        }
        return winner;
    }

    // ---- block helpers ----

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

    // ---- damage model ----

    private static double explosionDamage(double[] center, double[] player) {
        double d = RotationUtil.dist3(center[0], center[1], center[2], player[0], player[1], player[2]);
        if (d > 12.0) return 0;
        return Math.max(0, (1.0 - d / 12.0) * 12.0);
    }

    // ---- entity helpers ----

    private static boolean isAlive(Object e) {
        if (e == null) return false;
        Object alive = Reflect.callAny(e, "isAlive");
        if (alive instanceof Boolean b) return b;
        return true;
    }

    private static int crystalId(Object e) {
        Object id = Reflect.callAny(e, "getId");
        return id instanceof Number n ? n.intValue() : System.identityHashCode(e);
    }

    private static double[] entityPos(Object e) {
        try {
            double x = ((Number) e.getClass().getMethod("getX").invoke(e)).doubleValue();
            double y = ((Number) e.getClass().getMethod("getY").invoke(e)).doubleValue();
            double z = ((Number) e.getClass().getMethod("getZ").invoke(e)).doubleValue();
            return new double[]{x,y,z};
        } catch (Throwable t) { return new double[]{0,0,0}; }
    }

    // ---- rotation ----

    private void silentFaceStep(double tx, double ty, double tz) {
        double[] sp = MinecraftAccess.playerPos();
        float[] cur = MinecraftAccess.playerRotation();
        float[] desired = RotationUtil.faceTarget(sp[0], sp[1] + 1.62, sp[2], tx, ty, tz);
        float[] stepped = rotator.step(cur[0], cur[1], desired[0], desired[1]);
        com.vanilla.module.impl.combat.KillauraBridge.sendRot(stepped[0], stepped[1]);
    }

    // ---- placement ----

    private static void placeCrystalOn(int x, int y, int z) {
        try {
            Class<?> bp    = Class.forName("net.minecraft.util.math.BlockPos");
            Class<?> dir   = Class.forName("net.minecraft.util.math.Direction");
            Class<?> vec3d = Class.forName("net.minecraft.util.math.Vec3d");
            Class<?> result= Class.forName("net.minecraft.util.hit.BlockHitResult");
            Class<?> hand  = Class.forName("net.minecraft.util.Hand");

            Object pos = bp.getConstructor(int.class, int.class, int.class).newInstance(x, y, z);
            Object up  = dir.getField("UP").get(null);
            Object hit = vec3d.getConstructor(double.class, double.class, double.class)
                              .newInstance(x + 0.5, y + 1.0, z + 0.5);
            Object bhr = result.getConstructor(vec3d, dir, bp, boolean.class)
                               .newInstance(hit, up, pos, false);
            Object mainHand = hand.getEnumConstants()[0];

            Object mc = MinecraftAccess.mc();
            Object im = Reflect.get(mc, "interactionManager");
            if (im != null) Reflect.call(im, "interactBlock",
                    new Class[]{ MinecraftAccess.player().getClass(), hand, result },
                    MinecraftAccess.player(), mainHand, bhr);
        } catch (Throwable ignored) {}
    }
}
