package com.vanilla;

import com.vanilla.auth.KeySystem;
import com.vanilla.event.EventBus;
import com.vanilla.event.impl.RenderEvent;
import com.vanilla.event.impl.UpdateEvent;
import com.vanilla.gui.ClickGUI;
import com.vanilla.hook.MinecraftAccess;
import com.vanilla.hook.PacketHook;
import com.vanilla.module.ModuleManager;

/**
 * Root client singleton. Everything lives behind this — module manager, event
 * bus, mc access. ASM-patched methods call into the static hook methods here
 * so the deeper classes stay loosely coupled.
 */
public final class Vanilla {

    public static final String NAME    = "Vanilla";
    public static final String VERSION = "1.0.0";
    public static final String TARGET_MC = "26.4 (Deep Freeze)";

    public static final EventBus      EVENTS    = new EventBus();
    public static final ModuleManager MODULES   = new ModuleManager();
    public static final ClickGUI      GUI       = new ClickGUI();
    public static final KeySystem     KEYSYSTEM = new KeySystem();

    private static volatile boolean booted = false;
    private static volatile boolean alive  = true;

    private Vanilla() {}

    public static void boot() {
        if (booted) return;
        booted = true;
        com.vanilla.loader.Log.init();
        com.vanilla.loader.Log.info(NAME + " " + VERSION + " booting (target " + TARGET_MC + ")");
        try {
            MinecraftAccess.awaitReady(15_000L);
            // Native injection can land during Minecraft's bootstrap. Do not
            // retransform or touch game classes until the client has finished
            // loading its resources; doing it early can trigger re-entrant
            // class loading (ClassCircularityError / duplicate class definitions).
            if (!MinecraftAccess.awaitGameReady(120_000L)) {
                com.vanilla.loader.Log.warn("Minecraft did not finish loading; deferring hooks");
                return;
            }
            MODULES.initialise();
            PacketHook.installChannelInterceptor();
            GUI.initialise();
            KEYSYSTEM.loadQuiet();
            // Retransform MC classes that are already loaded by the time we
            // attached. The transformer only auto-fires on class loading,
            // and MC's Keyboard / MinecraftClient / renderer / connection
            // are loaded long before a pid-scan attach reaches us.
            retransformAlreadyLoaded();
            com.vanilla.loader.Log.info("boot complete, modules=" + MODULES.all().size());
            com.vanilla.gui.Overlay.flash("VANILLA HOOKED",
                    MODULES.all().size() + " modules loaded — Right Shift for menu", 4000);
            com.vanilla.gui.Hud.start();
        } catch (Throwable t) {
            com.vanilla.loader.Log.error("boot failed", t);
            com.vanilla.gui.Overlay.flash("VANILLA — BOOT ERROR",
                    t.getClass().getSimpleName() + ": " + t.getMessage(), 8000);
        }
    }

    private static void retransformAlreadyLoaded() {
        try {
            java.lang.instrument.Instrumentation inst = com.vanilla.agent.VanillaAgent.INSTRUMENTATION;
            if (inst == null) return;
            // Hand the transformer EVERY loaded class except known-safe
            // package prefixes. The transformer's shape heuristics decide
            // per-class; narrow name filters were missing obfuscated builds.
            java.util.List<Class<?>> targets = new java.util.ArrayList<>();
            for (Class<?> c : inst.getAllLoadedClasses()) {
                String n = c.getName();
                if (n.startsWith("java.") || n.startsWith("jdk.")
                        || n.startsWith("sun.")  || n.startsWith("com.sun.")
                        || n.startsWith("com.vanilla.")
                        || n.startsWith("io.netty.") || n.startsWith("org.lwjgl.")
                        || n.startsWith("com.mojang.") || n.startsWith("org.objectweb.asm")
                        || n.startsWith("javax.") || n.startsWith("org.slf4j")
                        || n.startsWith("org.apache.")
                        || c.isArray() || c.isPrimitive() || c.isSynthetic()) continue;
                if (inst.isModifiableClass(c)) targets.add(c);
            }
            if (targets.isEmpty()) return;
            com.vanilla.loader.Log.info("retransforming " + targets.size() + " already-loaded classes...");
            // Log the first 60 net.minecraft.* class names we see so we can
            // inspect what Mojmap is actually using at runtime.
            int shown = 0;
            StringBuilder mcNames = new StringBuilder("minecraft classes seen (first 60):");
            for (Class<?> c : targets) {
                if (!c.getName().startsWith("net.minecraft.")) continue;
                mcNames.append("\n  ").append(c.getName());
                if (++shown >= 60) break;
            }
            if (shown > 0) com.vanilla.loader.Log.info(mcNames.toString());
            // batch the call — some JDKs OOM or stall on too-many-at-once
            int BATCH = 400;
            for (int i = 0; i < targets.size(); i += BATCH) {
                int end = Math.min(i + BATCH, targets.size());
                inst.retransformClasses(targets.subList(i, end).toArray(new Class[0]));
            }
            com.vanilla.loader.Log.info(String.format(
                "transform summary: tick=%d, netty_read=%d, netty_send=%d, render=%d, key=%d",
                com.vanilla.agent.Transformer.TICK_HITS,
                com.vanilla.agent.Transformer.NETTY_READ_HITS,
                com.vanilla.agent.Transformer.NETTY_SEND_HITS,
                com.vanilla.agent.Transformer.RENDER_HITS,
                com.vanilla.agent.Transformer.KEY_HITS));
        } catch (Throwable t) {
            com.vanilla.loader.Log.error("retransform failed", t);
        }
    }

    public static int tickCount;

    public static void onClientTick() {
        if (!alive) return;
        try {
            tickCount++;
            if (tickCount == 1 || tickCount % 500 == 0) {
                com.vanilla.loader.Log.info("tick #" + tickCount + " (hook alive)");
            }
            if ((tickCount & 0xFF) == 0) com.vanilla.auth.Watchdog.heartbeat();
            EVENTS.post(UpdateEvent.PRE);
            MODULES.tick();
            EVENTS.post(UpdateEvent.POST);
        } catch (Throwable t) {
            System.err.println("[vanilla] tick err: " + t);
        }
    }

    public static int renderCount;

    public static void onRender() {
        if (!alive) return;
        try {
            renderCount++;
            if (renderCount == 1) com.vanilla.loader.Log.info("render hook alive");
            EVENTS.post(RenderEvent.INSTANCE);
            GUI.render();
        } catch (Throwable ignored) {
            // render path swallows — crashing the render loop crashes MC
        }
    }

    public static boolean isAlive() { return alive; }

    /**
     * Called by the Kill module. Flips the global alive flag, unregisters all
     * modules, wipes the netty handlers, then asks the transformer to revert
     * patched classes to their originals via Instrumentation.retransform.
     */
    public static void die() {
        alive = false;
        try {
            MODULES.disableAll();
            PacketHook.uninstall();
            GUI.dispose();
            com.vanilla.agent.Revert.revertAll();
            System.out.println("[vanilla] killed. nothing left behind.");
        } catch (Throwable t) {
            System.err.println("[vanilla] die err: " + t);
        }
    }
}
