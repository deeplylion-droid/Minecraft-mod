package com.tsunami.bunker;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Rotation;

/**
 * Where everything of the bunker is, in numbers. Local frame: {@code x} across (to the right of the door
 * seen from the centre), {@code y} up from the dome's floor, {@code z} towards the door.
 *
 * <p>The dome is half a ball of radius {@link #R} centred on the middle of the platform; the floors are
 * discs under it, one under the other, joined by the elevator shaft (3x3) in the middle.
 */
public final class Layout {
    private Layout() {
    }

    /** Radius of the dome. */
    public static final int R = 10;
    /** Radius of the platform the dome stands on. */
    public static final int PLATFORM = 13;
    /** Floors: 0 = the dome, 1-2 underground rooms, 3 = the core, 4-5 the deep floors of version 1.1. */
    public static final int FLOORS = 6;
    /** Feet height of every floor (from the dome's floor). */
    private static final int[] FEET = {0, -9, -18, -30, -42, -55};
    /** Inside radius and height of every underground floor. */
    private static final int[] INNER = {9, 11, 11, 13, 12, 13};
    private static final int[] HEIGHT = {0, 7, 7, 10, 8, 9};
    /** How far from the centre the pads are, on every floor. */
    private static final int[] PAD_DISTANCE = {6, 7, 7, 8, 8, 8};
    /** The deepest floor. */
    public static final int DEEPEST = FLOORS - 1;

    public static int feet(int floor) {
        return FEET[floor];
    }

    public static int inner(int floor) {
        return INNER[floor];
    }

    public static int height(int floor) {
        return HEIGHT[floor];
    }

    public static int padDistance(int floor) {
        return PAD_DISTANCE[floor];
    }

    /** The floor whose feet height is {@code y} (local), or -1. */
    public static int floorAt(int y) {
        for (int f = 0; f < FLOORS; f++) {
            if (FEET[f] == y) {
                return f;
            }
        }
        return -1;
    }

    /** The floor a local height belongs to (the room between its floor and its ceiling), or -1 outside. */
    public static int floorOf(double y) {
        if (y >= -0.5) {
            return 0;
        }
        for (int f = 1; f < FLOORS; f++) {
            if (y >= FEET[f] - 0.5 && y < FEET[f] + HEIGHT[f] + 0.5) {
                return f;
            }
        }
        return -1;
    }

    // ------------------------------------------------------------------ the dome

    /** Is the cell (local) inside the half ball? Cells are counted from the centre block. */
    public static boolean inBall(int x, int y, int z) {
        double cy = y + 0.5;
        return y >= 0 && x * x + cy * cy + z * z < R * R;
    }

    /** A cell of the dome's shell: inside the ball with a side touching the outside. */
    public static boolean shell(int x, int y, int z) {
        if (!inBall(x, y, z)) {
            return false;
        }
        return !inBall(x + 1, y, z) || !inBall(x - 1, y, z) || !inBall(x, y + 1, z) || !inBall(x, y, z + 1) || !inBall(x, y, z - 1)
                || (y > 0 && !inBall(x, y - 1, z));
    }

    /** The door: 3 wide, 3 high, in the shell straight in front. */
    public static final int DOOR_Z = 9;

    public static boolean door(int x, int y, int z) {
        return z == DOOR_Z && Math.abs(x) <= 1 && y >= 0 && y <= 2;
    }

    /** The door's part (row * 3 + column, row 0 at the top, column 0 at the left seen from outside). */
    public static int doorPart(int x, int y) {
        int row = 2 - y;
        int col = 1 - x;
        return row * 3 + col;
    }

    /** The geodesic frame: shell cells near an edge of a subdivided icosahedron (the rest is glass). */
    public static boolean frame(int x, int y, int z) {
        if (y == 0) {
            return true;
        }
        if (z >= DOOR_Z - 1 && Math.abs(x) <= 2 && y <= 3) {
            return true;
        }
        double cy = y + 0.5;
        double len = Math.sqrt(x * x + cy * cy + z * z);
        return Geodesic.nearEdge(x / len, cy / len, z / len, 0.3 / R);
    }

    // ------------------------------------------------------------------ places in the dome

    /** The console, inside beside the door (local). */
    public static final int[] CONSOLE = {3, 0, 6};
    /** The keypads beside the door: outside and inside. */
    public static final int[] KEYPAD_OUT = {2, 1, DOOR_Z + 1};
    public static final int[] KEYPAD_IN = {2, 1, DOOR_Z - 1};
    /** The elevator panel on every floor. */
    public static final int[] PANEL = {2, 0, -2};
    /** The alarm's sirens on the platform (local, 4 of them). */
    public static final int[][] SIRENS = {{11, 0, 11}, {-11, 0, 11}, {11, 0, -11}, {-11, 0, -11}};
    /** Where the turrets stand on the platform. */
    public static final int[][] TURRETS = {{11, 0, 0}, {-11, 0, 0}, {0, 0, -11}, {8, 0, 8}, {-8, 0, 8}};

    /** The pad of slot {@code pad} on {@code floor}, local (the pad block is in the floor, one under the feet). */
    public static int[] pad(int floor, int pad) {
        int d = PAD_DISTANCE[floor];
        int[] xz = switch (pad & 3) {
            case 0 -> new int[] {0, d};
            case 1 -> new int[] {d, 0};
            case 2 -> new int[] {0, -d};
            default -> new int[] {-d, 0};
        };
        return new int[] {xz[0], FEET[floor] - 1, xz[1]};
    }

    /** Which slot a local (x, z) of a pad block is, or -1. */
    public static int padSlot(int floor, int x, int z) {
        for (int p = 0; p < 4; p++) {
            int[] at = pad(floor, p);
            if (at[0] == x && at[2] == z) {
                return p;
            }
        }
        return -1;
    }

    // ------------------------------------------------------------------ local <-> world

    /**
     * World position of a local cell. {@code facing} is where the door looks: local +z goes that way, local
     * +x to its right seen from the centre (facing.getClockWise()).
     */
    public static BlockPos world(BlockPos centre, Direction facing, int x, int y, int z) {
        Direction right = facing.getClockWise();
        return centre.offset(right.getStepX() * x + facing.getStepX() * z, y, right.getStepZ() * x + facing.getStepZ() * z);
    }

    /** Local (x, y, z) of a world position. */
    public static int[] local(BlockPos centre, Direction facing, BlockPos pos) {
        Direction right = facing.getClockWise();
        int dx = pos.getX() - centre.getX();
        int dz = pos.getZ() - centre.getZ();
        int x = dx * right.getStepX() + dz * right.getStepZ();
        int z = dx * facing.getStepX() + dz * facing.getStepZ();
        return new int[] {x, pos.getY() - centre.getY(), z};
    }

    /** The world direction of a local direction (0 = towards the door, then clockwise). */
    public static Direction dir(Direction facing, int slot) {
        Direction d = facing;
        for (int i = 0; i < (slot & 3); i++) {
            d = d.getClockWise();
        }
        return d;
    }

    /** The rotation that turns a room template made for a pad to the south into one for {@code towards}. */
    public static Rotation rotationFor(Direction towards) {
        return switch (towards) {
            case WEST -> Rotation.CLOCKWISE_90;
            case NORTH -> Rotation.CLOCKWISE_180;
            case EAST -> Rotation.COUNTERCLOCKWISE_90;
            default -> Rotation.NONE;
        };
    }

    /** A template cell (pad to the south, +z outwards from the pad) turned into a world offset from the pad. */
    public static BlockPos templateOffset(Direction towards, int x, int y, int z) {
        return switch (towards) {
            case WEST -> new BlockPos(-z, y, x);
            case NORTH -> new BlockPos(-x, y, -z);
            case EAST -> new BlockPos(z, y, -x);
            default -> new BlockPos(x, y, z);
        };
    }
}
