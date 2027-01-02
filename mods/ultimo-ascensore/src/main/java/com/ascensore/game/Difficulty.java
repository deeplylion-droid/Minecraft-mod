package com.ascensore.game;

/** How hard it is: see {@link Tension} for how it follows who plays. */
public enum Difficulty {
    FACILE("facile", 6.0, 3.0, 2.9, 2.2, 1.2, 0.0048),
    NORMALE("normale", 4.6, 2.2, 2.05, 1.5, 0.70, 0.0064),
    DIFFICILE("difficile", 3.7, 1.7, 1.75, 1.3, 0.58, 0.0076);

    public final String id;
    /** Seconds to pull the lever for one player alone, at the top and at the bottom of the building. */
    private final double first;
    private final double last;
    /** How many times their usual reaction they are given, at the top and at the bottom. */
    private final double calm;
    private final double tight;
    /** Never less than this. */
    final double least;
    /** How strong the fingers between the doors are ({@link Grip}). */
    final double grip;

    Difficulty(String id, double first, double last, double calm, double tight, double least, double grip) {
        this.id = id;
        this.first = first;
        this.last = last;
        this.calm = calm;
        this.tight = tight;
        this.least = least;
        this.grip = grip;
    }

    private static double at(double a, double b, double p) {
        return a + (b - a) * Math.pow(Math.min(1.0, Math.max(0.0, p)), 0.75);
    }

    /** Seconds between seeing what it is and the last moment to pull the lever, for one player, at a progress from 0 (top floor) to 1 (floor 2). */
    double alone(double p) {
        return at(this.first, this.last, p);
    }

    double reactions(double p) {
        return at(this.calm, this.tight, p);
    }

    public static Difficulty of(String id) {
        for (Difficulty d : values()) {
            if (d.id.equals(id)) {
                return d;
            }
        }
        return NORMALE;
    }
}
