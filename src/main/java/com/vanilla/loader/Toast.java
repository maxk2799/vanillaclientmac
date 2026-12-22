package com.vanilla.loader;

import java.awt.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Windows-native toast via the tray icon. Visible even over a fullscreen
 * Minecraft window (the shell renders it, not Java).
 *
 * Rate-limited: the same (title, body) within DEDUPE_MS is dropped so a
 * loop re-firing the same message can't spam 20 popups at the user.
 */
public final class Toast {

    private static final long DEDUPE_MS = 60_000L;
    private static volatile TrayIcon TRAY;
    private static final ConcurrentHashMap<String, Long> LAST = new ConcurrentHashMap<>();

    public static void bind(TrayIcon ti) { TRAY = ti; }

    public static void info(String title, String body) {
        show(title, body, TrayIcon.MessageType.INFO);
    }
    public static void warn(String title, String body) {
        show(title, body, TrayIcon.MessageType.WARNING);
    }
    public static void error(String title, String body) {
        show(title, body, TrayIcon.MessageType.ERROR);
    }

    private static void show(String title, String body, TrayIcon.MessageType t) {
        String key = title + "\n" + body;
        long now = System.currentTimeMillis();
        Long last = LAST.get(key);
        if (last != null && now - last < DEDUPE_MS) return;
        LAST.put(key, now);
        try {
            if (TRAY != null) { TRAY.displayMessage(title, body, t); return; }
        } catch (Throwable ignored) {}
        System.out.println("[vanilla] " + title + ": " + body);
    }
}
