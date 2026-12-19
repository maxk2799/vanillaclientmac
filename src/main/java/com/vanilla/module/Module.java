package com.vanilla.module;

import com.vanilla.Vanilla;
import com.vanilla.setting.KeybindSetting;
import com.vanilla.setting.Setting;

import java.util.ArrayList;
import java.util.List;

public abstract class Module {
    public final String name;
    public final Category category;
    public final String description;
    protected final List<Setting<?>> settings = new ArrayList<>();
    protected final KeybindSetting bind = new KeybindSetting("bind", 0);
    private boolean enabled;

    protected Module(String name, Category category, String description) {
        this.name = name;
        this.category = category;
        this.description = description;
        settings.add(bind);
    }

    public final boolean isEnabled() { return enabled; }

    public final void toggle() { setEnabled(!enabled); }

    public final void setEnabled(boolean state) {
        if (state == enabled) return;
        if (state && !com.vanilla.auth.Vault.allow(name)) return; // sealed vault = no-op
        enabled = state;
        try { if (state) onEnable(); else onDisable(); }
        catch (Throwable t) {
            System.err.println("[vanilla] " + name + " toggle err: " + t);
            enabled = !state;
        }
    }

    public List<Setting<?>> settings() { return settings; }
    public KeybindSetting bind() { return bind; }

    protected void onEnable() {}
    protected void onDisable() {}

    protected <S extends Setting<?>> S add(S s) { settings.add(s); return s; }

    protected static com.vanilla.event.EventBus bus() { return Vanilla.EVENTS; }
}
