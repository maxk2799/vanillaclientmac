package com.vanilla.setting;

import java.util.function.Function;

public abstract class Setting<T> {
    public final String name;
    protected T value;

    /** Optional risk predicate → warning text. UI renders a ⚠ when non-null. */
    private Function<T, String> warnFn;

    protected Setting(String name, T value) {
        this.name = name;
        this.value = value;
    }

    public T get() { return value; }
    public void set(T v) { this.value = v; }

    /** Attach a "flagged by anti-cheat above this" warning. Chainable. */
    public Setting<T> warn(Function<T, String> fn) { this.warnFn = fn; return this; }

    /** Non-null = UI shows a warning badge with this text. */
    public String warning() { return warnFn == null ? null : warnFn.apply(value); }

    public abstract String serialize();
    public abstract void deserialize(String raw);
}
