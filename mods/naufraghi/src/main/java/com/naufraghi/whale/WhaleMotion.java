package com.naufraghi.whale;

/**
 * How a whale moves, in pure numbers: the server uses them to know where the whale is and when things
 * happen, every client to draw it. The entity itself only travels along the surface; the height of the
 * body, its pitch and its roll come from here, from the act and its age, so they are the same for
 * everybody and need no packets.
 *
 * Heights are those of the body's middle (the thickest point), in blocks from the sea's surface, for a
 * grown whale; a calf uses the same numbers times {@link #CALF}.
 */
public final class WhaleMotion {
    private WhaleMotion() {
    }

    public static final int SWIM = 0;
    public static final int BLOW = 1;
    public static final int FLUKE = 2;
    public static final int BREACH = 3;
    public static final int SLAP = 4;
    /** Travelling out of sight, far under. */
    public static final int DEEP = 5;
    /** Coming back up from there, mouth open. */
    public static final int RISE = 6;

    /** The body in blocks (the model: 232 px long, 50 tall, 52 wide). */
    public static final float LENGTH = 14.5F;
    public static final float HEIGHT = 3.1F;
    public static final float WIDTH = 3.25F;
    /** From the thickest point (the model's origin) to the tip of the snout and to the end of the flukes. */
    public static final float SNOUT = 5.2F;
    public static final float TAIL = 9.3F;
    /** The middle of the body when it swims with its back awash, and when it travels deep. */
    public static final float CRUISE = -1.2F;
    public static final float DEPTH = -9.5F;
    public static final float CALF = 0.45F;
    /** Blocks a tick. */
    public static final float CRUISE_SPEED = 0.12F;

    public static final int BLOW_TICKS = 60;
    /** The spout: from this tick, for this long. */
    public static final int BLOW_SPOUT = 20;
    public static final int BLOW_SPOUT_TICKS = 16;

    public static final int SLAP_TICKS = 100;
    /** Lying on its side by this tick, upright again from this one. */
    public static final int SLAP_DOWN = 22;
    public static final int SLAP_UP = 84;
    public static final float SLAP_ROLL = 78.0F;

    public static final int FLUKE_TICKS = 80;
    /** The flukes are at their highest; they slide under. */
    public static final int FLUKE_HIGH = 40;
    public static final int FLUKE_UNDER = 68;

    public static final int RISE_TICKS = 44;

    public static final int BREACH_TICKS = 112;
    /** The dive ends and the climb begins. */
    public static final int BREACH_CLIMB = 28;
    /** The snout breaks the surface (the roar of water starts here). */
    public static final int BREACH_HEAD_OUT = 40;
    /** The push ends: from here it flies. */
    public static final float BREACH_EXIT = 42.2F;
    /** Whoever was holding on is thrown. */
    public static final int BREACH_THROW = 48;
    /** The body comes down on the water. */
    public static final int BREACH_CRASH = 66;
    private static final float BREACH_PUSH = 0.0347F;
    private static final float BREACH_G = 0.0776F;
    private static final float BREACH_EXIT_C = DEPTH + BREACH_PUSH * (BREACH_EXIT - BREACH_CLIMB) * (BREACH_EXIT - BREACH_CLIMB);
    private static final float BREACH_EXIT_V = 2.0F * BREACH_PUSH * (BREACH_EXIT - BREACH_CLIMB);
    private static final float BREACH_CRASH_C = flight(BREACH_CRASH - BREACH_EXIT);
    private static final float BREACH_CRASH_V = BREACH_EXIT_V - BREACH_G * (BREACH_CRASH - BREACH_EXIT);
    private static final float BREACH_DAMP = 0.14F;

    private static final float[] BREACH_PITCH_T = {0, 10, 20, 28, 36, 46, 56, 66, 80};
    private static final float[] BREACH_PITCH = {0, -28, -14, 28, 64, 64, 36, 6, 0};
    private static final float[] FLUKE_T = {0, 18, 40, 62, 80};
    private static final float[] FLUKE_C = {CRUISE, CRUISE + 0.45F, CRUISE - 0.7F, -4.4F, DEPTH};
    private static final float[] FLUKE_PITCH = {0, 4, -24, -34, -18};
    private static final float[] RISE_T = {0, 16, 30, 44};
    private static final float[] RISE_C = {DEPTH, -4.0F, CRUISE + 0.9F, CRUISE};
    private static final float[] RISE_PITCH = {14, 30, 16, 0};

    /** How long an act lasts (ticks); the ones without an end give a very long time. */
    public static int length(int act) {
        return switch (act) {
            case BLOW -> BLOW_TICKS;
            case FLUKE -> FLUKE_TICKS;
            case BREACH -> BREACH_TICKS;
            case SLAP -> SLAP_TICKS;
            case RISE -> RISE_TICKS;
            default -> Integer.MAX_VALUE;
        };
    }

    private static float flight(float t) {
        return BREACH_EXIT_C + BREACH_EXIT_V * t - 0.5F * BREACH_G * t * t;
    }

    /** The height of the middle of the body from the sea's surface. */
    public static float centre(int act, float age) {
        switch (act) {
            case BLOW:
                return CRUISE + 0.5F * bell(age, 18, 40, BLOW_TICKS);
            case SLAP:
                return CRUISE + 0.3F * bell(age, SLAP_DOWN, SLAP_UP, SLAP_TICKS);
            case FLUKE:
                return age >= FLUKE_TICKS ? DEPTH : curve(FLUKE_T, FLUKE_C, age);
            case DEEP:
                return DEPTH;
            case RISE:
                return age >= RISE_TICKS ? CRUISE : curve(RISE_T, RISE_C, age);
            case BREACH: {
                if (age < BREACH_CLIMB) {
                    return CRUISE + (DEPTH - CRUISE) * smooth(age / BREACH_CLIMB);
                }
                if (age < BREACH_EXIT) {
                    float t = age - BREACH_CLIMB;
                    return DEPTH + BREACH_PUSH * t * t;
                }
                if (age < BREACH_CRASH) {
                    return flight(age - BREACH_EXIT);
                }
                if (age >= BREACH_TICKS) {
                    return CRUISE;
                }
                // it goes under with the speed it came down with, and floats back up
                float t = age - BREACH_CRASH;
                float a = BREACH_CRASH_C - CRUISE;
                float b = BREACH_CRASH_V + BREACH_DAMP * a;
                float off = (a + b * t) * (float) Math.exp(-BREACH_DAMP * t);
                return CRUISE + off * (1.0F - smooth((age - (BREACH_TICKS - 12)) / 12.0F));
            }
            default:
                return CRUISE;
        }
    }

    /** Nose up (degrees). */
    public static float pitch(int act, float age) {
        return switch (act) {
            case BLOW -> 5.0F * bell(age, 18, 40, BLOW_TICKS);
            case FLUKE -> age >= FLUKE_TICKS ? 0.0F : curve(FLUKE_T, FLUKE_PITCH, age);
            case RISE -> age >= RISE_TICKS ? 0.0F : curve(RISE_T, RISE_PITCH, age);
            case BREACH -> age >= 80.0F ? 0.0F : curve(BREACH_PITCH_T, BREACH_PITCH, age);
            default -> 0.0F;
        };
    }

    /** Turned about its own length (degrees): the side with the left flipper comes up. */
    public static float roll(int act, float age) {
        switch (act) {
            case SLAP:
                return SLAP_ROLL * bell(age, SLAP_DOWN, SLAP_UP, SLAP_TICKS);
            case BREACH:
                if (age < 44.0F) {
                    return 0.0F;
                }
                if (age < BREACH_CRASH) {
                    return 165.0F * smooth((age - 44.0F) / (BREACH_CRASH - 44.0F));
                }
                if (age < 94.0F) {
                    return 165.0F + 195.0F * smooth((age - BREACH_CRASH) / (94.0F - BREACH_CRASH));
                }
                return 0.0F;
            default:
                return 0.0F;
        }
    }

    /** How fast it travels along its way (blocks a tick). */
    public static float speed(int act, float age) {
        switch (act) {
            case BLOW:
                return 0.07F;
            case SLAP:
                return 0.035F;
            case FLUKE:
                return 0.1F;
            case DEEP:
                return 0.2F;
            case RISE:
                return 0.14F;
            case BREACH:
                if (age < BREACH_CLIMB) {
                    return 0.14F;
                }
                if (age < BREACH_EXIT) {
                    return 0.14F + 0.28F * (age - BREACH_CLIMB) / (BREACH_EXIT - BREACH_CLIMB);
                }
                if (age < BREACH_CRASH) {
                    return 0.42F - 0.06F * (age - BREACH_EXIT) / (BREACH_CRASH - BREACH_EXIT);
                }
                if (age < 80.0F) {
                    return 0.36F - 0.3F * (age - BREACH_CRASH) / (80.0F - BREACH_CRASH);
                }
                return 0.06F + 0.06F * Math.min(1.0F, (age - 80.0F) / (BREACH_TICKS - 80.0F));
            default:
                return CRUISE_SPEED;
        }
    }

    /** The slow breathing of the sea under it (blocks), the same for every act so nothing jumps. */
    public static float bob(float time) {
        return (float) Math.sin(time * 0.045F) * 0.1F;
    }

    /**
     * Where the breach animation of the model is (seconds) at this age of the act: its second 1.0 is the
     * moment the body leaves the water and its second 2.4 the moment it comes down.
     */
    public static float breachClip(float age) {
        if (age < BREACH_EXIT) {
            return 1.0F - (BREACH_EXIT - age) / 20.0F;
        }
        if (age < BREACH_CRASH) {
            return 1.0F + 1.4F * (age - BREACH_EXIT) / (BREACH_CRASH - BREACH_EXIT);
        }
        return 2.4F + (age - BREACH_CRASH) / 20.0F;
    }

    /** 0 → 1 → 1 → 0: up by {@code in}, down from {@code out}, done at {@code end}. */
    public static float bell(float t, float in, float out, float end) {
        if (t <= 0.0F || t >= end) {
            return 0.0F;
        }
        if (t < in) {
            return smooth(t / in);
        }
        if (t <= out) {
            return 1.0F;
        }
        return 1.0F - smooth((t - out) / (end - out));
    }

    public static float smooth(float t) {
        t = t < 0.0F ? 0.0F : Math.min(t, 1.0F);
        return t * t * (3.0F - 2.0F * t);
    }

    /** A smooth curve through the points (a Catmull-Rom spline on uneven times). */
    public static float curve(float[] times, float[] values, float t) {
        int n = times.length;
        if (t <= times[0]) {
            return values[0];
        }
        if (t >= times[n - 1]) {
            return values[n - 1];
        }
        int i = 0;
        while (i < n - 2 && t > times[i + 1]) {
            i++;
        }
        float t0 = times[i], t1 = times[i + 1];
        float v0 = values[i], v1 = values[i + 1];
        float m0 = i > 0 ? (v1 - values[i - 1]) / (t1 - times[i - 1]) : (v1 - v0) / (t1 - t0);
        float m1 = i < n - 2 ? (values[i + 2] - v0) / (times[i + 2] - t0) : (v1 - v0) / (t1 - t0);
        float h = t1 - t0;
        float u = (t - t0) / h;
        float u2 = u * u, u3 = u2 * u;
        return (2 * u3 - 3 * u2 + 1) * v0 + (u3 - 2 * u2 + u) * h * m0 + (-2 * u3 + 3 * u2) * v1 + (u3 - u2) * h * m1;
    }

    /**
     * A point of the whale in the world, from one in its own space (blocks: right, up from the belly,
     * towards the snout), with the act's height, pitch and roll. {@code out} gets x, y, z from the
     * entity's position.
     */
    public static void place(int act, float age, float time, float yawDegrees, float scale, double right, double up, double forward, double[] out) {
        float c = centre(act, age) + bob(time);
        double pitch = Math.toRadians(pitch(act, age));
        double roll = Math.toRadians(roll(act, age));
        // about the middle of the body
        double x = right * scale;
        double y = (up - HEIGHT / 2.0) * scale;
        double z = forward * scale;
        // roll about the length: the left side comes up
        double cr = Math.cos(roll), sr = Math.sin(roll);
        double x1 = x * cr + y * sr;
        double y1 = -x * sr + y * cr;
        // pitch: the nose up
        double cp = Math.cos(pitch), sp = Math.sin(pitch);
        double y2 = y1 * cp + z * sp;
        double z2 = -y1 * sp + z * cp;
        double yaw = Math.toRadians(yawDegrees);
        // forward is (-sin yaw, cos yaw), right is (-cos yaw, -sin yaw)
        out[0] = -Math.sin(yaw) * z2 - Math.cos(yaw) * x1;
        out[1] = (c - restCentre()) * scale + y2 + HEIGHT / 2.0 * scale;
        out[2] = Math.cos(yaw) * z2 - Math.sin(yaw) * x1;
    }

    /** The entity stands this far under the sea's surface (its feet are the belly of a whale swimming awash). */
    public static float restFeet() {
        return CRUISE - HEIGHT / 2.0F;
    }

    private static float restCentre() {
        return CRUISE;
    }
}
