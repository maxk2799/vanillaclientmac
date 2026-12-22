package com.vanilla.hook;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.*;

/**
 * Reflection wrapper for the running Minecraft client. We never compile
 * against Minecraft classes — on an obfuscated client we wouldn't find them —
 * so we identify them by shape: a class with a static getInstance returning
 * itself, holding a world, player, and screen reference.
 *
 * All lookups cache their result the first time they succeed. If Mojang
 * reshuffles field names across a patch the shape heuristics still find them.
 */
public final class MinecraftAccess {

    private static volatile Class<?> MC_CLASS;
    private static volatile Object   MC_INSTANCE;
    private static volatile Field    F_WORLD;
    private static volatile Field    F_PLAYER;
    private static volatile Field    F_NET_HANDLER;

    public static void awaitReady(long timeoutMs) {
        long deadline = System.currentTimeMillis() + timeoutMs;
        while (System.currentTimeMillis() < deadline) {
            if (resolve()) return;
            try { Thread.sleep(250); } catch (InterruptedException e) { return; }
        }
    }

    /**
     * Wait until Minecraft has finished its initial resource load. Native DLL
     * injection can happen while the main thread is still inside bootstrap;
     * retransforming game classes at that point re-enters class loading and
     * crashes the JVM. Older builds without isGameLoadFinished() fall back to
     * a short settle delay.
     */
    public static boolean awaitGameReady(long timeoutMs) {
        long deadline = System.currentTimeMillis() + timeoutMs;
        boolean sawModernFlag = false;
        Method ready = null;
        while (System.currentTimeMillis() < deadline) {
            Object instance = mc();
            if (instance != null) {
                if (ready == null) {
                    try { ready = instance.getClass().getMethod("isGameLoadFinished"); }
                    catch (NoSuchMethodException ignored) {}
                }
                if (ready != null) {
                    sawModernFlag = true;
                    try {
                        if (Boolean.TRUE.equals(ready.invoke(instance))) return true;
                    } catch (Throwable ignored) {}
                } else {
                    // Legacy/unmapped client without the flag: give the render
                    // thread enough time to finish its own initialization.
                    try { Thread.sleep(5000L); } catch (InterruptedException e) { return false; }
                    return true;
                }
            }
            try { Thread.sleep(250L); } catch (InterruptedException e) { return false; }
        }
        return !sawModernFlag && mc() != null;
    }

    public static Object mc()     { resolve(); return MC_INSTANCE; }
    public static Object world()  { return field(F_WORLD, mc()); }
    public static Object player() { return field(F_PLAYER, mc()); }
    public static Object networkHandler() { return field(F_NET_HANDLER, mc()); }

    private static boolean resolve() {
        if (MC_INSTANCE != null) return true;

        // 1. Find MinecraftClient class by walking loaded classes.
        if (MC_CLASS == null) MC_CLASS = scanForMinecraftClass();
        if (MC_CLASS == null) return false;

        // 2. Call its static getInstance() — the name survives obfuscation
        //    in Mojang's official mappings and in most prod builds; falls
        //    back to scanning static fields that return itself.
        try {
            for (Method m : MC_CLASS.getDeclaredMethods()) {
                if (!java.lang.reflect.Modifier.isStatic(m.getModifiers())) continue;
                if (m.getParameterCount() != 0) continue;
                if (!m.getReturnType().equals(MC_CLASS)) continue;
                m.setAccessible(true);
                Object v = m.invoke(null);
                if (v != null) { MC_INSTANCE = v; break; }
            }
            if (MC_INSTANCE == null) {
                for (Field f : MC_CLASS.getDeclaredFields()) {
                    if (!java.lang.reflect.Modifier.isStatic(f.getModifiers())) continue;
                    if (!f.getType().equals(MC_CLASS)) continue;
                    f.setAccessible(true);
                    Object v = f.get(null);
                    if (v != null) { MC_INSTANCE = v; break; }
                }
            }
        } catch (Throwable ignored) {}
        if (MC_INSTANCE == null) return false;

        // 3. Locate the world, player and network handler fields.
        for (Field f : MC_CLASS.getDeclaredFields()) {
            String tn = f.getType().getName();
            String simple = f.getType().getSimpleName();
            if (F_WORLD  == null && (simple.contains("ClientWorld") || tn.endsWith("ClientWorld"))) F_WORLD = open(f);
            if (F_PLAYER == null && (simple.contains("ClientPlayerEntity") || simple.contains("LocalPlayer"))) F_PLAYER = open(f);
            if (F_NET_HANDLER == null && (simple.contains("ClientPlayNetworkHandler") || simple.contains("ClientPacketListener"))) F_NET_HANDLER = open(f);
        }
        return true;
    }

    private static Class<?> scanForMinecraftClass() {
        // Walk every already-loaded class via Instrumentation (preferred) or
        // scan a few likely class names.
        if (com.vanilla.agent.VanillaAgent.INSTRUMENTATION != null) {
            for (Class<?> c : com.vanilla.agent.VanillaAgent.INSTRUMENTATION.getAllLoadedClasses()) {
                if (matchesMinecraftShape(c)) return c;
            }
        }
        String[] guesses = {
                "net.minecraft.client.MinecraftClient",
                "net.minecraft.client.Minecraft",
                "net.minecraft.client.Minecraft$1"
        };
        for (String g : guesses) {
            try { return Class.forName(g, false, ClassLoader.getSystemClassLoader()); }
            catch (ClassNotFoundException ignored) {}
        }
        return null;
    }

    private static boolean matchesMinecraftShape(Class<?> c) {
        if (c.isInterface() || c.isArray() || c.isPrimitive()) return false;
        if (c.getName().startsWith("java.") || c.getName().startsWith("jdk.")) return false;
        if (c.getName().startsWith("com.vanilla")) return false;
        boolean hasSelfStatic = false;
        boolean hasWorldField = false;
        boolean hasPlayerField = false;
        try {
            for (Field f : c.getDeclaredFields()) {
                if (java.lang.reflect.Modifier.isStatic(f.getModifiers()) && f.getType().equals(c)) hasSelfStatic = true;
                String tn = f.getType().getSimpleName();
                if (tn.contains("ClientWorld")) hasWorldField = true;
                if (tn.contains("ClientPlayerEntity") || tn.contains("LocalPlayer")) hasPlayerField = true;
            }
        } catch (Throwable ignored) { return false; }
        return hasSelfStatic && hasWorldField && hasPlayerField;
    }

    private static Field open(Field f) { f.setAccessible(true); return f; }

    private static Object field(Field f, Object target) {
        if (f == null || target == null) return null;
        try { return f.get(target); } catch (IllegalAccessException e) { return null; }
    }

    // ---- shortcuts for modules ----

    public static List<Object> worldEntities() {
        Object w = world();
        if (w == null) return Collections.emptyList();
        try {
            // ClientWorld.getEntities() returns Iterable<Entity>
            Method m = findMethodReturning(w.getClass(), Iterable.class, "getEntities", "entities", "f_", "d");
            if (m == null) return Collections.emptyList();
            m.setAccessible(true);
            Object val = m.invoke(w);
            if (val == null) return Collections.emptyList();
            List<Object> out = new ArrayList<>();
            for (Object o : (Iterable<?>) val) out.add(o);
            return out;
        } catch (Throwable t) {
            return Collections.emptyList();
        }
    }

    public static double[] playerPos() {
        Object p = player();
        if (p == null) return new double[]{0,0,0};
        try {
            Method gx = p.getClass().getMethod("getX");
            Method gy = p.getClass().getMethod("getY");
            Method gz = p.getClass().getMethod("getZ");
            return new double[]{ (double) gx.invoke(p), (double) gy.invoke(p), (double) gz.invoke(p) };
        } catch (Throwable t) { return new double[]{0,0,0}; }
    }

    public static float[] playerRotation() {
        Object p = player();
        if (p == null) return new float[]{0,0};
        try {
            Method gy = p.getClass().getMethod("getYaw");
            Method gp = p.getClass().getMethod("getPitch");
            return new float[]{ (float) gy.invoke(p), (float) gp.invoke(p) };
        } catch (Throwable t) { return new float[]{0,0}; }
    }

    private static Method findMethodReturning(Class<?> cls, Class<?> returning, String... nameHints) {
        for (Class<?> c = cls; c != null && c != Object.class; c = c.getSuperclass()) {
            for (Method m : c.getDeclaredMethods()) {
                if (m.getParameterCount() != 0) continue;
                if (!returning.isAssignableFrom(m.getReturnType())) continue;
                for (String hint : nameHints) if (m.getName().contains(hint)) return m;
            }
        }
        return null;
    }
}
