package com.vanilla.module.impl.combat;

import com.vanilla.Vanilla;
import com.vanilla.event.impl.UpdateEvent;
import com.vanilla.hook.MinecraftAccess;
import com.vanilla.hook.PacketHook;
import com.vanilla.module.Category;
import com.vanilla.module.Module;
import com.vanilla.module.ModuleManager;
import com.vanilla.setting.BooleanSetting;
import com.vanilla.setting.ModeSetting;
import com.vanilla.setting.NumberSetting;
import com.vanilla.util.Reflect;
import com.vanilla.util.RotationUtil;
import com.vanilla.util.TimerUtil;

import java.util.Comparator;
import java.util.List;

/**
 * Vape-style killaura. Picks the lowest-angle live hostile within reach each
 * tick, silently faces it via packet-only rotation, and swings on an attack
 * timer gated by the APS slider.
 *
 * The attack path uses the reflection into PlayerInteractEntityC2SPacket's
 * builder static — on current Mojmap builds that's Entity#attack indirectly,
 * on older Yarn it's the packet constructor. We try both routes.
 */
public final class Killaura extends Module implements ModuleManager.Tickable {

    private final NumberSetting  range    = add(new NumberSetting("range",    3.0, 2.0, 6.0, 0.1));
    private final NumberSetting  cps      = add(new NumberSetting("cps",      8.0, 1.0, 20.0, 0.5));
    private final NumberSetting  fov      = add(new NumberSetting("fov",      180.0, 30.0, 360.0, 10.0));
    private final ModeSetting    target   = add(new ModeSetting("target",    "closest", "closest", "lowestHp", "angle"));
    private final BooleanSetting players  = add(new BooleanSetting("players",  true));
    private final BooleanSetting mobs     = add(new BooleanSetting("mobs",     false));
    private final BooleanSetting silent   = add(new BooleanSetting("silent",   true));
    private final BooleanSetting wallCheck= add(new BooleanSetting("walls",    false));

    private final TimerUtil clock = new TimerUtil();

    public Killaura() {
        super("Killaura", Category.COMBAT, "Auto-swing on nearby hostiles");
    }

    @Override
    public void onTick() {
        Object player = MinecraftAccess.player();
        if (player == null) return;
        double[] ep = MinecraftAccess.playerPos();
        float[]  er = MinecraftAccess.playerRotation();

        Object chosen = pickTarget(player, ep, er);
        if (chosen == null) return;

        double[] tp = entityPos(chosen);
        float[] rot = RotationUtil.faceTarget(ep[0], ep[1] + 1.62, ep[2], tp[0], tp[1] + 1.0, tp[2]);
        if (silent.get()) {
            sendSilentRotation(rot[0], rot[1]);
        } else {
            setPlayerRotation(player, rot[0], rot[1]);
        }

        long gap = (long) (1000.0 / cps.asDouble());
        if (clock.hasPassed(gap)) {
            attack(chosen);
            swing();
            clock.reset();
        }
    }

    private Object pickTarget(Object self, double[] ep, float[] er) {
        List<Object> ents = MinecraftAccess.worldEntities();
        Object best = null;
        double bestScore = Double.MAX_VALUE;

        for (Object e : ents) {
            if (e == self) continue;
            if (!filterByType(e)) continue;
            if (!isAlive(e)) continue;

            double[] ep2 = entityPos(e);
            double d = RotationUtil.dist3(ep[0], ep[1], ep[2], ep2[0], ep2[1], ep2[2]);
            if (d > range.asDouble()) continue;

            float[] dirTo = RotationUtil.faceTarget(ep[0], ep[1]+1.62, ep[2], ep2[0], ep2[1]+1.0, ep2[2]);
            float ang = Math.abs(RotationUtil.wrap(dirTo[0] - er[0]));
            if (ang > fov.asDouble() / 2.0) continue;

            double score;
            switch (target.get()) {
                case "lowestHp" -> score = health(e);
                case "angle"    -> score = ang;
                default         -> score = d;
            }
            if (score < bestScore) { bestScore = score; best = e; }
        }
        return best;
    }

    private boolean filterByType(Object e) {
        String n = e.getClass().getSimpleName();
        if (n.contains("Player")) return players.get();
        // very loose: anything with "Entity" in it that isn't an item/xp
        if (n.contains("Item") || n.contains("Xp") || n.contains("Experience")) return false;
        return mobs.get();
    }

    private static boolean isAlive(Object e) {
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

    private static void setPlayerRotation(Object player, float yaw, float pitch) {
        try {
            player.getClass().getMethod("setYaw",   float.class).invoke(player, yaw);
            player.getClass().getMethod("setPitch", float.class).invoke(player, pitch);
        } catch (Throwable ignored) {}
    }

    private static void sendSilentRotation(float yaw, float pitch) {
        // Build and ship a PlayerMoveC2SPacket.LookAndOnGround with just the
        // rotation. Server-side everyone else sees us turn; our own render
        // stays put.
        try {
            Class<?> look = Class.forName("net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket$LookAndOnGround");
            Object pkt = look.getConstructor(float.class, float.class, boolean.class)
                              .newInstance(yaw, pitch, true);
            PacketHook.sendRaw(pkt);
        } catch (Throwable ignored) {
            // mojmap fallback
            try {
                Class<?> look = Class.forName("net.minecraft.network.protocol.game.ServerboundMovePlayerPacket$Rot");
                Object pkt = look.getConstructor(float.class, float.class, boolean.class)
                                  .newInstance(yaw, pitch, true);
                PacketHook.sendRaw(pkt);
            } catch (Throwable ignored2) {}
        }
    }

    private static void attack(Object target) {
        Object mc = MinecraftAccess.mc();
        if (mc == null || target == null) return;
        try {
            // MinecraftClient#doAttack / attackEntity — the name differs by
            // mapping. Try a small matrix.
            Reflect.call(mc, "doAttack", new Class[]{}, new Object[]{});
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

    @Override protected void onEnable()  { clock.reset(); }
    @Override protected void onDisable() {}
}
