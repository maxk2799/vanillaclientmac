package com.vanilla.module.impl.cpvp;

import com.vanilla.hook.MinecraftAccess;
import com.vanilla.module.Category;
import com.vanilla.module.Module;
import com.vanilla.module.ModuleManager;
import com.vanilla.util.Reflect;

/**
 * Auto-places obsidian on the four horizontal faces of the player's foot
 * block. Keeps a ring up so crystals can't be set flush. Re-places anything
 * broken on next tick.
 */
public final class Surround extends Module implements ModuleManager.Tickable {

    public Surround() { super("Surround", Category.CPVP, "Keep an obsidian ring at your feet"); }

    @Override
    public void onTick() {
        double[] pos = MinecraftAccess.playerPos();
        int px = (int) Math.floor(pos[0]);
        int py = (int) Math.floor(pos[1]) - 1;
        int pz = (int) Math.floor(pos[2]);

        int[][] offsets = { {1,0},{-1,0},{0,1},{0,-1} };
        for (int[] o : offsets) placeIfAir(px + o[0], py + 1, pz + o[1]);
    }

    private void placeIfAir(int x, int y, int z) {
        Object world = MinecraftAccess.world();
        if (world == null) return;
        try {
            Class<?> bp = Class.forName("net.minecraft.util.math.BlockPos");
            Object pos = bp.getConstructor(int.class, int.class, int.class).newInstance(x, y, z);
            Object state = Reflect.call(world, "getBlockState", new Class[]{ bp }, pos);
            Object isAir = Reflect.callAny(state, "isAir");
            if (!(isAir instanceof Boolean b) || !b) return;

            Class<?> dir   = Class.forName("net.minecraft.util.math.Direction");
            Class<?> vec3d = Class.forName("net.minecraft.util.math.Vec3d");
            Class<?> bhr   = Class.forName("net.minecraft.util.hit.BlockHitResult");
            Class<?> hand  = Class.forName("net.minecraft.util.Hand");

            Object hit = vec3d.getConstructor(double.class, double.class, double.class)
                              .newInstance(x + .5, y, z + .5);
            Object up  = dir.getField("UP").get(null);
            Object r   = bhr.getConstructor(vec3d, dir, bp, boolean.class).newInstance(hit, up, pos, false);
            Object mh  = hand.getEnumConstants()[0];

            Object mc  = MinecraftAccess.mc();
            Object im  = Reflect.get(mc, "interactionManager");
            if (im == null) return;
            Reflect.call(im, "interactBlock",
                    new Class[]{ MinecraftAccess.player().getClass(), hand, bhr },
                    MinecraftAccess.player(), mh, r);
        } catch (Throwable ignored) {}
    }
}
