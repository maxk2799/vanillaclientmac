package com.vanilla;

import com.vanilla.event.EventBus;
import com.vanilla.event.impl.RenderEvent;
import com.vanilla.event.impl.UpdateEvent;
import com.vanilla.gui.ClickGUI;
import com.vanilla.hook.MinecraftAccess;
import com.vanilla.hook.PacketHook;
import com.vanilla.module.ModuleManager;

/**
 * Root client singleton. Everything lives behind this.
 */
public final class Vanilla {

    public static final String NAME    = "Vanilla";
    public static final String VERSION = "1.0.1";
    public static final String TARGET_MC = "26.4 (Deep Freeze)";

    public static final EventBus      EVENTS    = new EventBus();
    public static final ModuleManager MODULES   = new ModuleManager();
    public static final ClickGUI      GUI       = new ClickGUI();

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
            if (!MinecraftAccess.awaitGameReady(120_000L)) {
                com.vanilla.loader.Log.warn("Minecraft did not finish loading; deferring hooks");
                return;
            }
            MODULES.initialise();
            PacketHook.installChannelInterceptor();
            GUI.initialise();
            
            // Retransform already loaded classes
            retransformAlreadyLoaded();
            
            com.vanilla.loader.Log.info("boot complete, modules=" + MODULES.all().size());
            
            // Show overlay notification
            com.vanilla.gui.Overlay.flash("VANILLA INJECTED",
                    MODULES.all().size() + " modules loaded • Right Shift for menu", 5000);
            
            // Start HUD
            com.vanilla.gui.Hud.start();
            
            com.vanilla.loader.Log.info("Vanilla injected successfully!");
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
        }
    }

    public static boolean isAlive() { return alive; }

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
