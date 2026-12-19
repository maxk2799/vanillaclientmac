package com.vanilla.util;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/** Minimal reflection sugar. Caches nothing on purpose — call sites that run
 *  on hot paths should cache the Field/Method themselves. */
public final class Reflect {

    public static Object get(Object o, String field) {
        if (o == null) return null;
        for (Class<?> c = o.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
            try {
                Field f = c.getDeclaredField(field);
                f.setAccessible(true);
                return f.get(o);
            } catch (NoSuchFieldException ignored) {
            } catch (IllegalAccessException e) { return null; }
        }
        return null;
    }

    public static Object call(Object o, String name, Class<?>[] types, Object... args) {
        if (o == null) return null;
        // 1) exact signature match walking the class hierarchy
        for (Class<?> c = o.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
            try {
                Method m = c.getDeclaredMethod(name, types);
                m.setAccessible(true);
                return m.invoke(o, args);
            } catch (NoSuchMethodException ignored) {
            } catch (Exception e) { return null; }
        }
        // 2) by name + arg count (helps when args are subclasses of the formal
        //    param type — frequent in Minecraft reflection, e.g. ClientPlayerEntity
        //    into a method declared for PlayerEntity)
        int arity = types == null ? 0 : types.length;
        for (Class<?> c = o.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
            for (Method m : c.getDeclaredMethods()) {
                if (!m.getName().equals(name)) continue;
                if (m.getParameterCount() != arity) continue;
                try { m.setAccessible(true); return m.invoke(o, args); }
                catch (Exception ignored) { /* try next */ }
            }
        }
        return null;
    }

    public static Object callAny(Object o, String... names) {
        if (o == null) return null;
        for (Class<?> c = o.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
            for (Method m : c.getDeclaredMethods()) {
                if (m.getParameterCount() != 0) continue;
                for (String n : names) {
                    if (m.getName().equals(n)) {
                        try { m.setAccessible(true); return m.invoke(o); }
                        catch (Exception e) { return null; }
                    }
                }
            }
        }
        return null;
    }
}
