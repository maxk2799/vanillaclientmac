package com.vanilla.module.impl.combat;

import com.vanilla.hook.PacketHook;

/**
 * Tiny glue that lets CPvP modules reuse Killaura's silent-rotation packet
 * path without pulling the full Killaura class as a dependency.
 */
public final class KillauraBridge {
    public static void sendRot(float yaw, float pitch) {
        try {
            Class<?> look = Class.forName("net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket$LookAndOnGround");
            Object pkt = look.getConstructor(float.class, float.class, boolean.class)
                              .newInstance(yaw, pitch, true);
            PacketHook.sendRaw(pkt);
        } catch (Throwable ignored) {
            try {
                Class<?> look = Class.forName("net.minecraft.network.protocol.game.ServerboundMovePlayerPacket$Rot");
                Object pkt = look.getConstructor(float.class, float.class, boolean.class)
                                  .newInstance(yaw, pitch, true);
                PacketHook.sendRaw(pkt);
            } catch (Throwable ignored2) {}
        }
    }
}
