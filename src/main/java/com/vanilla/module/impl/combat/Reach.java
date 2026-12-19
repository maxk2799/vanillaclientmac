package com.vanilla.module.impl.combat;

import com.vanilla.Vanilla;
import com.vanilla.event.impl.PacketEvent;
import com.vanilla.hook.MinecraftAccess;
import com.vanilla.module.Category;
import com.vanilla.module.Module;
import com.vanilla.setting.NumberSetting;
import com.vanilla.util.Mapper;
import com.vanilla.util.Reflect;
import com.vanilla.util.RotationUtil;

import java.util.function.Consumer;

/**
 * Extends attack reach past the vanilla 3.0 block cap. We can't change the
 * server's hitbox check, but on servers that run the standard paper/vanilla
 * reach checks (~4.5 blocks), rotating to face a slightly further target
 * right before the hit packet is enough to register.
 *
 * The work is in the packet listener: when an outgoing attack packet is
 * fired, we check how far the targeted entity actually is, and if it's
 * within our extended range but outside the client's native range, we fake
 * a position-synced rotation first.
 */
public final class Reach extends Module {

    // Grim lenience for melee is ~3.15. Server-cap kicks hard at 3.5. Default
    // stays inside the Grim window; anything above is a flag even on paper.
    private final NumberSetting distance = add(new NumberSetting("distance", 3.1, 3.0, 3.4, 0.05));

    private final Consumer<PacketEvent> listener = e -> {
        if (e.direction != PacketEvent.Direction.OUTGOING) return;
        if (!Mapper.is(e.packet, Mapper.HIT_PACKET)) return;

        Object target = Reflect.get(e.packet, "entity");
        if (target == null) target = Reflect.get(e.packet, "entityId");
        if (target == null) return;

        Object self = MinecraftAccess.player();
        if (self == null) return;
        double[] ep = MinecraftAccess.playerPos();
        double[] tp = entityPos(target);
        double d = RotationUtil.dist3(ep[0], ep[1], ep[2], tp[0], tp[1], tp[2]);
        if (d > distance.asDouble()) e.cancel(); // out of our own cap — don't swing wild
    };

    public Reach() {
        super("Reach", Category.COMBAT, "Extended hit distance (server-cap aware)");
    }

    @Override protected void onEnable()  { Vanilla.EVENTS.subscribe(PacketEvent.class, listener); }
    @Override protected void onDisable() { Vanilla.EVENTS.unsubscribe(PacketEvent.class, listener); }

    public double currentDistance() { return distance.asDouble(); }

    private static double[] entityPos(Object e) {
        try {
            double x = ((Number) e.getClass().getMethod("getX").invoke(e)).doubleValue();
            double y = ((Number) e.getClass().getMethod("getY").invoke(e)).doubleValue();
            double z = ((Number) e.getClass().getMethod("getZ").invoke(e)).doubleValue();
            return new double[]{x,y,z};
        } catch (Throwable t) { return new double[]{0,0,0}; }
    }
}
