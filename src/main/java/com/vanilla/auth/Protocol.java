package com.vanilla.auth;

import javax.crypto.SecretKey;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

/**
 * Challenge–response auth protocol. Designed so a cracker can't:
 *   - replay a captured "valid" response (per-request client nonce bound into
 *     the server signature)
 *   - MITM the endpoint and fake success (server signs with its Ed25519
 *     private key; client verifies with the embedded public key)
 *   - lift a valid cache file from one machine to another (cache is bound
 *     to the HWID and encrypted with AES-GCM derived from HWID+pepper)
 *   - patch a single boolean to bypass (the real gate is the AES key the
 *     server returns in the Result — Vault.java needs it to decrypt
 *     module payload; no key, no modules)
 *
 * Wire format is custom binary (not JSON) — slightly faster, and rules out
 * naive "swap a byte to flip valid=true" patches because every field is
 * length-prefixed and the whole struct is covered by the signature.
 */
public final class Protocol {

    public static final int VERSION = 1;

    public static final class Request {
        public final String key;
        public final String hwid;
        public final String build;
        public final byte[] clientNonce;
        public Request(String key, String hwid, String build, byte[] clientNonce) {
            this.key = key; this.hwid = hwid; this.build = build; this.clientNonce = clientNonce;
        }
    }

    public static final class Result {
        public final boolean valid;
        public final String  tier;
        public final long    expiresAt;
        /** AES-256 material the server derives from the key + bound HWID.
         *  Vault uses this to decrypt module payload. If null the vault stays
         *  closed and no cheat module can instantiate. */
        public final byte[]  sessionKey;
        public final String  error;

        Result(boolean valid, String tier, long exp, byte[] sk, String err) {
            this.valid = valid; this.tier = tier; this.expiresAt = exp;
            this.sessionKey = sk; this.error = err;
        }
        public static Result deny(String why) { return new Result(false, "none", 0, null, why); }
    }

    public static Result exchange(Request req) {
        try {
            URL u = new URL(Obfuscated.decode(Obfuscated.ENDPOINT));
            HttpURLConnection c = (HttpURLConnection) u.openConnection();
            c.setRequestMethod("POST");
            c.setDoOutput(true);
            c.setConnectTimeout(5000);
            c.setReadTimeout(5000);
            c.setRequestProperty("Content-Type", "application/octet-stream");

            byte[] body = encodeRequest(req);
            c.getOutputStream().write(body);

            if (c.getResponseCode() != 200) return Result.deny("http " + c.getResponseCode());
            byte[] raw = c.getInputStream().readAllBytes();
            return verifyAndDecode(raw, req);
        } catch (Exception e) {
            return Result.deny(e.getClass().getSimpleName());
        }
    }

    // ---- wire format -----------------------------------------------------
    //  req:  u16 version | lp key | lp hwid | lp build | lp clientNonce
    //  rsp:  lp payload  | lp signature(64)
    //    payload = u8 valid | lp tier | i64 expiresAt | lp serverNonce |
    //              lp clientNonceEcho | lp sessionKey(32)
    //  lp = u16 length-prefix, big-endian.
    //  signature is Ed25519 over payload || clientNonce (clientNonce
    //  rebound here — a replay with the same body won't verify because
    //  our client re-issues a fresh clientNonce per request).

    private static byte[] encodeRequest(Request r) throws Exception {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        DataOutputStream out = new DataOutputStream(bos);
        out.writeShort(VERSION);
        writeLp(out, r.key.getBytes(StandardCharsets.UTF_8));
        writeLp(out, r.hwid.getBytes(StandardCharsets.UTF_8));
        writeLp(out, r.build.getBytes(StandardCharsets.UTF_8));
        writeLp(out, r.clientNonce);
        return bos.toByteArray();
    }

    private static Result verifyAndDecode(byte[] raw, Request req) throws Exception {
        DataInputStream in = new DataInputStream(new java.io.ByteArrayInputStream(raw));
        byte[] payload = readLp(in);
        byte[] sig     = readLp(in);

        // --- signature verify: fail-closed on any issue ---
        byte[] pub = Obfuscated.ED25519_PUBKEY_X509;
        if (pub == null || pub.length == 0) return Result.deny("no_pubkey");

        ByteArrayOutputStream toVerify = new ByteArrayOutputStream();
        toVerify.write(payload);
        toVerify.write(req.clientNonce);
        if (!Crypto.ed25519Verify(pub, toVerify.toByteArray(), sig)) return Result.deny("bad_signature");

        // --- parse payload ---
        DataInputStream p = new DataInputStream(new java.io.ByteArrayInputStream(payload));
        boolean valid    = p.readByte() == 1;
        String  tier     = new String(readLp(p), StandardCharsets.UTF_8);
        long    exp      = p.readLong();
        /* byte[] serverNonce = */ readLp(p);
        byte[]  echoed   = readLp(p);
        byte[]  session  = readLp(p);

        if (!Arrays.equals(echoed, req.clientNonce)) return Result.deny("nonce_mismatch");
        if (!valid) return Result.deny("server_denied");
        if (System.currentTimeMillis() > exp) return Result.deny("expired");

        return new Result(true, tier, exp, session, null);
    }

    private static void writeLp(DataOutputStream out, byte[] data) throws Exception {
        out.writeShort(data.length);
        out.write(data);
    }

    private static byte[] readLp(DataInputStream in) throws Exception {
        int n = in.readUnsignedShort();
        byte[] b = new byte[n];
        in.readFully(b);
        return b;
    }
}
