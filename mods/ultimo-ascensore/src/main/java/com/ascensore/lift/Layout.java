package com.ascensore.lift;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Where everything is in the tower: only numbers. The lift never moves: it is the corridor that changes behind the closed doors.
 * Who looks out of the lift looks towards +z, so his right is -x. The feet are at {@link #FLOOR}; the middle line is x = {@link #MID}.
 */
public final class Layout {
    private Layout() {
    }

    public static final int FLOOR = 64;
    public static final double MID = 0.5;

    /** The cabin, inside: x -4..4, 4 high, z -10..-2. Then the front wall, two blocks thick (z -1 and 0), with the doors in the middle of it. */
    public static final int CABIN_HALF = 4;
    public static final int CABIN_HIGH = 4;
    public static final int CABIN_BACK = -10;
    public static final int CABIN_FRONT = -2;

    /** The opening: x -1..1, 3 high. The two halves of the door slide in the plane z = 0. */
    public static final int GATE_HALF = 1;
    public static final int GATE_HIGH = 3;
    public static final double DOOR_Z = 0.0;
    public static final double DOOR_THICK = 0.25;
    /** How wide one half is, and how much of it stays in sight when the doors are open. */
    public static final double PANEL = 1.5;
    public static final double EDGE = 0.13;

    /** The corridor, inside: x -3..3, 4 high, z 1..48. */
    public static final int HALL_HALF = 3;
    public static final int HALL_HIGH = 4;
    public static final int HALL_FROM = 1;
    public static final int HALL_TO = 48;
    /** The lamps in the ceiling. */
    public static final int LAMP_FIRST = 4;
    public static final int LAMP_STEP = 6;
    public static final int LAMPS = 8;
    /** The side doors: every six blocks on both sides, from z 7 on; behind each there is a dark closet of three blocks. */
    public static final int SIDE_FIRST = 7;
    public static final int SIDE_STEP = 6;
    public static final int SIDES = 7;
    public static final int CLOSET = 3;

    /** The lever, on the black wall to the right of the doors. */
    public static final BlockPos LEVER = new BlockPos(-3, FLOOR + 1, CABIN_FRONT);

    /** Who is in a hurry does not aim: a click on the wall around the lever, or on the corner next to it, pulls it just the same. */
    public static boolean lever(BlockPos p) {
        return p.getX() <= -2 && p.getX() >= -CABIN_HALF - 1 && p.getY() >= FLOOR && p.getY() <= FLOOR + 2 && p.getZ() >= CABIN_FRONT && p.getZ() <= -1 || p.equals(LEVER);
    }

    /** Everything that is ever built. */
    public static final BlockPos FROM = new BlockPos(-8, FLOOR - 2, -12);
    public static final BlockPos TO = new BlockPos(8, FLOOR + 6, HALL_TO + 2);

    /** How many people fit before they start sharing places: six rows of nine, then six more in the front corner far from the lever. */
    public static final int PLACES = 60;
    private static final int ROWS = 54;

    public static final AABB CABIN = new AABB(-CABIN_HALF, FLOOR - 0.5, CABIN_BACK, CABIN_HALF + 1, FLOOR + CABIN_HIGH, DOOR_Z);

    public static int lampZ(int i) {
        return LAMP_FIRST + i * LAMP_STEP;
    }

    public static int sideZ(int i) {
        return SIDE_FIRST + i * SIDE_STEP;
    }

    /** Is somebody standing here inside the lift (on this side of the doors)? */
    public static boolean inside(double x, double y, double z) {
        return z < DOOR_Z && z > CABIN_BACK - 1 && x > -CABIN_HALF - 1 && x < CABIN_HALF + 2 && y > FLOOR - 2 && y < FLOOR + CABIN_HIGH + 1;
    }

    /** Where the players appear: in front of the doors, in rows of three. */
    public static Vec3 start(int i) {
        int row = i / 3;
        int col = i % 3;
        return new Vec3(MID + (col == 0 ? 0.0 : col == 1 ? 1.5 : -1.5), FLOOR, -4.2 - row * 1.3);
    }

    /** Where the people who got in stand: row after row from the back wall, each row a little askew; the front of the lift stays free for the players. */
    public static Vec3 place(int i) {
        if (i >= PLACES) {
            // packed like sardines (only in descents much longer than usual): in between the others
            Vec3 v = place((i - PLACES) % ROWS);
            return new Vec3(v.x + 0.47, v.y, v.z + 0.46);
        }
        int n = i;
        if (n >= ROWS) {
            int k = n - ROWS;
            return new Vec3(MID + 3.95 - (k % 3) * 0.95, FLOOR, -3.95 + k / 3 * 0.93);
        }
        int row = n / 9;
        double x = MID + (row % 2 == 0 ? 0.0 : 0.22) + spread(n % 9) * (row % 2 == 0 ? 1.0 : 0.94);
        // nobody stands like a soldier
        double j = ((n * 7919) % 13 - 6) / 6.0;
        double k = ((n * 104729) % 11 - 5) / 5.0;
        return new Vec3(Math.max(MID - 4.05, Math.min(MID + 4.05, x + j * 0.07)), FLOOR, CABIN_BACK + 0.55 + row * 0.92 + k * 0.08);
    }

    /** 0, +1, -1, +2, -2... times the shoulders of a person. */
    private static double spread(int k) {
        int s = (k + 1) / 2;
        return (k % 2 == 1 ? s : -s) * 0.95;
    }
}
