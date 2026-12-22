package com.vanilla.agent;

import com.vanilla.Vanilla;

import java.lang.instrument.Instrumentation;

/**
 * Agent entry point. Called by VirtualMachine.loadAgent on attach (agentmain)
 * and theoretically on -javaagent (premain). We stash the Instrumentation
 * reference globally — the kill module uses it to retransform classes back to
 * original bytes when the user panics out.
 */
public final class VanillaAgent {

    public static volatile Instrumentation INSTRUMENTATION;

    public static void premain(String args, Instrumentation inst) {
        agentmain(args, inst);
    }

    public static synchronized void agentmain(String args, Instrumentation inst) {
        if (INSTRUMENTATION != null) {
            // Daemon attached us more than once (common if the daemon's
            // "already attached" set got reset by a stale cleanup pass).
            // Agents are idempotent — ignore the re-entry so we don't spin
            // up another ClickGUI, event bus, or hotkey listener.
            System.out.println("[vanilla] agent re-attach ignored (already loaded)");
            return;
        }
        // Minecraft's Main static initializer forces java.awt.headless=true.
        // Our HUD/ClickGUI are Swing windows inside the game process; flip it
        // back before AWT's GraphicsEnvironment is initialized.
        if ("true".equalsIgnoreCase(System.getProperty("java.awt.headless", "false"))) {
            System.setProperty("java.awt.headless", "false");
        }
        INSTRUMENTATION = inst;
        System.out.println("[vanilla] agent in. args=" + args);

        inst.addTransformer(new Transformer(), true);

        Thread boot = new Thread(Vanilla::boot, "vanilla-boot");
        boot.setDaemon(true);
        boot.start();
    }
}
