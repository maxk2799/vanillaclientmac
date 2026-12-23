package com.vanilla.module.impl.misc;

import com.vanilla.module.Category;
import com.vanilla.module.Module;

/**
 * KeyAuth module - shows key status (removed from main client).
 */
public final class KeyAuth extends Module {

    public KeyAuth() { super("KeyAuth", Category.MISC, "Key authentication status"); }

    @Override protected void onEnable() {
        System.out.println("[vanilla] KeyAuth enabled - key system removed");
    }

    @Override protected void onDisable() {
        System.out.println("[vanilla] KeyAuth disabled");
    }
}
