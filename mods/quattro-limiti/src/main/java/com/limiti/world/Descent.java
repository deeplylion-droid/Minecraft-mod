package com.limiti.world;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/**
 * The way down of the "Fino al Warden" world, as numbers: a straight tunnel along one axis, from the
 * entrance on the surface near the village down to a camp at the height of the ancient city's floor.
 * Places are written as {@code s} (blocks along the axis from the entrance), {@code l} (blocks to the
 * right of the line, looking down the tunnel) and {@code y}.
 *
 * <p>The walkway is 3 blocks wide ({@code |l| <= 1}) with walls at {@code |l| = 2}. The first stair is
 * at the entrance's ground height and every stair is one block lower than the one before; after
 * {@link #FLIGHT} stairs comes a flat landing {@link #LANDING} blocks long, one block lower than the
 * last stair (the next stair is at the landing's height). The last stair is one block above
 * {@link #FLOOR}; the camp starts right after it ({@link #CAMP} blocks long, {@code |l| <= 3}).
 */
public final class Descent {
    /** The floor of the camp, the same as the floor of the city's centre (players walk at -48). */
    public static final int FLOOR = -49;
    public static final int FLIGHT = 24;
    public static final int LANDING = 4;
    public static final int CAMP = 9;
    /** Inside the camp {@code |l| <= CAMP_HALF}; its walls are one further out. */
    public static final int CAMP_HALF = 3;

    /** The entrance: {@code top} is the y of the ground block at s = 0, l = 0. */
    public final int ex;
    public final int top;
    public final int ez;
    /** 0 east, 1 south, 2 west, 3 north. */
    public final int axis;
    public final int dx;
    public final int dz;
    public final int rx;
    public final int rz;
    private final int[] floors;
    private final boolean[] landings;
    /** The last stair column (the walkway of the stairs and landings is s = 1..stairsEnd). */
    public final int stairsEnd;
    public final int campStart;
    public final int campEnd;

    public Descent(BlockPos entrance, int axis) {
        this.ex = entrance.getX();
        this.top = entrance.getY();
        this.ez = entrance.getZ();
        this.axis = Math.floorMod(axis, 4);
        Direction d = direction(this.axis);
        this.dx = d.getStepX();
        this.dz = d.getStepZ();
        this.rx = -this.dz;
        this.rz = this.dx;
        int[] ys = new int[4096];
        boolean[] land = new boolean[4096];
        int n = 0;
        int y = this.top;
        int flight = 0;
        while (n < ys.length - LANDING - 1) {
            ys[n] = y;
            land[n] = false;
            n++;
            if (y <= FLOOR + 1) {
                break;
            }
            flight++;
            if (flight == FLIGHT && y - 1 > FLOOR + 6) {
                for (int k = 0; k < LANDING; k++) {
                    ys[n] = y - 1;
                    land[n] = true;
                    n++;
                }
                // the next stair is at the landing's height
                y--;
                flight = 0;
            } else {
                y--;
            }
        }
        this.floors = java.util.Arrays.copyOf(ys, n);
        this.landings = java.util.Arrays.copyOf(land, n);
        this.stairsEnd = n;
        this.campStart = n + 1;
        this.campEnd = this.campStart + CAMP - 1;
    }

    public static Direction direction(int axis) {
        return switch (Math.floorMod(axis, 4)) {
            case 0 -> Direction.EAST;
            case 1 -> Direction.SOUTH;
            case 2 -> Direction.WEST;
            default -> Direction.NORTH;
        };
    }

    /** Down the tunnel. */
    public Direction forward() {
        return direction(this.axis);
    }

    /** To the right, looking down the tunnel. */
    public Direction right() {
        return direction(this.axis).getClockWise();
    }

    /** The y of the walkway's block at {@code s} (a stair, a landing, the entrance or the camp floor). */
    public int floor(int s) {
        if (s <= 0) {
            return this.top;
        }
        if (s <= this.stairsEnd) {
            return this.floors[s - 1];
        }
        return FLOOR;
    }

    public boolean isLanding(int s) {
        return s >= 1 && s <= this.stairsEnd && this.landings[s - 1];
    }

    public boolean isStair(int s) {
        return s >= 1 && s <= this.stairsEnd && !this.landings[s - 1];
    }

    public BlockPos at(int s, int l, int y) {
        return new BlockPos(this.ex + s * this.dx + l * this.rx, y, this.ez + s * this.dz + l * this.rz);
    }

    public int s(int x, int z) {
        return (x - this.ex) * this.dx + (z - this.ez) * this.dz;
    }

    public int l(int x, int z) {
        return (x - this.ex) * this.rx + (z - this.ez) * this.rz;
    }

    /** Where you stand at the top of the stairs. */
    public BlockPos entrance() {
        return new BlockPos(this.ex, this.top + 1, this.ez);
    }

    public BlockPos campCenter() {
        return at((this.campStart + this.campEnd) / 2, 0, FLOOR + 1);
    }

    /** The chest with the TNT. */
    public BlockPos campChest() {
        return at(this.campStart + 6, CAMP_HALF, FLOOR + 1);
    }

    /** Is {@code pos} in the camp (with its walls, generously: used for the beds people sleep in)? */
    public boolean inCamp(BlockPos pos) {
        int s = s(pos.getX(), pos.getZ());
        int l = l(pos.getX(), pos.getZ());
        return s >= this.campStart - 1 && s <= this.campEnd + 1 && Math.abs(l) <= CAMP_HALF + 1 && pos.getY() >= FLOOR - 1
                && pos.getY() <= FLOOR + 5;
    }

    /** Is {@code pos} inside the stairs' tunnel (not the camp)? */
    public boolean inTunnel(BlockPos pos) {
        int s = s(pos.getX(), pos.getZ());
        int l = l(pos.getX(), pos.getZ());
        if (s < 1 || s > this.stairsEnd || Math.abs(l) > 2) {
            return false;
        }
        int y = floor(s);
        return pos.getY() >= y - 1 && pos.getY() <= y + 5;
    }

    /** Has someone at {@code pos} got to the bottom: the camp, or past it towards the city? */
    public boolean atBottom(BlockPos pos) {
        int s = s(pos.getX(), pos.getZ());
        int l = l(pos.getX(), pos.getZ());
        return s >= this.campStart - 1 && Math.abs(l) <= CAMP_HALF + 2 && pos.getY() >= FLOOR - 3 && pos.getY() <= FLOOR + 6;
    }

    /** How far down the stairs {@code pos} is, from 0 (top) to 1 (bottom); 0 when not in the tunnel. */
    public double depth(BlockPos pos) {
        if (!inTunnel(pos) && !atBottom(pos)) {
            return 0.0;
        }
        double total = this.top + 1 - (FLOOR + 1);
        return Math.max(0.0, Math.min(1.0, (this.top + 1 - pos.getY()) / total));
    }

    /** The column of the middle landing where the armory chest is (in the right wall), or a stair half way down. */
    public int armoryColumn() {
        int groups = 0;
        for (int s = 1; s <= this.stairsEnd; s++) {
            if (isLanding(s) && !isLanding(s - 1)) {
                groups++;
            }
        }
        if (groups == 0) {
            return Math.max(2, this.stairsEnd / 2);
        }
        int wanted = (groups + 1) / 2;
        int seen = 0;
        for (int s = 1; s <= this.stairsEnd; s++) {
            if (isLanding(s) && !isLanding(s - 1) && ++seen == wanted) {
                return s + 1;
            }
        }
        return Math.max(2, this.stairsEnd / 2);
    }
}
