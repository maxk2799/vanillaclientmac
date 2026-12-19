package com.vanilla.module.impl.mace;

import com.vanilla.hook.MinecraftAccess;
import com.vanilla.hook.PacketHook;
import com.vanilla.module.Category;
import com.vanilla.module.Module;
import com.vanilla.module.ModuleManager;
import com.vanilla.setting.BooleanSetting;
import com.vanilla.setting.NumberSetting;
import com.vanilla.util.Reflect;
import com.vanilla.util.TimerUtil;

/**
 * Mace fall-damage chaining. The mace deals exponential damage with fall
 * distance (base + ceil(fallDistance * 2) for first 3 blocks, +0.5*n after),
 * and Wind Burst I–III resets fall distance on hit. This module buffers a
 * heavy fall by:
 *   1. Holding spacebar + wind-burst-launched jumps for altitude.
 *   2. Right at the hit, reporting a large fall distance via inflated
 *      PlayerMoveC2SPacket.Pos packets (server trusts the client's
 *      onGround + delta-y so far).
 *
 * Mojang clamped some of this across 1.21.4+ but the client still drives
 * the damage calc for mace hits, so spoofing the position pre-hit still
 * yields extra damage on servers that don't compute fall independently.
 */
public final class MaceBoost extends Module implements ModuleManager.Tickable {

    private final NumberSetting  spoofBlocks = add(new NumberSetting("spoofBlocks", 8.0, 1.0, 64.0, 1.0));
    private final BooleanSetting autoJump    = add(new BooleanSetting("autoJump",    true));

    private final TimerUtil tick = new TimerUtil();

    public MaceBoost() { super("MaceBoost", Category.MACE, "Boost mace fall damage via position spoof"); }

    @Override
    public void onTick() {
        if (!tick.hasPassed(45)) return;
        tick.reset();

        Object p = MinecraftAccess.player();
        if (p == null) return;
        double[] pos = MinecraftAccess.playerPos();

        if (autoJump.get()) {
            Object onGround = Reflect.callAny(p, "isOnGround");
            if (onGround instanceof Boolean b && b) {
                try { p.getClass().getMethod("jump").invoke(p); } catch (Throwable ignored) {}
            }
        }

        // Fake a tall fall: send a run of positions dropping N blocks in one
        // tick with onGround=false so fall distance accumulates server-side,
        // then land on the real pos. Many servers patch this; worth a try.
        try {
            Class<?> cls = Class.forName("net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket$PositionAndOnGround");
            double drop = spoofBlocks.asDouble();
            PacketHook.sendRaw(cls.getConstructor(double.class, double.class, double.class, boolean.class)
                    .newInstance(pos[0], pos[1] + drop, pos[2], false));
            PacketHook.sendRaw(cls.getConstructor(double.class, double.class, double.class, boolean.class)
                    .newInstance(pos[0], pos[1], pos[2], true));
        } catch (Throwable ignored) {}
    }
}
