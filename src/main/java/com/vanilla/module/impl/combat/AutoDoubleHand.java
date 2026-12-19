package com.vanilla.module.impl.combat;

import com.vanilla.Vanilla;
import com.vanilla.event.impl.PacketEvent;
import com.vanilla.hook.MinecraftAccess;
import com.vanilla.module.Category;
import com.vanilla.module.Module;
import com.vanilla.module.ModuleManager;
import com.vanilla.setting.BooleanSetting;
import com.vanilla.setting.ModeSetting;
import com.vanilla.setting.NumberSetting;
import com.vanilla.util.Mapper;
import com.vanilla.util.Reflect;

import java.util.function.Consumer;

/**
 * AutoDoubleHand — rapid swap of the selected hotbar item into the off-hand
 * right after a hit. Used for mace+shield, mace+totem, mace+pearl etc. —
 * lets a single hit chain two item effects within a tick window.
 *
 * Swap uses SlotActionType.SWAP (hotkey = off-hand slot 40) — this is the
 * same packet the vanilla key-bind "Swap item with offhand" produces, so
 * it carries no custom fingerprint. Rate-limited to avoid the "many
 * container clicks per tick" flag.
 */
public final class AutoDoubleHand extends Module {

    private final ModeSetting    mode   = add(new ModeSetting("trigger", "onHit", "onHit", "onDetap", "always"));
    private final NumberSetting  cooldownMs = add(new NumberSetting("cooldownMs", 120.0, 60.0, 500.0, 10.0)
                                                 .warnAbove(0.0, "below 60ms is flagged by Vulcan").warn(v -> v < 60 ? "below 60ms is flagged" : null));
    private final BooleanSetting legit  = add(new BooleanSetting("legitMode", true)
                                              .warnWhen(false, "faster swaps = detectable click-flood"));

    private volatile long lastSwap = 0L;

    private final Consumer<PacketEvent> listener = e -> {
        if (e.direction != PacketEvent.Direction.OUTGOING) return;
        if (!Mapper.is(e.packet, Mapper.HIT_PACKET)) return;
        if (!mode.is("onHit")) return;
        swapNow();
    };

    public AutoDoubleHand() { super("AutoDoubleHand", Category.COMBAT, "Mainhand ↔ offhand swap on trigger"); }

    @Override protected void onEnable()  { Vanilla.EVENTS.subscribe(PacketEvent.class, listener); }
    @Override protected void onDisable() { Vanilla.EVENTS.unsubscribe(PacketEvent.class, listener); }

    public void swapNow() {
        long gap = (long) (legit.get() ? Math.max(120, cooldownMs.asDouble()) : cooldownMs.asDouble());
        if (System.currentTimeMillis() - lastSwap < gap) return;

        Object player = MinecraftAccess.player();
        if (player == null) return;
        Object inv = Reflect.get(player, "inventory");
        if (inv == null) return;
        Object selected = Reflect.callAny(inv, "getSelectedSlot", "selectedSlot");
        int slot = selected instanceof Number n ? n.intValue() : 0;

        Object mc = MinecraftAccess.mc();
        Object im = Reflect.get(mc, "interactionManager");
        Object handler = Reflect.get(player, "currentScreenHandler");
        if (im == null || handler == null) return;
        try {
            int syncId = ((Number) Reflect.callAny(handler, "getSyncId", "syncId")).intValue();
            Class<?> slotActionType = Class.forName("net.minecraft.screen.slot.SlotActionType");
            Object swap = slotActionType.getField("SWAP").get(null);
            Reflect.call(im, "clickSlot",
                    new Class[]{ int.class, int.class, int.class, slotActionType, player.getClass() },
                    syncId, slot, 40, swap, player);
            lastSwap = System.currentTimeMillis();
        } catch (Throwable ignored) {}
    }
}
