package com.vanilla.auth;

import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.security.spec.X509EncodedKeySpec;
import java.util.Arrays;

/**
 * Crypto primitives for the key system. Nothing project-specific — just the
 * three things Protocol / Vault / Watchdog build on:
 *
 *   • AES-256-GCM encrypt/decrypt (authenticated, used for the cache and
 *     the module vault)
 *   • HMAC-SHA-256 (used in the server-response signature path alongside
 *     the asymmetric check)
 *   • Ed25519 signature verification (the main anti-crack: a cracker that
 *     MITMs the auth endpoint can't forge a "valid=true" reply without the
 *     private key, which stays on the auth server)
 *
 * We never do asymmetric *signing* on the client — that would force us to
 * ship a private key with the binary. Only verification.
 */
public final class Crypto {

    private static final SecureRandom RNG = new SecureRandom();
    private static final int GCM_IV_BITS = 96;
    private static final int GCM_TAG_BITS = 128;

    private Crypto() {}

    // -------- random --------

    public static byte[] nonce(int bytes) {
        byte[] b = new byte[bytes];
        RNG.nextBytes(b);
        return b;
    }

    // -------- AES-GCM --------

    public static byte[] aesEncrypt(SecretKey key, byte[] plaintext, byte[] aad) {
        try {
            byte[] iv = nonce(GCM_IV_BITS / 8);
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(GCM_TAG_BITS, iv));
            if (aad != null) c.updateAAD(aad);
            byte[] ct = c.doFinal(plaintext);
            return ByteBuffer.allocate(iv.length + ct.length).put(iv).put(ct).array();
        } catch (GeneralSecurityException e) {
            throw new RuntimeException(e);
        }
    }

    public static byte[] aesDecrypt(SecretKey key, byte[] combined, byte[] aad) {
        try {
            byte[] iv = Arrays.copyOfRange(combined, 0, GCM_IV_BITS / 8);
            byte[] ct = Arrays.copyOfRange(combined, iv.length, combined.length);
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(GCM_TAG_BITS, iv));
            if (aad != null) c.updateAAD(aad);
            return c.doFinal(ct);
        } catch (GeneralSecurityException e) {
            return null; // tamper, wrong key, truncated data — all return null
        }
    }

    public static SecretKey aesKey(byte[] material) {
        if (material.length < 32) {
            byte[] pad = new byte[32];
            System.arraycopy(material, 0, pad, 0, material.length);
            material = pad;
        } else if (material.length > 32) {
            material = Arrays.copyOf(material, 32);
        }
        return new SecretKeySpec(material, "AES");
    }

    public static SecretKey deriveKey(byte[] secret, byte[] salt, String info) {
        // HKDF-ish single-stage expand: HMAC(secret, salt || info)
        try {
            Mac m = Mac.getInstance("HmacSHA256");
            m.init(new SecretKeySpec(secret, "HmacSHA256"));
            m.update(salt);
            m.update(info.getBytes(StandardCharsets.UTF_8));
            return aesKey(m.doFinal());
        } catch (GeneralSecurityException e) {
            throw new RuntimeException(e);
        }
    }

    // -------- HMAC-SHA-256 --------

    public static byte[] hmac(byte[] secret, byte[] data) {
        try {
            Mac m = Mac.getInstance("HmacSHA256");
            m.init(new SecretKeySpec(secret, "HmacSHA256"));
            return m.doFinal(data);
        } catch (GeneralSecurityException e) {
            throw new RuntimeException(e);
        }
    }

    public static boolean hmacVerify(byte[] secret, byte[] data, byte[] expected) {
        return MessageDigest.isEqual(hmac(secret, data), expected);
    }

    // -------- Ed25519 verify --------

    /**
     * Verifies an Ed25519 signature. publicKeyX509 is the DER-encoded X.509
     * SubjectPublicKeyInfo — produced on the server with
     *   openssl pkey -in ed25519.pem -pubout -outform DER
     * and embedded here (obfuscated) in Obfuscated.java.
     */
    public static boolean ed25519Verify(byte[] publicKeyX509, byte[] data, byte[] signature) {
        try {
            KeyFactory kf = KeyFactory.getInstance("Ed25519");
            PublicKey pub = kf.generatePublic(new X509EncodedKeySpec(publicKeyX509));
            Signature s = Signature.getInstance("Ed25519");
            s.initVerify(pub);
            s.update(data);
            return s.verify(signature);
        } catch (GeneralSecurityException e) {
            return false;
        }
    }

    // -------- SHA-256 --------

    public static byte[] sha256(byte[] data) {
        try { return MessageDigest.getInstance("SHA-256").digest(data); }
        catch (NoSuchAlgorithmException e) { throw new RuntimeException(e); }
    }

    public static String hex(byte[] data) {
        StringBuilder sb = new StringBuilder(data.length * 2);
        for (byte b : data) sb.append(String.format("%02x", b));
        return sb.toString();
    }

    public static byte[] fromHex(String s) {
        int n = s.length();
        byte[] out = new byte[n / 2];
        for (int i = 0; i < n; i += 2) {
            out[i/2] = (byte) ((Character.digit(s.charAt(i), 16) << 4) + Character.digit(s.charAt(i + 1), 16));
        }
        return out;
    }
}
