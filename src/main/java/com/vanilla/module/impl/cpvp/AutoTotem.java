package com.vanilla.module.impl.cpvp;

import com.vanilla.hook.MinecraftAccess;
import com.vanilla.module.Category;
import com.vanilla.module.Module;
import com.vanilla.module.ModuleManager;
import com.vanilla.util.Reflect;

/**
 * Keeps a Totem of Undying in the off-hand slot by swapping one in from the
 * main inventory whenever the slot is empty / consumed. Uses the vanilla
 * clickSlot flow — real inventory packets, not a client-only move.
 */
public final class AutoTotem extends Module implements ModuleManager.Tickable {

    public AutoTotem() { super("AutoTotem", Category.CPVP, "Keep totem in offhand"); }

    @Override
    public void onTick() {
        Object p = MinecraftAccess.player();
        if (p == null) return;
        Object inv = Reflect.get(p, "inventory");
        if (inv == null) return;
        Object offhand = Reflect.get(inv, "offHand"); // List<ItemStack>
        try {
            java.util.List<?> list = (java.util.List<?>) offhand;
            if (list == null || list.isEmpty()) return;
            Object stack = list.get(0);
            Object item  = Reflect.callAny(stack, "getItem");
            if (item != null && item.toString().toLowerCase().contains("totem")) return;

            int slot = findTotem(inv);
            if (slot < 0) return;
            clickSlot(p, slot, 40); // 40 = off-hand slot id on vanilla containers
        } catch (Throwable ignored) {}
    }

    private static int findTotem(Object inv) {
        try {
            Object mainList = Reflect.get(inv, "main");
            java.util.List<?> main = (java.util.List<?>) mainList;
            for (int i = 0; i < main.size(); i++) {
                Object s = main.get(i);
                Object it = Reflect.callAny(s, "getItem");
                if (it != null && it.toString().toLowerCase().contains("totem")) return i;
            }
        } catch (Throwable ignored) {}
        return -1;
    }

    private static void clickSlot(Object player, int from, int to) {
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
}
