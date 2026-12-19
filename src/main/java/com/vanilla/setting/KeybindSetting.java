package com.vanilla.setting;

public final class KeybindSetting extends Setting<Integer> {
    public KeybindSetting(String name, int defGlfwKey) { super(name, defGlfwKey); }
    public int key() { return value; }
    @Override public String serialize() { return value.toString(); }
    @Override public void deserialize(String raw) { try { value = Integer.parseInt(raw); } catch (Exception ignored) {} }
}
