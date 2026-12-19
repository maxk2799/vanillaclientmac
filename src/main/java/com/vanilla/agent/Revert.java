package com.vanilla.agent;

import java.lang.instrument.ClassDefinition;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Supports the kill feature. For every class we patched we stashed the
 * original bytecode; on revert we feed those bytes back through the
 * Instrumentation API's redefineClasses path, which replaces the active
 * bytecode of an already-loaded class without reloading it.
 */
public final class Revert {

    public static void revertAll() throws Exception {
        if (VanillaAgent.INSTRUMENTATION == null) return;
        List<ClassDefinition> defs = new ArrayList<>();
        for (Map.Entry<String, byte[]> e : Transformer.ORIGINALS.entrySet()) {
            String binary = e.getKey().replace('/', '.');
            try {
                Class<?> c = Class.forName(binary, false, ClassLoader.getSystemClassLoader());
                defs.add(new ClassDefinition(c, e.getValue()));
            } catch (ClassNotFoundException ignored) {
                // class never got loaded — nothing to revert
            }
        }
        if (!defs.isEmpty()) {
            VanillaAgent.INSTRUMENTATION.redefineClasses(defs.toArray(new ClassDefinition[0]));
            System.out.println("[vanilla] reverted " + defs.size() + " class(es)");
        }
        Transformer.ORIGINALS.clear();
    }
}
