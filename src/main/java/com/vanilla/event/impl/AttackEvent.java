package com.vanilla.event.impl;

import com.vanilla.event.Event;

public final class AttackEvent extends Event {
    public final Object target;
    public AttackEvent(Object target) { this.target = target; }
}
