package com.ascensore.world;

import com.ascensore.Ascensore;
import com.ascensore.ModBlocks;
import com.ascensore.lift.Layout;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.jspecify.annotations.Nullable;

/** The dimension of the lift: an empty black world with one cabin in it, built by the code. */
public final class Tower {
    private Tower() {
    }

    public static final ResourceKey<Level> KEY = ResourceKey.create(Registries.DIMENSION, Ascensore.id("torre"));
    private static final int TOP = Layout.CABIN_HIGH;
    /** The hatch in the ceiling, in the corner behind the lever: what comes out of it can feel the wall with its fingers. */
    public static final BlockPos HATCH = new BlockPos(-3, Layout.FLOOR + TOP, -8);

    public static @Nullable ServerLevel level(MinecraftServer server) {
        return server.getLevel(KEY);
    }

    public static boolean isHere(Level level) {
        return level.dimension() == KEY;
    }

    /** Keeps the cabin and the whole corridor loaded while they play. */
    public static void force(ServerLevel level, boolean on) {
        for (int x = Layout.FROM.getX() >> 4; x <= Layout.TO.getX() >> 4; x++) {
            for (int z = Layout.FROM.getZ() >> 4; z <= Layout.TO.getZ() >> 4; z++) {
                level.setChunkForced(x, z, on);
            }
        }
    }

    private static void set(ServerLevel level, int x, int y, int z, BlockState s) {
        level.setBlock(new BlockPos(x, Layout.FLOOR + y, z), s, Canvas.QUIET);
    }

    /** The cabin, always the same: built again at every start, so nothing that happened to it can last. */
    public static void cabin(ServerLevel level) {
        RandomSource r = RandomSource.create(7L);
        Mix copper = Mix.of("waxed_exposed_cut_copper*5 waxed_weathered_cut_copper*2");
        BlockState tiles = Mix.state("deepslate_tiles");
        BlockState black = Mix.state("black_concrete");
        BlockState grey = Mix.state("gray_concrete");
        int half = Layout.CABIN_HALF;
        int back = Layout.CABIN_BACK;
        int front = Layout.CABIN_FRONT;
        TileBlock floor = (TileBlock) ModBlocks.STONE_TILE;
        for (int z = back; z <= front; z++) {
            for (int x = -half; x <= half; x++) {
                set(level, x, -2, z, black);
                set(level, x, -1, z, floor.at(x, z));
                for (int y = 0; y < TOP; y++) {
                    set(level, x, y, z, Mix.state("air"));
                }
                set(level, x, TOP, z, tiles);
            }
        }
        for (int y = 0; y < TOP; y++) {
            for (int z = back; z <= front; z++) {
                set(level, -half - 1, y, z, y % 2 == 0 ? copper.pick(r) : tiles);
                set(level, half + 1, y, z, y % 2 == 0 ? copper.pick(r) : tiles);
            }
            for (int x = -half - 1; x <= half + 1; x++) {
                set(level, x, y, back - 1, y % 2 == 0 ? copper.pick(r) : tiles);
            }
        }
        // the lamp
        for (int x = -1; x <= 1; x++) {
            for (int z = -6; z <= -5; z++) {
                set(level, x, TOP, z, Mix.state("waxed_copper_bulb[lit=true]"));
            }
        }
        // one lamp would leave the corners dark: a little more light at the height of the eyes
        for (int x = -3; x <= 3; x += 3) {
            for (int z = back + 1; z <= front - 1; z += 5) {
                set(level, x, 1, z, Mix.state("light[level=14]"));
            }
        }
        // the front wall, two blocks thick, grey, with the opening and its pale sill
        for (int z = -1; z <= 0; z++) {
            for (int x = -half - 4; x <= half + 4; x++) {
                for (int y = -1; y <= TOP + 1; y++) {
                    boolean gate = Math.abs(x) <= Layout.GATE_HALF;
                    set(level, x, y, z, gate && y == -1 ? Mix.state("smooth_quartz") : gate && y >= 0 && y < Layout.GATE_HIGH ? ModBlocks.DOOR.defaultBlockState() : grey);
                }
            }
        }
        // the hatch, and the dark above it
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                for (int y = 1; y <= 4; y++) {
                    set(level, HATCH.getX() + x, TOP + y, HATCH.getZ() + z, x == 0 && z == 0 && y < 4 ? Mix.state("air") : black);
                }
            }
        }
        hatch(level, false);
        level.setBlock(Layout.LEVER, Mix.state("ascensore:leva[face=wall,facing=north,powered=true]"), Canvas.QUIET);
    }

    public static void hatch(ServerLevel level, boolean open) {
        level.setBlock(HATCH, Mix.state("iron_trapdoor[half=bottom,facing=north,open=" + open + "]"), Canvas.QUIET);
    }

    /** At the very end: no light at all behind the doors. */
    public static void blind(ServerLevel level) {
        lamp(level, false);
        for (int x = -3; x <= 3; x += 3) {
            for (int z = Layout.CABIN_BACK + 1; z <= Layout.CABIN_FRONT - 1; z += 5) {
                set(level, x, 1, z, Mix.state("air"));
            }
        }
    }

    /** The lamp of the lift. */
    public static void lamp(ServerLevel level, boolean on) {
        for (int x = -1; x <= 1; x++) {
            for (int z = -6; z <= -5; z++) {
                BlockPos p = new BlockPos(x, Layout.FLOOR + TOP, z);
                BlockState s = level.getBlockState(p);
                if (s.hasProperty(BlockStateProperties.LIT) && s.getValue(BlockStateProperties.LIT) != on) {
                    level.setBlock(p, s.setValue(BlockStateProperties.LIT, on), Canvas.QUIET);
                }
            }
        }
    }

    /** The handle of the lever: down = the doors close. */
    public static void lever(ServerLevel level, boolean down) {
        BlockState s = level.getBlockState(Layout.LEVER);
        if (s.hasProperty(BlockStateProperties.POWERED) && s.getValue(BlockStateProperties.POWERED) != down) {
            level.setBlock(Layout.LEVER, s.setValue(BlockStateProperties.POWERED, down), Canvas.QUIET);
        }
    }
}
