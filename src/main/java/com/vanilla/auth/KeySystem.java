package com.vanilla.auth;

import javax.crypto.SecretKey;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.MessageDigest;

/**
 * Orchestrator for the paid key flow. The bits that actually block cracking
 * live in Protocol / Vault / Watchdog / Crypto / Obfuscated — this class
 * just wires them together.
 *
 * ACTIVE is the master switch:
 *   false → everything is open. Dev mode. loadQuiet() / submit() return
 *           true unconditionally and modules load normally.
 *   true  → auth is mandatory. No session key = sealed Vault = no modules
 *           instantiate. Cracker can't patch a single boolean to bypass
 *           because the gate isn't a boolean — it's "is there a valid
 *           server-signed AES key in the Vault" — and the signature chain
 *           goes back to a server-held Ed25519 private key we never ship.
 */
public final class KeySystem {

    public static final boolean ACTIVE = false;     // ← flip when server is live
    public static final String  BUILD  = "1.0.0";

    private volatile boolean valid     = true;      // dev-mode default
    private volatile String  tier      = "dev";
    private volatile long    expiresAt = Long.MAX_VALUE;

    public boolean isValid() { return !ACTIVE || (valid && Watchdog.isTrusted()); }
    public String  tier()    { return tier; }
    public long    expires() { return expiresAt; }

    public void loadQuiet() {
        Watchdog.boot();
        if (!ACTIVE) { Vault.unlock(new byte[32], null); return; }

        // Try cached session — AES-GCM-decrypt with a key derived from the
        // HWID so a cache file copied to another machine won't open.
        try {
            File f = cacheFile();
            if (!f.exists()) return;
            byte[] blob = Files.readAllBytes(f.toPath());
            SecretKey k = Crypto.deriveKey(hwidBytes(), new byte[16], "vanilla.cache.v1");
            byte[] plain = Crypto.aesDecrypt(k, blob, null);
            if (plain == null) return;

            DataInputStream in = new DataInputStream(new ByteArrayInputStream(plain));
            long exp = in.readLong();
            if (System.currentTimeMillis() > exp) return;
            int tlen = in.readUnsignedShort();
            byte[] tb = new byte[tlen]; in.readFully(tb);
            int slen = in.readUnsignedShort();
            byte[] sb = new byte[slen]; in.readFully(sb);

            this.expiresAt = exp;
            this.tier      = new String(tb, StandardCharsets.UTF_8);
            this.valid     = true;
            Vault.unlock(sb, null);
        } catch (Throwable ignored) {}
    }

    public boolean submit(String key) {
        if (!ACTIVE) { this.valid = true; return true; }
        Protocol.Request req = new Protocol.Request(
                key, hwid(), BUILD, Crypto.nonce(32));
        Protocol.Result res = Protocol.exchange(req);
        if (!res.valid) { this.valid = false; return false; }

        this.valid     = true;
        this.tier      = res.tier;
        this.expiresAt = res.expiresAt;
        Vault.unlock(res.sessionKey, null);
        persist(res);
        return true;
    }

    public void sealAndWipe() {
        valid = false;
        Vault.seal();
        try { Files.deleteIfExists(cacheFile().toPath()); } catch (Exception ignored) {}
    }

    // ---- cache ----------------------------------------------------------

    private void persist(Protocol.Result r) {
        try {
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            DataOutputStream out = new DataOutputStream(bos);
            out.writeLong(r.expiresAt);
            byte[] tb = r.tier.getBytes(StandardCharsets.UTF_8);
            out.writeShort(tb.length); out.write(tb);
            out.writeShort(r.sessionKey.length); out.write(r.sessionKey);

            SecretKey k = Crypto.deriveKey(hwidBytes(), new byte[16], "vanilla.cache.v1");
            byte[] blob = Crypto.aesEncrypt(k, bos.toByteArray(), null);
            File f = cacheFile();
            f.getParentFile().mkdirs();
            Files.write(f.toPath(), blob);
        } catch (Exception ignored) {}
    }

    private static File cacheFile() {
        String base;
        String os = System.getProperty("os.name", "").toLowerCase();
        if (os.contains("win")) {
            String a = System.getenv("APPDATA");
            base = a != null ? a : System.getProperty("user.home");
            return new File(new File(base, "Vanilla"), "session.bin");
        }
        return new File(new File(System.getProperty("user.home"),
                "Library/Application Support/Vanilla"), "session.bin");
    }

    // ---- HWID -----------------------------------------------------------

    private static String hwid() { return Crypto.hex(hwidBytes()); }

    private static byte[] hwidBytes() {
        try {
            StringBuilder raw = new StringBuilder();
            raw.append(System.getProperty("os.name")).append('|')
               .append(System.getProperty("os.arch")).append('|')
               .append(System.getProperty("user.name")).append('|')
               .append(System.getenv().getOrDefault("COMPUTERNAME",
                       System.getenv().getOrDefault("HOSTNAME", "")));
            java.util.Enumeration<java.net.NetworkInterface> it = java.net.NetworkInterface.getNetworkInterfaces();
            while (it.hasMoreElements()) {
                java.net.NetworkInterface ni = it.nextElement();
                if (ni.isLoopback() || ni.isVirtual()) continue;
                byte[] mac = ni.getHardwareAddress();
                if (mac != null && mac.length > 0) {
                    for (byte b : mac) raw.append(String.format("%02x", b));
                    break;
                }
            }
            return MessageDigest.getInstance("SHA-256")
                    .digest(raw.toString().getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) {
            return new byte[32];
        }
    }
}
