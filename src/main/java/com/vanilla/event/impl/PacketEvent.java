package com.vanilla.event.impl;

import com.vanilla.event.Event;

public final class PacketEvent extends Event {
    public enum Direction { INCOMING, OUTGOING }
    public final Direction direction;
    public final Object packet;
    public PacketEvent(Direction d, Object packet) {
        this.direction = d;
        this.packet = packet;
    }
}
