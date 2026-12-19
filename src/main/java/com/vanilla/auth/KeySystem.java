package com.vanilla.auth;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.util.Properties;

/**
 * Key system scaffold — present but inert. All of the plumbing is here so
 * that flipping ACTIVE to true and pointing ENDPOINT at the real server is
 * enough to go live. Until then, every call short-circuits to OK.
 *
 * Shape when activated:
 *   client POST  { key, hwid, version }  →  server returns { valid, expires, tier }
 *   store token in %APPDATA%/Vanilla/key.properties
 *   check on boot, revoke on failure (die())
 */
public final class KeySystem {

    private static final boolean ACTIVE   = false;              // ← flip to true when the server is live
    private static final String  ENDPOINT = "https://keys.example.invalid/check";
    private static final String  VERSION  = "1.0.0";

    private boolean valid     = true;
    private String  tier      = "none";
    private long    expiresAt = Long.MAX_VALUE;

    public boolean isValid() { return !ACTIVE || valid; }
    public String  tier()    { return tier; }
    public long    expires() { return expiresAt; }

    /** Load whatever token is cached. Never fails loudly. */
    public void loadQuiet() {
        File f = keyFile();
        if (!f.exists()) return;
        try (var in = Files.newInputStream(f.toPath())) {
            Properties p = new Properties();
            p.load(in);
            this.tier      = p.getProperty("tier", "none");
            this.expiresAt = Long.parseLong(p.getProperty("expires", "0"));
            this.valid     = System.currentTimeMillis() < expiresAt;
        } catch (Exception ignored) {}
    }

    /** Called from the GUI once he turns it on. No network until ACTIVE==true. */
    public boolean submit(String key) {
        if (!ACTIVE) {
            persist("skipped", Long.MAX_VALUE);
            return true;
        }
        try {
            String hwid = hwid();
            String body = "key=" + encode(key) + "&hwid=" + encode(hwid) + "&version=" + encode(VERSION);
            HttpURLConnection c = (HttpURLConnection) new URL(ENDPOINT).openConnection();
            c.setRequestMethod("POST");
            c.setDoOutput(true);
            c.setConnectTimeout(5000);
            c.getOutputStream().write(body.getBytes(StandardCharsets.UTF_8));
            if (c.getResponseCode() != 200) return false;

            String resp = new String(c.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            Properties p = new Properties();
            p.load(new java.io.StringReader(resp.replace(',', '\n').replace('{','\n').replace('}','\n').replace('"','\0')));
            this.tier      = p.getProperty("tier", "basic");
            this.expiresAt = Long.parseLong(p.getProperty("expires", "0"));
            this.valid     = p.getProperty("valid", "false").contains("true");
            if (valid) persist(tier, expiresAt);
            return valid;
        } catch (Exception e) { return false; }
    }

    private static String encode(String s) {
        return java.net.URLEncoder.encode(s, StandardCharsets.UTF_8);
    }

    private void persist(String tier, long exp) {
        try {
            File f = keyFile();
            f.getParentFile().mkdirs();
            Properties p = new Properties();
            p.setProperty("tier", tier);
            p.setProperty("expires", Long.toString(exp));
            try (FileOutputStream out = new FileOutputStream(f)) { p.store(out, "vanilla"); }
        } catch (Exception ignored) {}
    }

    private static File keyFile() {
        String appData = System.getenv("APPDATA");
        File base = new File(appData == null ? System.getProperty("user.home") : appData, "Vanilla");
        return new File(base, "key.properties");
    }

    /** Stable per-machine id derived from OS + MAC. Not for secrets. */
    private static String hwid() {
        try {
            StringBuilder raw = new StringBuilder();
            raw.append(System.getProperty("os.name")).append('|')
               .append(System.getProperty("os.arch")).append('|')
               .append(System.getProperty("user.name"));
            java.util.Enumeration<java.net.NetworkInterface> it = java.net.NetworkInterface.getNetworkInterfaces();
            while (it.hasMoreElements()) {
                byte[] mac = it.nextElement().getHardwareAddress();
                if (mac != null) {
                    for (byte b : mac) raw.append(String.format("%02x", b));
                    break;
                }
            }
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] h = md.digest(raw.toString().getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder();
            for (byte b : h) hex.append(String.format("%02x", b));
            return hex.toString();
        } catch (Exception e) {
            return "00000000";
        }
    }
}
