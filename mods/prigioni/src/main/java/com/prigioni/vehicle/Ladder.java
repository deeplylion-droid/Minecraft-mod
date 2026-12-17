package com.prigioni.vehicle;

/**
 * The fire truck's ladder, as the model is made (Blockbench pixels: +x = the truck's right side, y up, -z = the
 * front): the turntable turns towards the fire, the ladder rises, the water cannon at its tip looks down. The
 * renderer poses the model with these numbers and the water jet starts where they put the cannon's mouth.
 * No Minecraft classes: plain numbers.
 */
public final class Ladder {
    private Ladder() {
    }

    /** How high the ladder rises when it sprays (radians; the model allows 0..75 degrees). */
    public static final float RAISE = 0.785F;
    /** The water cannon turned down from the ladder (radians), so the jet leaves about 20 degrees under the horizon. */
    public static final float AIM = 1.13F;

    private static final double[] BASE = {0.0, 44.0, 52.0};
    private static final double[] HINGE = {0.0, 55.0, 54.0};
    private static final double[] NOZZLE = {0.0, 58.6, -49.5};
    private static final double[] MOUTH = {0.0, 58.7, -57.0};

    /**
     * Where the water leaves, in the truck's frame: {right, up, forward} in blocks from its feet, with the
     * turntable turned {@code relYawDeg} degrees from the heading (positive = to the right, like a head's yaw) and
     * the ladder raised by the fraction {@code raise} (0 = lying on the cab, 1 = spraying).
     */
    public static double[] mouth(float relYawDeg, float raise) {
        double theta = RAISE * raise;
        double alpha = AIM * raise;
        // the mouth around the cannon's pivot, the cannon turned down (Blockbench rx = -alpha)
        double[] p = rotX(sub(MOUTH, NOZZLE), -alpha);
        // around the hinge, the ladder raised (Blockbench rx = +theta)
        p = rotX(add(p, sub(NOZZLE, HINGE)), theta);
        // around the turntable, turned (Blockbench ry = -yaw)
        p = rotY(add(p, sub(HINGE, BASE)), -Math.toRadians(relYawDeg));
        p = add(p, BASE);
        return new double[]{p[0] / 16.0, p[1] / 16.0, -p[2] / 16.0};
    }

    private static double[] sub(double[] a, double[] b) {
        return new double[]{a[0] - b[0], a[1] - b[1], a[2] - b[2]};
    }

    private static double[] add(double[] a, double[] b) {
        return new double[]{a[0] + b[0], a[1] + b[1], a[2] + b[2]};
    }

    private static double[] rotX(double[] v, double a) {
        double c = Math.cos(a);
        double s = Math.sin(a);
        return new double[]{v[0], v[1] * c - v[2] * s, v[1] * s + v[2] * c};
    }

    private static double[] rotY(double[] v, double a) {
        double c = Math.cos(a);
        double s = Math.sin(a);
        return new double[]{v[0] * c + v[2] * s, v[1], -v[0] * s + v[2] * c};
    }
}
