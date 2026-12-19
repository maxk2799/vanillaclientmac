package com.vanilla.setting;

import java.util.Arrays;
import java.util.List;
import java.util.function.Function;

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

    /** Warn when the current mode is one of the risky ones. */
    public ModeSetting warnModes(String msg, String... riskyModes) {
        List<String> risky = Arrays.asList(riskyModes);
        super.warn(v -> v != null && risky.contains(v) ? msg : null);
        return this;
    }

    @Override public ModeSetting warn(Function<String, String> fn) { super.warn(fn); return this; }

    @Override public String serialize() { return value; }
    @Override public void deserialize(String raw) { if (modes.contains(raw)) value = raw; }
}
