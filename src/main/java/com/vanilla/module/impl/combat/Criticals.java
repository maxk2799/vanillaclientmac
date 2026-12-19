package com.vanilla.module.impl.combat;

import com.vanilla.Vanilla;
import com.vanilla.event.impl.PacketEvent;
import com.vanilla.hook.MinecraftAccess;
import com.vanilla.hook.PacketHook;
import com.vanilla.module.Category;
import com.vanilla.module.Module;
import com.vanilla.setting.ModeSetting;
import com.vanilla.util.Mapper;

import java.util.function.Consumer;

/**
 * Forces every outgoing attack to count as a critical hit. On vanilla a
 * player gets a crit when they are falling (fall motion != 0 and !onGround).
 * We shim that by sending a tiny no-op fall packet right before each hit.
 */
public final class Criticals extends Module {

    private final ModeSetting mode = add(new ModeSetting("mode", "packet", "packet", "mini-jump"));

    private final Consumer<PacketEvent> listener = e -> {
        if (e.direction != PacketEvent.Direction.OUTGOING) return;
        if (!Mapper.is(e.packet, Mapper.HIT_PACKET)) return;
        trigger();
    };

    public Criticals() { super("Criticals", Category.COMBAT, "Force every hit to crit"); }

    @Override protected void onEnable()  { Vanilla.EVENTS.subscribe(PacketEvent.class, listener); }
    @Override protected void onDisable() { Vanilla.EVENTS.unsubscribe(PacketEvent.class, listener); }

    private void trigger() {
        Object p = MinecraftAccess.player();
        if (p == null) return;
        double[] pos = MinecraftAccess.playerPos();
        try {
            if (mode.is("packet")) {
                send(pos[0], pos[1] + 0.0625, pos[2], false);
                send(pos[0], pos[1],           pos[2], false);
                send(pos[0], pos[1] + 1e-9,    pos[2], false);
            } else {
                p.getClass().getMethod("jump").invoke(p);
            }
        } catch (Throwable ignored) {}
    }

    private static void send(double x, double y, double z, boolean onGround) {
        try {
            Class<?> cls = Class.forName("net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket$PositionAndOnGround");
            Object pkt = cls.getConstructor(double.class, double.class, double.class, boolean.class)
                            .newInstance(x, y, z, onGround);
            PacketHook.sendRaw(pkt);
        } catch (Throwable ignored) {
            try {
                Class<?> cls = Class.forName("net.minecraft.network.protocol.game.ServerboundMovePlayerPacket$Pos");
                Object pkt = cls.getConstructor(double.class, double.class, double.class, boolean.class)
                                .newInstance(x, y, z, onGround);
                PacketHook.sendRaw(pkt);
            } catch (Throwable ignored2) {}
        }
    }
}
