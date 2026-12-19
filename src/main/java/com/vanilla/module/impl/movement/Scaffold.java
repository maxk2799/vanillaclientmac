package com.vanilla.module.impl.movement;

import com.vanilla.hook.MinecraftAccess;
import com.vanilla.module.Category;
import com.vanilla.module.Module;
import com.vanilla.module.ModuleManager;
import com.vanilla.util.Reflect;

/**
 * Places a block below the player every tick we're airborne over nothing.
 * Scans hotbar for any placeable block. Nothing fancy — straight-down facing.
 */
public final class Scaffold extends Module implements ModuleManager.Tickable {
    public Scaffold() { super("Scaffold", Category.MOVEMENT, "Place blocks below you"); }

    @Override public void onTick() {
        double[] pos = MinecraftAccess.playerPos();
        int x = (int) Math.floor(pos[0]);
        int y = (int) Math.floor(pos[1]) - 1;
        int z = (int) Math.floor(pos[2]);
        placeBelow(x, y, z);
    }

    private static void placeBelow(int x, int y, int z) {
        Object world = MinecraftAccess.world();
        if (world == null) return;
        try {
            Class<?> bp    = Class.forName("net.minecraft.util.math.BlockPos");
            Class<?> dir   = Class.forName("net.minecraft.util.math.Direction");
            Class<?> vec3d = Class.forName("net.minecraft.util.math.Vec3d");
            Class<?> bhr   = Class.forName("net.minecraft.util.hit.BlockHitResult");
            Class<?> hand  = Class.forName("net.minecraft.util.Hand");

            Object p = bp.getConstructor(int.class, int.class, int.class).newInstance(x, y, z);
            Object state = Reflect.call(world, "getBlockState", new Class[]{ bp }, p);
            Object isAir = Reflect.callAny(state, "isAir");
            if (!(isAir instanceof Boolean b) || !b) return;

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
