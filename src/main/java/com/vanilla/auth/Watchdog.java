package com.vanilla.auth;

import java.io.InputStream;
import java.lang.management.ManagementFactory;
import java.net.URL;
import java.security.MessageDigest;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Integrity + anti-tamper watchdog. Three jobs:
 *
 *   1. Self-hash the jar on boot and check it on every tick (cheap). If the
 *      jar was swapped under us mid-run, we seal the vault.
 *   2. Check JVM flags for signs of attached debuggers / other agents a
 *      cracker might use (e.g. JPDA port open, -Xdebug / -agentlib:jdwp).
 *   3. Expose a single "trusted" flag that other code checks alongside
 *      Vault.isOpen() — so bypassing one check isn't enough.
 */
public final class Watchdog {

    private static final AtomicReference<String> BOOT_HASH = new AtomicReference<>();
    private static volatile boolean trusted = true;

    private Watchdog() {}

    public static boolean isTrusted() { return trusted; }

    public static void boot() {
        BOOT_HASH.set(hashSelf());
        checkJvmFlags();
    }

    public static void heartbeat() {
        if (!trusted) return;
        String now = hashSelf();
        if (now != null && BOOT_HASH.get() != null && !now.equals(BOOT_HASH.get())) {
            trusted = false;
            Vault.seal();
        }
    }

    // ---- self-hash --------------------------------------------------------

    private static String hashSelf() {
        try {
            URL loc = Watchdog.class.getProtectionDomain().getCodeSource().getLocation();
            if (loc == null) return null;
            try (InputStream in = loc.openStream()) {
                MessageDigest md = MessageDigest.getInstance("SHA-256");
                byte[] buf = new byte[8192];
                int n;
                while ((n = in.read(buf)) > 0) md.update(buf, 0, n);
                return Crypto.hex(md.digest());
            }
        } catch (Throwable ignored) { return null; }
    }

    // ---- jvm hygiene ------------------------------------------------------

    private static void checkJvmFlags() {
        try {
            List<String> args = ManagementFactory.getRuntimeMXBean().getInputArguments();
            for (String a : args) {
                String la = a.toLowerCase();
                if (la.contains("-agentlib:jdwp")) { trusted = false; return; }
                if (la.contains("-xdebug"))        { trusted = false; return; }
                if (la.contains("transport=dt_socket")) { trusted = false; return; }
            }
            // another java agent (not us) in the same JVM is a yellow flag —
            // when ACTIVE flips on, make this a hard deny.
        } catch (Throwable ignored) {}
    }
}
