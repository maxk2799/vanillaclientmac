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
            MODULES.initialise();
            PacketHook.installChannelInterceptor();
            GUI.initialise();
            KEYSYSTEM.loadQuiet();
            com.vanilla.loader.Log.info("boot complete, modules=" + MODULES.all().size());
            // in-MC popup so you *know* the agent is live
            com.vanilla.gui.Overlay.flash("VANILLA HOOKED",
                    MODULES.all().size() + " modules loaded — Right Shift for menu", 4000);
        } catch (Throwable t) {
            com.vanilla.loader.Log.error("boot failed", t);
            com.vanilla.gui.Overlay.flash("VANILLA — BOOT ERROR",
                    t.getClass().getSimpleName() + ": " + t.getMessage(), 8000);
        }
    }

    private static int tickCount;

    public static void onClientTick() {
        if (!alive) return;
        try {
            if ((++tickCount & 0xFF) == 0) com.vanilla.auth.Watchdog.heartbeat();
            EVENTS.post(UpdateEvent.PRE);
            MODULES.tick();
            EVENTS.post(UpdateEvent.POST);
        } catch (Throwable t) {
            System.err.println("[vanilla] tick err: " + t);
        }
    }

    public static void onRender() {
        if (!alive) return;
        try {
            EVENTS.post(RenderEvent.INSTANCE);
            GUI.render();
        } catch (Throwable t) {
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
