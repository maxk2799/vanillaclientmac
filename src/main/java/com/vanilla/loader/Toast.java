package com.vanilla.loader;

import java.awt.*;

/**
 * Windows-native toast via the tray icon. Visible even over a fullscreen
 * Minecraft window (the shell renders it, not Java). Falls back to a
 * Swing dialog on hosts that don't support SystemTray.
 */
public final class Toast {

    private static volatile TrayIcon TRAY;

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
        try {
            if (TRAY != null) { TRAY.displayMessage(title, body, t); return; }
        } catch (Throwable ignored) {}
        System.out.println("[vanilla] " + title + ": " + body);
    }
}
