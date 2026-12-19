package com.vanilla.setting;

import java.util.function.Function;

public final class NumberSetting extends Setting<Double> {
    public final double min, max, step;
    public NumberSetting(String name, double def, double min, double max, double step) {
        super(name, def);
        this.min = min; this.max = max; this.step = step;
    }
    public double asDouble() { return value; }
    public float  asFloat()  { return value.floatValue(); }
    public int    asInt()    { return value.intValue(); }

    /** Convenience: warn when value > safeMax. */
    public NumberSetting warnAbove(double safeMax, String msg) {
        super.warn(v -> v != null && v > safeMax ? msg : null);
        return this;
    }

    // covariant return so .warn(...) is still fluent with NumberSetting
    @Override public NumberSetting warn(Function<Double, String> fn) { super.warn(fn); return this; }

    @Override public String serialize() { return value.toString(); }
    @Override public void deserialize(String raw) {
        try { value = Math.min(max, Math.max(min, Double.parseDouble(raw))); } catch (Exception ignored) {}
    }
}
