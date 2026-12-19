package com.vanilla.setting;

import java.util.function.Function;

public final class BooleanSetting extends Setting<Boolean> {
    public BooleanSetting(String name, boolean def) { super(name, def); }

    public BooleanSetting warnWhen(boolean riskyState, String msg) {
        super.warn(v -> v != null && v == riskyState ? msg : null);
        return this;
    }

    @Override public BooleanSetting warn(Function<Boolean, String> fn) { super.warn(fn); return this; }

    @Override public String serialize() { return value.toString(); }
    @Override public void deserialize(String raw) { value = Boolean.parseBoolean(raw); }
}
