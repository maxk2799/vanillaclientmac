package com.vanilla.event.impl;

import com.vanilla.event.Event;

public final class RenderEvent extends Event {
    public static final RenderEvent INSTANCE = new RenderEvent();
    private RenderEvent() {}
}
