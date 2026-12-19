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

    public static void agentmain(String args, Instrumentation inst) {
        INSTRUMENTATION = inst;
        System.out.println("[vanilla] agent in. args=" + args);

        // Register the ASM transformer up front so any class loaded after this
        // point (e.g. world join classes) gets patched on first load. The
        // transformer is a no-op until it recognises a target class.
        inst.addTransformer(new Transformer(), true);

        // Boot the client on a separate thread so we don't block the attach
        // thread. The attach thread must return quickly or the loader hangs.
        Thread boot = new Thread(Vanilla::boot, "vanilla-boot");
        boot.setDaemon(true);
        boot.start();
    }
}
