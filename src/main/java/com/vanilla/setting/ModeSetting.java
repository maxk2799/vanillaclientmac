package com.vanilla.setting;

import java.util.Arrays;
import java.util.List;

public final class ModeSetting extends Setting<String> {
    public final List<String> modes;
    public ModeSetting(String name, String def, String... modes) {
        super(name, def);
        this.modes = Arrays.asList(modes);
    }
    public boolean is(String m) { return value.equalsIgnoreCase(m); }
    public void cycle() {
        int i = modes.indexOf(value);
        value = modes.get((i + 1) % modes.size());
    }
    @Override public String serialize() { return value; }
    @Override public void deserialize(String raw) { if (modes.contains(raw)) value = raw; }
}
