package com.vanilla.module.impl.misc;

import com.vanilla.Vanilla;
import com.vanilla.module.Category;
import com.vanilla.module.Module;

/**
 * Surfaces the key system in the module list so the user can see its state
 * without opening a config file. Toggling just re-reads the cache; the real
 * activation lives behind KeySystem.ACTIVE.
 */
public final class KeyAuth extends Module {
    public KeyAuth() { super("KeyAuth", Category.MISC, "Key system status (inactive)"); }

    @Override
    protected void onEnable() {
        Vanilla.KEYSYSTEM.loadQuiet();
        System.out.println("[vanilla] key tier=" + Vanilla.KEYSYSTEM.tier()
                + " valid=" + Vanilla.KEYSYSTEM.isValid());
        setEnabled(false); // informational one-shot
    }
}
