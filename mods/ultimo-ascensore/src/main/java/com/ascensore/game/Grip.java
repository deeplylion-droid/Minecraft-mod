package com.ascensore.game;

/**
 * Fingers between the doors: how fast they pull them open, and how much a pull of the lever takes back. Who runs to the lever wins in five to ten seconds; if half of them stand
 * and look, it gets in. No classes of Minecraft here: it is tried by itself with groups of players.
 */
public final class Grip {
    private Grip() {
    }

    /** How open the doors are when the fingers get in, and when there is nothing left to do (straight line). */
    public static final float START = 0.22F;
    public static final float LOST = 0.60F;
    /** From here on, the wider the gap the less strength it has: who was far from the lever has the time to get there. */
    public static final double WIDE = 0.38;
    private static final double WEAKEST = 0.5;
    /** Ticks after which it gets tired, and how long until it has hardly any strength left. */
    public static final int TIRED = 170;
    private static final double TIRING = 160.0;

    /** How much the doors open in a tick. */
    public static double push(Difficulty d, int players, int age, double line) {
        double tired = Math.max(0.25, 1.0 - Math.max(0, age - TIRED) / TIRING);
        double wide = 1.0 - (1.0 - WEAKEST) * Math.min(1.0, Math.max(0.0, (line - WIDE) / (LOST - WIDE)));
        return d.grip * (1.0 + 0.10 * (Math.max(1, players) - 1)) * tired * wide;
    }

    /** What one pull of the lever takes back: the more they are, the less each of them counts, so that more than one must help. */
    public static float pull(int players) {
        return (float) (0.032 / Math.pow(Math.max(1, players), 0.88) + 0.002);
    }
}
