package com.vanilla.setting;

public final class BooleanSetting extends Setting<Boolean> {
    public BooleanSetting(String name, boolean def) { super(name, def); }

    /** Convenience: warn when the value equals the "risky" state. */
    public BooleanSetting warnWhen(boolean riskyState, String msg) {
        warn(v -> v != null && v == riskyState ? msg : null);
        return this;
    }

    @Override public String serialize() { return value.toString(); }
    @Override public void deserialize(String raw) { value = Boolean.parseBoolean(raw); }
}
