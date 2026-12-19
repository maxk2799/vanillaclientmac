package com.vanilla.setting;

public final class NumberSetting extends Setting<Double> {
    public final double min, max, step;
    /** Soft safety threshold — values at/above trigger the warning predicate.
     *  Convenience constructor path below; manual warnings via .warn(...) still work. */
    public NumberSetting(String name, double def, double min, double max, double step) {
        super(name, def);
        this.min = min; this.max = max; this.step = step;
    }
    public double asDouble() { return value; }
    public float  asFloat()  { return value.floatValue(); }
    public int    asInt()    { return value.intValue(); }

    /** Convenience: warn when value > safeMax. */
    public NumberSetting warnAbove(double safeMax, String msg) {
        warn(v -> v != null && v > safeMax ? msg : null);
        return this;
    }

    @Override public String serialize() { return value.toString(); }
    @Override public void deserialize(String raw) {
        try { value = Math.min(max, Math.max(min, Double.parseDouble(raw))); } catch (Exception ignored) {}
    }
}
