package com.vanilla.util;

import java.util.Random;

/**
 * Smooth aim driver. Modern anti-cheats (Grim, Intave) flag:
 *   - any rotation delta > ~90° per tick as a "snap"
 *   - perfect precision alignment with a hitbox center
 *   - gcd-detectable fixed-step rotations
 *
 * HumanRotate turns a target yaw/pitch into a *trajectory* of partial
 * steps across several ticks, with:
 *   - speed proportional to the remaining angle (ease-out curve)
 *   - acceleration cap per tick (prevents snaps on target switch)
 *   - sub-pixel noise so consecutive rotations never land on the exact
 *     same delta (breaks gcd signature checks)
 *   - small random offset into the hitbox so we aim at a region, not
 *     the center pixel
 *
 * Usage per tick (while a target is live):
 *    float[] step = rot.step(currentYaw, currentPitch, targetYaw, targetPitch);
 *    sendSilentRotation(step[0], step[1]);
 */
public final class HumanRotate {

    private final Random rng = new Random();

    /** Soft cap on how far we move per tick. */
    private final float maxStepDeg;
    /** Fraction of remaining angle we travel each tick (ease-out). */
    private final float easeFactor;
    /** Random hitbox offset (world-space) drifts per lock, not per tick. */
    private double offsetX, offsetY, offsetZ;
    private long   offsetSetAt = 0L;

    public HumanRotate(float maxStepDeg, float easeFactor) {
        this.maxStepDeg = maxStepDeg;
        this.easeFactor = Math.max(0.1f, Math.min(0.95f, easeFactor));
        rerollOffset();
    }

    public float[] step(float curYaw, float curPitch, float targetYaw, float targetPitch) {
        float dYaw   = wrap(targetYaw - curYaw);
        float dPitch = targetPitch - curPitch;

        // ease-out fraction then clamp to maxStep
        float stepYaw   = (float) (dYaw   * easeFactor + rng.nextGaussian() * 0.15);
        float stepPitch = (float) (dPitch * easeFactor + rng.nextGaussian() * 0.10);
        stepYaw   = clamp(stepYaw,   -maxStepDeg, maxStepDeg);
        stepPitch = clamp(stepPitch, -maxStepDeg * 0.6f, maxStepDeg * 0.6f);

        return new float[]{ wrap(curYaw + stepYaw), clamp(curPitch + stepPitch, -89f, 89f) };
    }

    /** Called per target-lock. Produces a drift inside the hitbox so we aim
     *  at a region (shoulder, chest, head) rather than the exact center. */
    public double[] hitboxOffset() {
        if (System.currentTimeMillis() - offsetSetAt > 350) rerollOffset();
        return new double[]{ offsetX, offsetY, offsetZ };
    }

    private void rerollOffset() {
        offsetX = (rng.nextDouble() - 0.5) * 0.4;
        offsetY = 1.0 + (rng.nextDouble() - 0.5) * 0.5;   // around chest
        offsetZ = (rng.nextDouble() - 0.5) * 0.4;
        offsetSetAt = System.currentTimeMillis();
    }

    public static float wrap(float yaw) {
        yaw %= 360f;
        if (yaw >= 180f) yaw -= 360f;
        if (yaw < -180f) yaw += 360f;
        return yaw;
    }

    public static float clamp(float v, float lo, float hi) {
        return v < lo ? lo : (v > hi ? hi : v);
    }

    /** True if we're basically on target (delta < 1.5°). */
    public static boolean onTarget(float curYaw, float curPitch, float tYaw, float tPitch) {
        return Math.abs(wrap(tYaw - curYaw)) < 1.5f && Math.abs(tPitch - curPitch) < 1.5f;
    }
}
