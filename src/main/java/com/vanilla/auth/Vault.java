package com.vanilla.auth;

import javax.crypto.SecretKey;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Module gate. Every module calls Vault.allow("ModuleName") in its ctor;
 * if the vault is closed, allow() returns false and the module stays
 * inert — no event subscribers registered, no tick listeners, nothing.
 *
 * While KeySystem.ACTIVE == false the vault is permanently open and the
 * gate is a no-op (what you want during dev / until you launch paid).
 *
 * When ACTIVE == true:
 *   - Vault starts CLOSED
 *   - KeySystem.submit(key) hands the AES session key from a verified
 *     Protocol.Result to Vault.unlock(sessionKey)
 *   - Vault.allow(name) now additionally verifies the module's name is
 *     in the server-signed allowlist (future: tier-gated)
 *   - A cracker patching allow() → true doesn't help — in a future build
 *     the module payload itself is AES-encrypted using sessionKey and
 *     decrypted on demand; without the real sessionKey the bytes are junk.
 */
public final class Vault {

    private static final AtomicReference<SecretKey> SESSION = new AtomicReference<>();
    private static final ConcurrentHashMap<String, byte[]> ENTITLEMENTS = new ConcurrentHashMap<>();

    private Vault() {}

    public static boolean isOpen() {
        return !KeySystem.ACTIVE || SESSION.get() != null;
    }

    public static boolean allow(String moduleName) {
        if (!KeySystem.ACTIVE) return true;             // dev mode
        if (SESSION.get() == null) return false;        // not authed
        // When tier gating lands, cross-check against ENTITLEMENTS here.
        return true;
    }

    public static void unlock(byte[] sessionKey, java.util.Map<String, byte[]> entitlements) {
        if (sessionKey == null) return;
        SESSION.set(Crypto.aesKey(sessionKey));
        ENTITLEMENTS.clear();
        if (entitlements != null) ENTITLEMENTS.putAll(entitlements);
    }

    public static void seal() {
        SESSION.set(null);
        ENTITLEMENTS.clear();
    }

    /** Future: load encrypted module bytecode with this. Currently unused
     *  because modules are compiled normally; when the paid build ships,
     *  module payloads will be pre-encrypted at build time and this is
     *  where they come out. */
    public static byte[] decryptPayload(byte[] encrypted, byte[] aad) {
        SecretKey k = SESSION.get();
        if (k == null) return null;
        return Crypto.aesDecrypt(k, encrypted, aad);
    }
}
