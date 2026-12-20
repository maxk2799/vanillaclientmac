package com.vanilla.loader;

/**
 * Shared state the launcher reads to display inject status. The daemon writes
 * it as it goes through the attach flow; the launcher polls and renders.
 */
public final class InjectState {

    public enum Status { IDLE, SCANNING, NO_MC_FOUND, INJECTING, SUCCESS, FAILED }

    public static volatile Status status      = Status.IDLE;
    public static volatile String message     = "idle — launch Minecraft, then click INJECT";
    public static volatile String targetLabel = null;   // e.g. "Modrinth · pid 12345"
    public static volatile long   targetPid   = 0L;

    public static void idle() {
        status = Status.IDLE;
        message = "idle — launch Minecraft, then click INJECT";
        targetLabel = null; targetPid = 0L;
    }
    public static void scanning() {
        status = Status.SCANNING;
        message = "scanning for Minecraft...";
    }
    public static void noMc() {
        status = Status.NO_MC_FOUND;
        message = "no Minecraft JVM detected — launch Minecraft first, then click INJECT";
    }
    public static void injecting(String label, long pid) {
        status = Status.INJECTING;
        targetLabel = label;
        targetPid = pid;
        message = "injecting into " + label + " (pid " + pid + ")...";
    }
    public static void success(String label, long pid) {
        status = Status.SUCCESS;
        targetLabel = label;
        targetPid = pid;
        message = "injected into " + label + " (pid " + pid + ")";
    }
    public static void failed(String why) {
        status = Status.FAILED;
        message = "injection failed: " + why;
    }
}
