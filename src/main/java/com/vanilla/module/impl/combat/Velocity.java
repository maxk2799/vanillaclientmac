package com.vanilla.module.impl.combat;

import com.vanilla.Vanilla;
import com.vanilla.event.impl.PacketEvent;
import com.vanilla.module.Category;
import com.vanilla.module.Module;
import com.vanilla.setting.NumberSetting;
import com.vanilla.util.Mapper;
import com.vanilla.util.Reflect;

import java.util.function.Consumer;

/**
 * Knockback tweak. We catch the server's velocity packet and either cancel
 * it outright or scale it down. Vanilla's velocity packet carries the
 * knockback impulse for the hit we just took.
 */
public final class Velocity extends Module {

    private final NumberSetting horizontal = add(new NumberSetting("horizontal", 0.0, 0.0, 100.0, 1.0));
    private final NumberSetting vertical   = add(new NumberSetting("vertical",   0.0, 0.0, 100.0, 1.0));

    private final Consumer<PacketEvent> listener = e -> {
        if (e.direction != PacketEvent.Direction.INCOMING) return;
        if (!Mapper.is(e.packet, Mapper.VELOCITY_PACKET)) return;

        if (horizontal.asDouble() == 0.0 && vertical.asDouble() == 0.0) {
            e.cancel();
            return;
        }
        scaleFields(e.packet, horizontal.asDouble() / 100.0, vertical.asDouble() / 100.0);
    };

    public Velocity() { super("Velocity", Category.COMBAT, "Cancel or scale incoming knockback"); }

    @Override protected void onEnable()  { Vanilla.EVENTS.subscribe(PacketEvent.class, listener); }
    @Override protected void onDisable() { Vanilla.EVENTS.unsubscribe(PacketEvent.class, listener); }

    private static void scaleFields(Object pkt, double h, double v) {
        // EntityVelocityUpdateS2CPacket stores int velocityX/Y/Z in units of
        // 1/8000 blocks per tick. We scale those three fields.
        try {
            for (var f : pkt.getClass().getDeclaredFields()) {
                f.setAccessible(true);
                if (!f.getType().equals(int.class)) continue;
                String n = f.getName().toLowerCase();
                if (n.contains("velocityy") || n.endsWith("y")) f.setInt(pkt, (int)(f.getInt(pkt) * v));
                else if (n.contains("velocity"))                f.setInt(pkt, (int)(f.getInt(pkt) * h));
            }
        } catch (Throwable ignored) {}
    }
}
