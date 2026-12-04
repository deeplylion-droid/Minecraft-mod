package com.naufraghi.volley;

/**
 * Beach volley, the numbers: the court in the net's own frame (blocks: {@code r} along the net,
 * {@code f} across it, positive on the orange side, {@code up} from the sand) and how the ball
 * leaves a hand. No Minecraft classes here.
 */
public final class Court {
    /** The net: half its width, its top and the bottom of its band. */
    public static final double NET_HALF = 3.5;
    public static final double NET_TOP = 2.44;
    public static final double NET_BOTTOM = 1.44;
    /** Each court: as wide as the net and this deep; a ball on the rope is in. */
    public static final double DEPTH = 5.0;
    public static final double LINE = 0.2;
    /** Who gets to this wins. */
    public static final int WIN = 7;
    public static final int ORANGE = 0;
    public static final int TEAL = 1;
    public static final int[] COLOURS = {0xE8742C, 0x2CA6A4};

    /** The ball: its radius, how it falls, how the air and the ground slow it. */
    public static final float BALL_RADIUS = 0.25F;
    public static final double GRAVITY = 0.032;
    public static final double AIR = 0.985;
    public static final double BOUNCE = 0.5;
    public static final double WALL = 0.55;
    public static final double GROUND_GRIP = 0.7;

    /** A hit sends it where you look; a spike faster and down; a set straight up; a serve over the net. */
    public static final double HIT_SPEED = 0.36;
    public static final double HIT_LIFT = 0.3;
    public static final double SPIKE_SPEED = 0.95;
    public static final double SET_FORWARD = 0.17;
    public static final double SET_LIFT = 0.48;
    public static final double SERVE_SPEED = 0.38;
    public static final double SERVE_LIFT = 0.3;
    public static final double BUMP_LIFT = 0.4;
    public static final double BUMP_AWAY = 0.12;
    public static final double BUMP_CARRY = 0.5;

    /** What a ball meets where it crosses the net's line. */
    public static final int FREE = 0;
    public static final int NET = 1;
    public static final int UNDER = 2;

    private Court() {
    }

    public static int side(double f) {
        return f >= 0.0 ? ORANGE : TEAL;
    }

    /** The court a point of the sand is in: {@link #ORANGE}, {@link #TEAL} or -1 for out. */
    public static int court(double r, double f) {
        if (Math.abs(r) > NET_HALF + LINE || Math.abs(f) > DEPTH + LINE) {
            return -1;
        }
        return side(f);
    }

    /** Going from one point to another: {r, up} where the path crosses the net's line, or null if it stays on its side. */
    public static double[] crossing(double r0, double up0, double f0, double r1, double up1, double f1) {
        if ((f0 >= 0.0) == (f1 >= 0.0) || f0 == f1) {
            return null;
        }
        double k = f0 / (f0 - f1);
        return new double[] {r0 + (r1 - r0) * k, up0 + (up1 - up0) * k};
    }

    /** What the ball's centre meets there. */
    public static int crossingKind(double r, double up) {
        if (Math.abs(r) > NET_HALF + 0.1 || up > NET_TOP + BALL_RADIUS * 0.5) {
            return FREE;
        }
        return up < NET_BOTTOM - BALL_RADIUS ? UNDER : NET;
    }

    private static double[] unit(double x, double y, double z) {
        double l = Math.sqrt(x * x + y * y + z * z);
        return l < 1.0E-6 ? new double[] {0.0, 0.0, 0.0} : new double[] {x / l, y / l, z / l};
    }

    /** A hit: where you look (never much downwards), with a lift. */
    public static double[] hit(double lookX, double lookY, double lookZ) {
        double[] d = unit(lookX, Math.max(lookY, -0.15), lookZ);
        return new double[] {d[0] * HIT_SPEED, d[1] * HIT_SPEED + HIT_LIFT, d[2] * HIT_SPEED};
    }

    /** A spike (in the air, the ball over your head): hard, and it may go down. */
    public static double[] spike(double lookX, double lookY, double lookZ) {
        double[] d = unit(lookX, Math.max(Math.min(lookY, 0.1), -0.6), lookZ);
        return new double[] {d[0] * SPIKE_SPEED, d[1] * SPIKE_SPEED, d[2] * SPIKE_SPEED};
    }

    /** A set: up, and a little the way you face. */
    public static double[] set(double lookX, double lookZ) {
        double[] d = unit(lookX, 0.0, lookZ);
        return new double[] {d[0] * SET_FORWARD, SET_LIFT, d[2] * SET_FORWARD};
    }

    /** A serve: thrown where you look, in an arc. */
    public static double[] serve(double lookX, double lookY, double lookZ) {
        double[] d = unit(lookX, lookY, lookZ);
        return new double[] {d[0] * SERVE_SPEED, d[1] * SERVE_SPEED + SERVE_LIFT, d[2] * SERVE_SPEED};
    }

    /** The ball touches a body: up it goes, away from it, carried by how the body moves. */
    public static double[] bump(double awayX, double awayZ, double moveX, double moveZ) {
        double[] d = unit(awayX, 0.0, awayZ);
        return new double[] {d[0] * BUMP_AWAY + moveX * BUMP_CARRY, BUMP_LIFT, d[2] * BUMP_AWAY + moveZ * BUMP_CARRY};
    }

    /**
     * The rope round a court, as {r, f} points every half block: from one post along the side line,
     * the back line, and home along the other side to the other post.
     */
    public static double[][] outline(int side) {
        double sign = side == ORANGE ? 1.0 : -1.0;
        int along = (int) Math.round(DEPTH * 2.0);
        int across = (int) Math.round(NET_HALF * 4.0);
        double[][] out = new double[along + across + along + 1][];
        int n = 0;
        for (int i = 0; i < along; i++) {
            out[n++] = new double[] {-NET_HALF, sign * i * 0.5};
        }
        for (int i = 0; i < across; i++) {
            out[n++] = new double[] {-NET_HALF + i * 0.5, sign * DEPTH};
        }
        for (int i = along; i >= 0; i--) {
            out[n++] = new double[] {NET_HALF, sign * i * 0.5};
        }
        return out;
    }

    /** How high above where it left a ball thrown up at {@code vy} gets (no air). */
    public static double apex(double vy) {
        return vy <= 0.0 ? 0.0 : vy * vy / (2.0 * GRAVITY);
    }
}
