package com.vanilla.loader;

import java.io.File;
import java.io.FileWriter;
import java.io.PrintWriter;
import java.text.SimpleDateFormat;
import java.util.Date;

/**
 * Everything the daemon and agent print also lands in %APPDATA%\Vanilla\vanilla.log.
 * Append-only, newest at bottom. Use this when the tray doesn't show what you
 * expect — the log has the full trace.
 */
public final class Log {

    private static final SimpleDateFormat TS = new SimpleDateFormat("HH:mm:ss.SSS");
    private static volatile PrintWriter OUT;

    public static void init() {
        try {
            String base = System.getenv("APPDATA");
            if (base == null) base = System.getProperty("user.home");
            File dir = new File(base, "Vanilla");
            dir.mkdirs();
            File f = new File(dir, "vanilla.log");
            OUT = new PrintWriter(new FileWriter(f, true), true);
            info("---- vanilla boot ----");
        } catch (Throwable t) {
            System.err.println("[vanilla] log init failed: " + t);
        }
    }

    public static void info(String msg) { write("INFO ", msg, null); }
    public static void warn(String msg) { write("WARN ", msg, null); }
    public static void error(String msg, Throwable t) { write("ERROR", msg, t); }

    private static synchronized void write(String level, String msg, Throwable t) {
        String line = TS.format(new Date()) + " " + level + " " + msg;
        System.out.println("[vanilla] " + line);
        if (OUT != null) {
            OUT.println(line);
            if (t != null) t.printStackTrace(OUT);
        }
    }

    public static String path() {
        String base = System.getenv("APPDATA");
        if (base == null) base = System.getProperty("user.home");
        return new File(new File(base, "Vanilla"), "vanilla.log").getAbsolutePath();
    }
}
