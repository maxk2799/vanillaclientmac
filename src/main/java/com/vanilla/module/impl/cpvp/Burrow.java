package com.vanilla.module.impl.cpvp;

import com.vanilla.hook.MinecraftAccess;
import com.vanilla.hook.PacketHook;
import com.vanilla.module.Category;
import com.vanilla.module.Module;
import com.vanilla.util.Reflect;

/**
 * One-shot module: toggle it on and it tries to pop you into the block below
 * so you're surrounded on 4 sides. The classic trick is a slime/teleport
 * desync — we teleport-packet into our own feet block while placing obsidian
 * where our head was.
 */
public final class Burrow extends Module {

    @Override protected void onEnable() {
        execute();
        setEnabled(false); // one-shot
    }

    public Burrow() { super("Burrow", Category.CPVP, "Pop into the block under you"); }

    private void execute() {
        double[] pos = MinecraftAccess.playerPos();
        try {
            // teleport into own hitbox
            Class<?> cls = Class.forName("net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket$Full");
            Object pkt = cls.getConstructor(double.class, double.class, double.class,
                                            float.class, float.class, boolean.class)
                            .newInstance(Math.floor(pos[0]) + 0.5, Math.ceil(pos[1]),
                                         Math.floor(pos[2]) + 0.5,
                                         0f, 0f, true);
            PacketHook.sendRaw(pkt);
        } catch (Throwable ignored) {}
        placeObsidianAtFeet(pos);
    }

    private static void placeObsidianAtFeet(double[] pos) {
        int x = (int) Math.floor(pos[0]);
        int y = (int) Math.floor(pos[1]);
        int z = (int) Math.floor(pos[2]);
        try {
            Class<?> bp    = Class.forName("net.minecraft.util.math.BlockPos");
            Class<?> dir   = Class.forName("net.minecraft.util.math.Direction");
            Class<?> vec3d = Class.forName("net.minecraft.util.math.Vec3d");
            Class<?> bhr   = Class.forName("net.minecraft.util.hit.BlockHitResult");
            Class<?> hand  = Class.forName("net.minecraft.util.Hand");

            Object p = bp.getConstructor(int.class, int.class, int.class).newInstance(x, y, z);
            Object v = vec3d.getConstructor(double.class, double.class, double.class).newInstance(x+.5, y+.5, z+.5);
            Object up = dir.getField("UP").get(null);
            Object r  = bhr.getConstructor(vec3d, dir, bp, boolean.class).newInstance(v, up, p, false);
            Object mh = hand.getEnumConstants()[0];

            Object mc = MinecraftAccess.mc();
            Object im = Reflect.get(mc, "interactionManager");
            if (im != null) Reflect.call(im, "interactBlock",
                    new Class[]{ MinecraftAccess.player().getClass(), hand, bhr },
                    MinecraftAccess.player(), mh, r);
        } catch (Throwable ignored) {}
    }
}
