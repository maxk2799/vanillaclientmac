package com.vanilla.util;

/**
 * Centralised version-sensitive strings. Shape-based detection means we
 * almost never need the raw obfuscated names, but a handful of packet
 * classes (EntityVelocityUpdateS2CPacket in particular) are easiest to
 * recognise by class simple name. Entries here are substring matches.
 */
public final class Mapper {

    // packet classes
    public static final String[] VELOCITY_PACKET = {
            "EntityVelocityUpdateS2CPacket",
            "SPacketEntityVelocity",
            "ClientboundSetEntityMotionPacket"
    };
    public static final String[] EXPLOSION_PACKET = {
            "ExplosionS2CPacket",
            "SPacketExplosion",
            "ClientboundExplodePacket"
    };
    public static final String[] HIT_PACKET = {
            "PlayerInteractEntityC2SPacket",
            "CPacketUseEntity",
            "ServerboundInteractPacket"
    };
    public static final String[] USE_ITEM_PACKET = {
            "PlayerInteractItemC2SPacket",
            "ServerboundUseItemPacket"
    };
    public static final String[] PLACE_BLOCK_PACKET = {
            "PlayerInteractBlockC2SPacket",
            "ServerboundUseItemOnPacket"
    };
    public static final String[] SWING_PACKET = {
            "HandSwingC2SPacket",
            "CPacketAnimation",
            "ServerboundSwingPacket"
    };

    public static boolean is(Object packet, String[] candidates) {
        if (packet == null) return false;
        String n = packet.getClass().getSimpleName();
        for (String c : candidates) if (n.equals(c)) return true;
        return false;
    }
}
