package com.vanilla.loader;

import java.awt.Desktop;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.URI;
import java.net.URL;
import java.net.URLConnection;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Self-updater. Checks GitHub Releases API for updates.
 */
public final class Updater {

    public static final String REPO    = "maxk2799/vanillaclientmac";
    public static final String VERSION = System.getProperty("vanilla.version", "1.21.11");
    private static final String API    = "https://api.github.com/repos/" + REPO + "/releases/latest";
    private static final String PAGE   = "https://github.com/" + REPO + "/releases/latest";

    public enum Status { UNKNOWN, UP_TO_DATE, UPDATE_AVAILABLE, CHECK_FAILED }

    private static final AtomicReference<Release> PENDING = new AtomicReference<>();
    private static volatile Status STATUS = Status.UNKNOWN;
    private static volatile String LATEST_TAG = null;
    private static volatile String STATUS_MSG = "not checked yet";

    public static Release pending()    { return PENDING.get(); }
    public static Status  status()     { return STATUS; }
    public static String  statusMsg()  { return STATUS_MSG; }
    public static String  latestTag()  { return LATEST_TAG; }

    public static void checkInBackground() {
        new Thread(Updater::check, "vanilla-updater").start();
    }

    public static void check() {
        try {
            Release r = fetchLatest();
            if (r == null) {
                STATUS = Status.CHECK_FAILED;
                STATUS_MSG = "couldn't reach the releases API";
                Log.warn("update check: " + STATUS_MSG);
                Toast.info("Vanilla", "Update check failed - opening releases page");
                openPageInBrowser();
                return;
            }
            LATEST_TAG = r.tag;
            if (!isNewer(r.tag, VERSION)) {
                STATUS = Status.UP_TO_DATE;
                STATUS_MSG = "up to date";
                Log.info("update check: already on latest (" + VERSION + ")");
                Toast.info("Vanilla", "You're up to date! (v" + VERSION + ")");
                return;
            }
            STATUS = Status.UPDATE_AVAILABLE;
            STATUS_MSG = "v" + r.tag + " available";
            PENDING.set(r);
            Toast.info("Vanilla — update available",
                    "v" + r.tag + " is out. Click to download.");
        } catch (Throwable t) {
            STATUS = Status.CHECK_FAILED;
            STATUS_MSG = t.getClass().getSimpleName();
            Log.error("update check failed", t);
        }
    }

    public static void applyPending() {
        Release r = PENDING.get();
        if (r == null) {
            Toast.info("Vanilla", "Opening releases page in browser...");
            openPageInBrowser();
            return;
        }
        if (r.dmgUrl == null) { openPageInBrowser(); return; }

        new Thread(() -> {
            try {
                Toast.info("Vanilla", "Downloading v" + r.tag + "...");
                File tmp = File.createTempFile("vanilla-update-", ".dmg");
                download(r.dmgUrl, tmp);
                if (r.sha256 != null && !sha256Matches(tmp, r.sha256)) {
                    tmp.delete();
                    Toast.error("Vanilla update", "SHA-256 mismatch.");
                    return;
                }
                Toast.info("Vanilla", "Opening DMG...");
                Desktop.getDesktop().open(tmp);
                Thread.sleep(500);
                System.exit(0);
            } catch (Throwable t) {
                Log.error("update apply failed", t);
                Toast.error("Vanilla update failed", t.getMessage() + " — opening releases page.");
                openPageInBrowser();
            }
        }, "vanilla-updater-apply").start();
    }

    public static void openPageInBrowser() {
        try { Desktop.getDesktop().browse(new URI(PAGE)); } catch (Exception ignored) {}
    }

    public static final class Release {
        public final String tag;
        public final String dmgUrl;
        public final String sha256;
        public Release(String tag, String dmgUrl, String sha256) {
            this.tag = tag; this.dmgUrl = dmgUrl; this.sha256 = sha256;
        }
    }

    private static Release fetchLatest() {
        try {
            URLConnection c = openWithUa(new URL(API));
            String body;
            try (InputStream in = c.getInputStream()) {
                body = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            }
            String tag    = jsonStr(body, "tag_name");
            String dmgUrl = assetUrl(body, ".dmg");
            String shaUrl = assetUrl(body, ".sha256");
            String sha    = shaUrl == null ? null : fetchSha(shaUrl);
            return new Release(tag, dmgUrl, sha);
        } catch (Throwable t) {
            Log.warn("fetchLatest failed: " + t);
            return null;
        }
    }

    private static String fetchSha(String url) {
        try {
            URLConnection c = openWithUa(new URL(url));
            try (InputStream in = c.getInputStream()) {
                String line = new String(in.readAllBytes(), StandardCharsets.UTF_8).trim();
                int sp = line.indexOf(' ');
                return sp < 0 ? line.toLowerCase() : line.substring(0, sp).toLowerCase();
            }
        } catch (Throwable t) { return null; }
    }

    private static URLConnection openWithUa(URL u) throws Exception {
        URLConnection c = u.openConnection();
        c.setConnectTimeout(10000);
        c.setReadTimeout(20000);
        c.setRequestProperty("User-Agent", "Vanilla-Updater/" + VERSION);
        c.setRequestProperty("Accept", "application/vnd.github+json");
        return c;
    }

    private static String jsonStr(String body, String key) {
        String pat = "\"" + key + "\":\"";
        int i = body.indexOf(pat);
        if (i < 0) return null;
        i += pat.length();
        int j = body.indexOf('"', i);
        return j < 0 ? null : body.substring(i, j);
    }

    private static String assetUrl(String body, String suffix) {
        int cur = 0;
        while (cur < body.length()) {
            int i = body.indexOf("\"browser_download_url\":\"", cur);
            if (i < 0) return null;
            i += "\"browser_download_url\":\"".length();
            int j = body.indexOf('"', i);
            if (j < 0) return null;
            String url = body.substring(i, j);
            if (url.toLowerCase().endsWith(suffix.toLowerCase())) return url;
            cur = j + 1;
        }
        return null;
    }

    private static void download(String url, File dest) throws Exception {
        URLConnection c = openWithUa(new URL(url));
        try (InputStream in = c.getInputStream();
             FileOutputStream out = new FileOutputStream(dest)) {
            byte[] buf = new byte[8192]; int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        }
    }

    private static boolean sha256Matches(File f, String expectedHex) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            try (InputStream in = new java.io.FileInputStream(f)) {
                byte[] buf = new byte[8192]; int n;
                while ((n = in.read(buf)) > 0) md.update(buf, 0, n);
            }
            byte[] got = md.digest();
            StringBuilder sb = new StringBuilder();
            for (byte b : got) sb.append(String.format("%02x", b));
            return sb.toString().equalsIgnoreCase(expectedHex.trim());
        } catch (Exception e) { return false; }
    }

    private static boolean isNewer(String latestTag, String current) {
        String a = latestTag.startsWith("v") ? latestTag.substring(1) : latestTag;
        String b = current;
        String[] ap = a.split("\\.");
        String[] bp = b.split("\\.");
        int n = Math.max(ap.length, bp.length);
        for (int i = 0; i < n; i++) {
            int ai = i < ap.length ? parseOr0(ap[i]) : 0;
            int bi = i < bp.length ? parseOr0(bp[i]) : 0;
            if (ai != bi) return ai > bi;
        }
        return false;
    }

    private static int parseOr0(String s) {
        try { return Integer.parseInt(s.replaceAll("[^0-9]", "")); } catch (Exception e) { return 0; }
    }
}
