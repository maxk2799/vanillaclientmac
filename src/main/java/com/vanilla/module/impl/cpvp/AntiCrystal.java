package com.vanilla.module.impl.cpvp;

import com.vanilla.Vanilla;
import com.vanilla.event.impl.PacketEvent;
import com.vanilla.hook.MinecraftAccess;
import com.vanilla.hook.PacketHook;
import com.vanilla.module.Category;
import com.vanilla.module.Module;
import com.vanilla.util.Reflect;
import com.vanilla.util.RotationUtil;

import java.util.List;
import java.util.function.Consumer;

/**
 * Pre-emptively breaks any crystal that spawns within a danger radius of us.
 * Listens for entity-spawn packets, filters to end crystals, and fires an
 * attack as soon as the entity is ready.
 */
public final class AntiCrystal extends Module {

    private final Consumer<PacketEvent> listener = e -> {
        if (e.direction != PacketEvent.Direction.INCOMING) return;
        String n = e.packet.getClass().getSimpleName();
        if (!n.contains("EntitySpawn") && !n.contains("EntitySpawnS2CPacket")) return;

        // Not all spawn packets are crystals; we react on the next tick when
        // the entity is already in the world and classifiable.
        new Thread(this::sweep, "vanilla-anticrystal").start();
    };

    public AntiCrystal() { super("AntiCrystal", Category.CPVP, "Insta-break nearby end crystals"); }

    @Override protected void onEnable()  { Vanilla.EVENTS.subscribe(PacketEvent.class, listener); }
    @Override protected void onDisable() { Vanilla.EVENTS.unsubscribe(PacketEvent.class, listener); }

    private void sweep() {
        try { Thread.sleep(25); } catch (InterruptedException ignored) {}
        Object self = MinecraftAccess.player();
        if (self == null) return;
        double[] sp = MinecraftAccess.playerPos();
        List<Object> ents = MinecraftAccess.worldEntities();
        for (Object en : ents) {
            if (!en.getClass().getSimpleName().contains("EndCrystal")) continue;
            double[] ep = entityPos(en);
            if (RotationUtil.dist3(sp[0], sp[1], sp[2], ep[0], ep[1], ep[2]) > 5.0) continue;

            Object mc = MinecraftAccess.mc();
            Object im = Reflect.get(mc, "interactionManager");
            if (im != null) Reflect.call(im, "attackEntity",
                    new Class[]{ self.getClass(), en.getClass() }, self, en);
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
