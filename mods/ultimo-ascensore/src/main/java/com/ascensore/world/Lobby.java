package com.ascensore.world;

import com.ascensore.lift.Layout;
import net.minecraft.world.level.block.state.BlockState;

/** The ground floor: light, plants, a red carpet, and the way out at the end of it. */
final class Lobby {
    private Lobby() {
    }

    /** How deep the hall is: the glass doors are here. */
    static final int END = 30;
    private static final int HALF = 7;
    private static final int TOP = 5;

    static void paint(Canvas c) {
        BlockState white = Mix.state("smooth_quartz");
        BlockState black = Mix.state("black_concrete");
        BlockState wall = Mix.state("white_concrete");
        for (int z = Layout.HALL_FROM; z <= END; z++) {
            for (int x = -HALF; x <= HALF; x++) {
                boolean dark = ((x + 8) / 2 + z / 2) % 2 == 0;
                c.set(x, -1, z, Math.abs(x) <= 1 ? Mix.state("red_wool") : dark ? black : white);
                c.set(x, TOP, z, white);
                if (Math.floorMod(x, 4) == 0 && z % 4 == 3) {
                    c.set(x, TOP, z, Mix.state("sea_lantern"));
                }
            }
            for (int s = -1; s <= 1; s += 2) {
                for (int y = 0; y < TOP; y++) {
                    c.set(s * (HALF + 1), y, z, y == 0 ? Mix.state("quartz_bricks") : wall);
                }
                if (z % 5 == 0) {
                    for (int y = 0; y < TOP; y++) {
                        c.set(s * HALF, y, z, Mix.state("quartz_pillar[axis=y]"));
                    }
                } else if (z % 5 == 2 && z < END - 1) {
                    c.set(s * HALF, 0, z, Mix.state("composter"));
                    c.set(s * HALF, 1, z, Mix.state("azalea_leaves[persistent=true]"));
                    c.set(s * HALF, 2, z, Mix.state("azalea_leaves[persistent=true]"));
                }
            }
        }
        // the front wall of the hall, on both sides of the lift (the lift's own wall is nine blocks wide)
        // the glass front at the end, with the daylight behind it
        for (int x = -HALF; x <= HALF; x++) {
            for (int y = 0; y < TOP; y++) {
                boolean frame = Math.abs(x) == 2 || Math.abs(x) == HALF || y == TOP - 1;
                boolean door = Math.abs(x) <= 1 && y < 3;
                c.set(x, y, END + 1, door ? Mix.state("air") : frame ? Mix.state("iron_block") : Mix.state("light_blue_stained_glass"));
                c.set(x, y, END + 2, door ? Mix.state("air") : Mix.state("light[level=15]"));
            }
            c.set(x, -1, END + 1, Mix.state("smooth_quartz"));
            for (int z = END + 2; z <= END + 8; z++) {
                c.set(x, -1, z, Mix.state("smooth_stone"));
                c.set(x, TOP, z, Mix.state("white_concrete"));
                if (z == END + 8) {
                    for (int y = 0; y < TOP; y++) {
                        c.set(x, y, z, Mix.state("white_concrete"));
                    }
                } else if (z % 2 == 0) {
                    c.set(x, TOP - 1, z, Mix.state("light[level=15]"));
                }
            }
        }
        for (int z = END + 2; z <= END + 8; z++) {
            for (int s = -1; s <= 1; s += 2) {
                for (int y = -1; y <= TOP; y++) {
                    c.set(s * (HALF + 1), y, z, wall);
                }
            }
        }
        // the desk of the porter: nobody there, the bell, a book
        for (int z = 12; z <= 15; z++) {
            c.set(-5, 0, z, Mix.state("dark_oak_planks"));
            c.set(-5, 1, z, Mix.state("dark_oak_slab"));
        }
        c.set(-5, 1, 13, Mix.state("lantern"));
        c.set(-6, 0, 12, Mix.state("dark_oak_planks"));
        c.set(-6, 1, 12, Mix.state("dark_oak_slab"));
        for (int z = 11; z <= 14; z++) {
            c.set(5, 0, z, Mix.state("red_wool"));
        }
        c.set(5, 0, 9, Mix.state("potted_azalea_bush"));
        c.set(-4, 0, 22, Mix.state("decorated_pot"));
        c.set(4, 0, 22, Mix.state("decorated_pot"));
    }
}
