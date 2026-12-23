package com.vanilla.loader;

import java.io.File;

public final class Log {
    public static final String path() {
        return System.getProperty("user.home") + "/.vanilla/vanilla.log";
    }
    
    public static void info(String msg) {
        System.out.println("[vanilla] INFO: " + msg);
    }
    
    public static void warn(String msg) {
        System.out.println("[vanilla] WARN: " + msg);
    }
    
    public static void error(String msg, Throwable t) {
        System.err.println("[vanilla] ERROR: " + msg);
        if (t != null) t.printStackTrace();
    }
    
    public static void error(String msg) {
        System.err.println("[vanilla] ERROR: " + msg);
    }
    
    public static void init() {}
}
