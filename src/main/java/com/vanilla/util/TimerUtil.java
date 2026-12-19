package com.vanilla.util;

public final class TimerUtil {
    private long last = System.currentTimeMillis();
    public boolean hasPassed(long ms) { return System.currentTimeMillis() - last >= ms; }
    public void reset() { last = System.currentTimeMillis(); }
    public long elapsed() { return System.currentTimeMillis() - last; }
}
