package com.vanilla.module.impl.combat;

import com.vanilla.Vanilla;
import com.vanilla.event.impl.PacketEvent;
import com.vanilla.hook.MinecraftAccess;
import com.vanilla.hook.PacketHook;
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
 * AutoDetap — W-tap after every melee hit to break sprint and maximise
 * knockback on the next swing.
 *
 * Vanilla sprint knockback has a reduction factor applied when the attacker
 * is sprinting. Releasing sprint for a single tick around the hit swaps
 * that factor out, so the enemy flies further — the classic "W-tap".
 *
 * Presets swap the tap timing + packet choice to bypass common anti-cheats:
 *   legit      — 100ms hold release, both START/STOP sprint packets, one
 *                tick of input release. Looks exactly like a human tap.
 *   grim       — 40ms, STOP packet only, no re-START (grim trusts the
 *                client's sprint flag without a round-trip re-confirm)
 *   vulcan     — 20ms packet-only, no input touch, no setSprinting change.
 *                Keeps client-side sprint visually, just drops the server flag.
 *   aggressive — 0ms, every hit, no gaps. Flagged everywhere; here for
 *                servers with no anti-cheat.
 */
public final class AutoDetap extends Module {

    private final ModeSetting    preset = add(new ModeSetting("preset", "legit",
                                             "legit", "grim", "vulcan", "aggressive")
                                            .warnModes("flagged by Matrix / Vulcan >=4.0", "aggressive"));
    private final BooleanSetting legit  = add(new BooleanSetting("legitMode", true)
                                             .warnWhen(false, "unlocks preset tuning — may be detectable"));

    private final NumberSetting  tapMs  = add(new NumberSetting("tapMs", 100.0, 0.0, 300.0, 5.0)
                                             .warn(v -> v < 40 ? "below 40ms = instant-detap, flagged by Vulcan" : null));

    private final Consumer<PacketEvent> listener = e -> {
        if (e.direction != PacketEvent.Direction.OUTGOING) return;
        if (!Mapper.is(e.packet, Mapper.HIT_PACKET)) return;
        new Thread(this::fire, "vanilla-detap").start();
    };

    public AutoDetap() { super("AutoDetap", Category.COMBAT, "W-tap after hits for max knockback"); }

    @Override protected void onEnable()  { Vanilla.EVENTS.subscribe(PacketEvent.class, listener); }
    @Override protected void onDisable() { Vanilla.EVENTS.unsubscribe(PacketEvent.class, listener); }

    private void fire() {
        String p = preset.get();
        long gap;
        boolean sendStop, sendStart, releaseInput, touchClientFlag;
        switch (p) {
            case "grim" -> {
                gap = Math.max(40, (long) tapMs.asDouble());
                sendStop = true; sendStart = false;
                releaseInput = false; touchClientFlag = true;
            }
            case "vulcan" -> {
                gap = Math.max(20, (long) tapMs.asDouble());
                sendStop = true; sendStart = true;
                releaseInput = false; touchClientFlag = false;
            }
            case "aggressive" -> {
                gap = 0;
                sendStop = true; sendStart = true;
                releaseInput = false; touchClientFlag = false;
            }
            default -> { // legit
                gap = Math.max(80, (long) tapMs.asDouble());
                sendStop = true; sendStart = true;
                releaseInput = true; touchClientFlag = true;
            }
        }
        if (legit.get()) { // force the strong defaults regardless of preset mutation
            sendStop = true; sendStart = true; releaseInput = true; touchClientFlag = true;
            gap = Math.max(80, gap);
        }

        try {
            sendSprintPacket(false);
            if (touchClientFlag) setPlayerSprint(false);
            if (releaseInput) clearForwardInput();

            if (gap > 0) Thread.sleep(gap);

            if (sendStart) sendSprintPacket(true);
            if (touchClientFlag) setPlayerSprint(true);
        } catch (InterruptedException ignored) {}
    }

    private static void sendSprintPacket(boolean start) {
        try {
            Class<?> cls   = Class.forName("net.minecraft.network.packet.c2s.play.ClientCommandC2SPacket");
            Class<?> modeC = Class.forName("net.minecraft.network.packet.c2s.play.ClientCommandC2SPacket$Mode");
            Object[] consts = modeC.getEnumConstants();
            Object mode = null;
            for (Object c : consts) {
                String n = c.toString().toUpperCase();
                if (start && n.contains("START_SPRINT")) { mode = c; break; }
                if (!start && n.contains("STOP_SPRINT")) { mode = c; break; }
            }
            if (mode == null) return;
            Object player = MinecraftAccess.player();
            Object pkt = cls.getConstructor(Class.forName("net.minecraft.entity.Entity"), modeC)
                            .newInstance(player, mode);
            PacketHook.sendRaw(pkt);
        } catch (Throwable ignored) {}
    }

    private static void setPlayerSprint(boolean v) {
        Object p = MinecraftAccess.player();
        if (p == null) return;
        try { p.getClass().getMethod("setSprinting", boolean.class).invoke(p, v); }
        catch (Throwable ignored) {}
    }

    private static void clearForwardInput() {
        Object p = MinecraftAccess.player();
        if (p == null) return;
        Object input = Reflect.get(p, "input");
        if (input == null) return;
        try {
            var f = input.getClass().getField("pressingForward");
            f.setAccessible(true);
            f.setBoolean(input, false);
        } catch (Throwable ignored) {}
    }
}
