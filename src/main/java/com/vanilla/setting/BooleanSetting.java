package com.vanilla.setting;

public final class BooleanSetting extends Setting<Boolean> {
    public BooleanSetting(String name, boolean def) { super(name, def); }
    @Override public String serialize() { return value.toString(); }
    @Override public void deserialize(String raw) { value = Boolean.parseBoolean(raw); }
}
