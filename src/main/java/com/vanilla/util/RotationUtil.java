package com.vanilla.util;

/** Yaw/pitch math for silent-rotation modules. Kept standalone so it can be
 *  unit-tested without an MC runtime. */
public final class RotationUtil {

    public static float[] faceTarget(double ex, double ey, double ez,
                                     double tx, double ty, double tz) {
        double dx = tx - ex, dy = ty - ey, dz = tz - ez;
        double hyp = Math.sqrt(dx*dx + dz*dz);
        float yaw   = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
        float pitch = (float) -Math.toDegrees(Math.atan2(dy, hyp));
        return new float[]{ wrap(yaw), clampPitch(pitch) };
    }

    public static float wrap(float yaw) {
        yaw %= 360f;
        if (yaw >= 180f) yaw -= 360f;
        if (yaw < -180f) yaw += 360f;
        return yaw;
    }

    public static float clampPitch(float p) {
        if (p > 90f) return 90f;
        if (p < -90f) return -90f;
        return p;
    }

    public static float smooth(float cur, float target, float maxStep) {
        float d = wrap(target - cur);
        if (d > maxStep) d = maxStep;
        if (d < -maxStep) d = -maxStep;
        return wrap(cur + d);
    }

    public static double dist3(double ax, double ay, double az, double bx, double by, double bz) {
        double dx = ax-bx, dy = ay-by, dz = az-bz;
        return Math.sqrt(dx*dx + dy*dy + dz*dz);
    }
}
