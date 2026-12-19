package com.vanilla.event.impl;

import com.vanilla.event.Event;

public final class UpdateEvent extends Event {
    public enum Phase { PRE, POST }
    public static final UpdateEvent PRE  = new UpdateEvent(Phase.PRE);
    public static final UpdateEvent POST = new UpdateEvent(Phase.POST);
    public final Phase phase;
    private UpdateEvent(Phase p) { this.phase = p; }
}
