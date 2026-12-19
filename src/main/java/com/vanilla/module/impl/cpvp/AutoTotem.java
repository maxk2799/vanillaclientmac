package com.vanilla.module.impl.cpvp;

import com.vanilla.hook.MinecraftAccess;
import com.vanilla.module.Category;
import com.vanilla.module.Module;
import com.vanilla.module.ModuleManager;
import com.vanilla.setting.BooleanSetting;
import com.vanilla.setting.ModeSetting;
import com.vanilla.setting.NumberSetting;
import com.vanilla.util.Reflect;
import com.vanilla.util.TimerUtil;

import java.util.List;

/**
 * AutoTotem — keeps a Totem of Undying in the off-hand. Upgraded over the
 * old version:
 *   - mode: swap (standard SlotActionType.SWAP) or pickup (two clicks)
 *   - interval: how often we check, legit default ~200ms, flagged below 80ms
 *   - healthTrigger: only swap when health drops below a threshold (so
 *     observers don't see you pop an empty totem over and over)
 *   - legitMode: forces interval ≥200ms and healthTrigger on
 */
public final class AutoTotem extends Module implements ModuleManager.Tickable {

    private final ModeSetting    mode           = add(new ModeSetting("mode", "swap", "swap", "pickup"));
    private final NumberSetting  intervalMs     = add(new NumberSetting("intervalMs", 200.0, 50.0, 1000.0, 10.0)
                                                    .warn(v -> v < 80 ? "below 80ms = inventory-spam flag" : null));
    private final BooleanSetting healthTrigger  = add(new BooleanSetting("healthTrigger", true));
    private final NumberSetting  healthThreshold= add(new NumberSetting("healthThreshold", 10.0, 1.0, 20.0, 0.5));
    private final BooleanSetting legit          = add(new BooleanSetting("legitMode", true)
                                                     .warnWhen(false, "may spam slot-click packets"));

    private final TimerUtil clock = new TimerUtil();

    public AutoTotem() { super("AutoTotem", Category.CPVP, "Keep a totem in offhand"); }

    @Override
    public void onTick() {
        long interval = (long) (legit.get() ? Math.max(200, intervalMs.asDouble()) : intervalMs.asDouble());
        if (!clock.hasPassed(interval)) return;
        Object player = MinecraftAccess.player();
        if (player == null) return;

        if (healthTrigger.get() || legit.get()) {
            Object hp = Reflect.callAny(player, "getHealth");
            if (hp instanceof Number n && n.floatValue() > healthThreshold.asDouble()) return;
        }

        if (hasTotemInOffhand(player)) { clock.reset(); return; }
        int slot = findTotemSlot(player);
        if (slot < 0) return;

        if (mode.is("swap")) swapSlot(player, slot, 40);
        else                 pickupMove(player, slot);
        clock.reset();
    }

    private static boolean hasTotemInOffhand(Object player) {
        try {
            Object inv = Reflect.get(player, "inventory");
            List<?> off = (List<?>) Reflect.get(inv, "offHand");
            if (off == null || off.isEmpty()) return false;
            Object stack = off.get(0);
            Object item = Reflect.callAny(stack, "getItem");
            return item != null && item.toString().toLowerCase().contains("totem");
        } catch (Throwable t) { return false; }
    }

    private static int findTotemSlot(Object player) {
        try {
            Object inv = Reflect.get(player, "inventory");
            List<?> main = (List<?>) Reflect.get(inv, "main");
            for (int i = 0; i < main.size(); i++) {
                Object s = main.get(i);
                Object it = Reflect.callAny(s, "getItem");
                if (it != null && it.toString().toLowerCase().contains("totem")) return i;
            }
        } catch (Throwable ignored) {}
        return -1;
    }

    private static void swapSlot(Object player, int from, int to) {
        try {
            Object mc = MinecraftAccess.mc();
            Object im = Reflect.get(mc, "interactionManager");
            Object handler = Reflect.get(player, "currentScreenHandler");
            if (im == null || handler == null) return;
            int syncId = ((Number) Reflect.callAny(handler, "getSyncId", "syncId")).intValue();
            Class<?> slotActionType = Class.forName("net.minecraft.screen.slot.SlotActionType");
            Object swap = slotActionType.getField("SWAP").get(null);
            Reflect.call(im, "clickSlot",
                    new Class[]{ int.class, int.class, int.class, slotActionType, player.getClass() },
                    syncId, from, to, swap, player);
        } catch (Throwable ignored) {}
    }

    private static void pickupMove(Object player, int fromSlot) {
        try {
            Object mc = MinecraftAccess.mc();
            Object im = Reflect.get(mc, "interactionManager");
            Object handler = Reflect.get(player, "currentScreenHandler");
            if (im == null || handler == null) return;
            int syncId = ((Number) Reflect.callAny(handler, "getSyncId", "syncId")).intValue();
            Class<?> slotActionType = Class.forName("net.minecraft.screen.slot.SlotActionType");
            Object pickup = slotActionType.getField("PICKUP").get(null);
            // pick up totem from main inventory, put down in offhand (slot 45 varies — use SWAP as fallback)
            Reflect.call(im, "clickSlot",
                    new Class[]{ int.class, int.class, int.class, slotActionType, player.getClass() },
                    syncId, fromSlot, 0, pickup, player);
            Reflect.call(im, "clickSlot",
                    new Class[]{ int.class, int.class, int.class, slotActionType, player.getClass() },
                    syncId, 45, 0, pickup, player);
        } catch (Throwable ignored) {}
    }
}
