package com.vanilla.event;

public abstract class Event {
    private boolean cancelled;
    public final boolean isCancelled() { return cancelled; }
    public final void cancel() { cancelled = true; }
}
