package com.vanilla.module.impl.combat;

import com.vanilla.Vanilla;
import com.vanilla.event.impl.PacketEvent;
import com.vanilla.module.Category;
import com.vanilla.module.Module;
import com.vanilla.util.Mapper;

import java.util.function.Consumer;

/**
 * Harder version of Velocity — never lets a velocity packet through at all.
 * Useful for crystal / mace fights where the knockback matters more than the
 * hit tracking.
 */
public final class AntiKnockback extends Module {

    private final Consumer<PacketEvent> listener = e -> {
        if (e.direction == PacketEvent.Direction.INCOMING && Mapper.is(e.packet, Mapper.VELOCITY_PACKET)) {
            e.cancel();
        }
    };

    public AntiKnockback() { super("AntiKnockback", Category.COMBAT, "Drop all knockback packets"); }

    @Override protected void onEnable()  { Vanilla.EVENTS.subscribe(PacketEvent.class, listener); }
    @Override protected void onDisable() { Vanilla.EVENTS.unsubscribe(PacketEvent.class, listener); }
}
