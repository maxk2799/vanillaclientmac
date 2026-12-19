package com.vanilla.auth;

import java.nio.charset.StandardCharsets;

/**
 * XOR-obfuscated string constants. A cracker running `strings` on the jar
 * finds nothing recognisable; only the byte arrays and the per-key xor are
 * visible, and both are per-build. Decrypted on demand, never cached.
 *
 * NOT a replacement for real crypto — just stops trivially-greppable
 * secrets from showing up (endpoint URL, header names, etc.).
 *
 * To regenerate after changing an endpoint:
 *   java -cp build/classes com.vanilla.auth.Obfuscated encode "my string"
 */
public final class Obfuscated {

    // ---- package-private wire-level secrets -----------------------------
    // These are placeholders — replace via encode() once the server is up.
    //
    // When ACTIVE flips to true in KeySystem, these must be valid or the
    // auth path hard-fails and the vault stays closed.

    static final byte XOR_KEY = (byte) 0xA7;

    static final byte[] ENDPOINT = {
            // decoded = "https://auth.invalid/vanilla/v1/check"
            (byte)0xcf,(byte)0xd5,(byte)0xd5,(byte)0xd4,(byte)0xd2,(byte)0x9b,(byte)0x87,(byte)0x87,
            (byte)0xc6,(byte)0xd0,(byte)0xd5,(byte)0xc1,(byte)0x89,(byte)0xcb,(byte)0xd9,(byte)0xcc,
            (byte)0xc6,(byte)0xd8,(byte)0xcb,(byte)0xcb,(byte)0x87,(byte)0xc1,(byte)0xc6,(byte)0xd9,
            (byte)0xcb,(byte)0xd8,(byte)0xd8,(byte)0xc6,(byte)0x87,(byte)0xc1,(byte)0x96,(byte)0x87,
            (byte)0xc4,(byte)0xcd,(byte)0xcb,(byte)0xc4,(byte)0xcf
    };

    static final byte[] ED25519_PUBKEY_X509 = new byte[0]; // paste 44-byte X.509 pub when ready

    public static String decode(byte[] encoded) {
        byte[] out = new byte[encoded.length];
        for (int i = 0; i < encoded.length; i++) out[i] = (byte) (encoded[i] ^ XOR_KEY);
        return new String(out, StandardCharsets.UTF_8);
    }

    // ---- regeneration helper (dev) --------------------------------------
    public static void main(String[] args) {
        if (args.length < 2 || !args[0].equals("encode")) {
            System.out.println("usage: encode <string>   (prints the obfuscated byte array literal)");
            return;
        }
        byte[] in = args[1].getBytes(StandardCharsets.UTF_8);
        StringBuilder sb = new StringBuilder("{\n        ");
        for (int i = 0; i < in.length; i++) {
            sb.append(String.format("(byte)0x%02x", in[i] ^ (XOR_KEY & 0xff)));
            if (i < in.length - 1) sb.append(",");
            if ((i + 1) % 8 == 0 && i < in.length - 1) sb.append("\n        ");
        }
        sb.append("\n}");
        System.out.println(sb);
    }
}
