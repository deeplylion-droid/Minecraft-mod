package com.limiti.world;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.level.block.AbstractBedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.loot.LootTable;

import java.util.ArrayList;
import java.util.List;

/**
 * Builds the way down of the "Fino al Warden" world in chunks that are already generated: the
 * entrance with its chest, the stairs with their landings, wooden supports and lanterns, the armory
 * in the wall of the middle landing, the camp with beds and chests, and the breach into the city.
 * Natural rock is kept; only holes (caves, water, lava, sand that could fall) are filled, so the tunnel
 * is closed and nothing can come in from the sides.
 */
final class DescentBuilder {
    private DescentBuilder() {
    }

    /** Send to the clients, no shape updates (no water starting to flow, no sand falling). */
    private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    private static final BlockState AIR = Blocks.AIR.defaultBlockState();

    /** Builds everything; returns the column where the breach reaches the open city. */
    static int build(ServerLevel level, Descent d, int cityFirst, RandomSource random) {
        int mouth = mouth(level, d);
        platform(level, d, random);
        for (int s = 1; s <= d.stairsEnd; s++) {
            column(level, d, s, mouth);
        }
        fences(level, d, mouth);
        supports(level, d, mouth);
        armory(level, d, random);
        camp(level, d, random);
        return breach(level, d, cityFirst);
    }

    // ------------------------------------------------------------------ helpers

    private static void set(ServerLevel level, BlockPos pos, BlockState state) {
        level.setBlock(pos, state, FLAGS);
    }

    private static BlockState fill(int y) {
        return (y >= 0 ? Blocks.COBBLESTONE : Blocks.COBBLED_DEEPSLATE).defaultBlockState();
    }

    /** A block that keeps the tunnel closed: full, not falling, no liquid. */
    private static boolean solid(ServerLevel level, BlockPos pos, BlockState state) {
        return state.isCollisionShapeFullBlock(level, pos) && !(state.getBlock() instanceof FallingBlock) && state.getFluidState().isEmpty();
    }

    private static void fillIfOpen(ServerLevel level, BlockPos pos, BlockState with) {
        if (!solid(level, pos, level.getBlockState(pos))) {
            set(level, pos, with);
        }
    }

    private static void noFluid(ServerLevel level, BlockPos pos) {
        if (!level.getBlockState(pos).getFluidState().isEmpty()) {
            set(level, pos, fill(pos.getY()));
        }
    }

    /** The y of the highest terrain block (trees, plants and snow do not count). */
    static int ground(ServerLevel level, int x, int z) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(x, 0, z);
        for (int y = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1; y > level.getMinY(); y--) {
            pos.setY(y);
            BlockState state = level.getBlockState(pos);
            if (!state.is(BlockTags.LEAVES) && !state.is(BlockTags.LOGS) && state.isCollisionShapeFullBlock(level, pos)) {
                return y;
            }
        }
        return level.getMinY();
    }

    private static int ground(ServerLevel level, Descent d, int s, int l) {
        BlockPos p = d.at(s, l, 0);
        return ground(level, p.getX(), p.getZ());
    }

    private static void chest(ServerLevel level, BlockPos pos, Direction facing, ResourceKey<LootTable> loot, RandomSource random) {
        set(level, pos, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, facing));
        RandomizableContainer.setBlockEntityLootTable(level, random, pos, loot);
    }

    private static BlockState lantern(boolean hanging) {
        return Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, hanging);
    }

    // ------------------------------------------------------------------ the stairs

    /** The first column where the tunnel is under the ground (before it, the stairs go down in an open trench). */
    private static int mouth(ServerLevel level, Descent d) {
        for (int s = 1; s <= Math.min(d.stairsEnd, 40); s++) {
            int y = d.floor(s);
            boolean under = true;
            for (int l = -2; l <= 2 && under; l++) {
                if (ground(level, d, s, l) < y + 6) {
                    under = false;
                }
            }
            if (under) {
                return s;
            }
        }
        return Math.min(d.stairsEnd, 8);
    }

    /** A small cobblestone square at the top, two lanterns on posts and the chest with torches and food. */
    private static void platform(ServerLevel level, Descent d, RandomSource random) {
        int top = d.top;
        for (int s = -3; s <= 0; s++) {
            for (int l = -3; l <= 3; l++) {
                if (Math.abs(l) <= 2) {
                    set(level, d.at(s, l, top), Blocks.COBBLESTONE.defaultBlockState());
                    for (int y = top + 1; y <= top + 3; y++) {
                        BlockPos p = d.at(s, l, y);
                        if (!level.getBlockState(p).isAir()) {
                            set(level, p, AIR);
                        }
                    }
                } else {
                    fillIfOpen(level, d.at(s, l, top), Blocks.DIRT.defaultBlockState());
                    BlockPos p = d.at(s, l, top + 1);
                    if (level.getBlockState(p).canBeReplaced()) {
                        set(level, p, AIR);
                    }
                }
                for (int y = top - 1; y >= top - 4; y--) {
                    BlockPos p = d.at(s, l, y);
                    if (solid(level, p, level.getBlockState(p))) {
                        break;
                    }
                    set(level, p, Blocks.DIRT.defaultBlockState());
                }
            }
        }
        for (int side : new int[]{-1, 1}) {
            set(level, d.at(0, 3 * side, top + 1), Block.updateFromNeighbourShapes(Blocks.SPRUCE_FENCE.defaultBlockState(), level,
                    d.at(0, 3 * side, top + 1)));
            set(level, d.at(0, 3 * side, top + 2), lantern(false));
        }
        chest(level, d.at(-2, 3, top + 1), d.right().getOpposite(), WardenWorld.SUPPLIES, random);
    }

    private static void column(ServerLevel level, Descent d, int s, int mouth) {
        int y = d.floor(s);
        boolean enclosed = s >= mouth;
        for (int l = -3; l <= 3; l++) {
            for (int yy = y - 2; yy <= y + 6; yy++) {
                noFluid(level, d.at(s, l, yy));
            }
        }
        for (int l = -2; l <= 2; l++) {
            fillIfOpen(level, d.at(s, l, y - 1), fill(y - 1));
        }
        fillIfOpen(level, d.at(s, -2, y), fill(y));
        fillIfOpen(level, d.at(s, 2, y), fill(y));
        BlockState step;
        if (d.isStair(s)) {
            step = (y >= 0 ? Blocks.COBBLESTONE_STAIRS : Blocks.COBBLED_DEEPSLATE_STAIRS).defaultBlockState()
                    .setValue(StairBlock.FACING, d.forward().getOpposite()).setValue(StairBlock.HALF, Half.BOTTOM);
        } else {
            step = (y >= 0 ? Blocks.STONE_BRICKS : Blocks.DEEPSLATE_BRICKS).defaultBlockState();
        }
        for (int l = -1; l <= 1; l++) {
            set(level, d.at(s, l, y), step);
            for (int yy = y + 1; yy <= y + 4; yy++) {
                set(level, d.at(s, l, yy), AIR);
            }
        }
        for (int l = -2; l <= 2; l += 4) {
            int g = enclosed ? Integer.MAX_VALUE : ground(level, d, s, l);
            for (int yy = y + 1; yy <= y + 4; yy++) {
                if (yy < g) {
                    fillIfOpen(level, d.at(s, l, yy), fill(yy));
                }
            }
        }
        for (int l = -2; l <= 2; l++) {
            int g = enclosed ? Integer.MAX_VALUE : ground(level, d, s, l);
            if (y + 5 < g) {
                fillIfOpen(level, d.at(s, l, y + 5), fill(y + 5));
            }
        }
    }

    /** Fences along the sides of the open trench, so nobody falls in from the side. */
    private static void fences(ServerLevel level, Descent d, int mouth) {
        List<BlockPos> placed = new ArrayList<>();
        for (int s = 2; s < mouth; s++) {
            int y = d.floor(s);
            for (int l = -2; l <= 2; l += 4) {
                int g = ground(level, d, s, l);
                if (g >= y + 1) {
                    BlockPos p = d.at(s, l, g + 1);
                    BlockState state = level.getBlockState(p);
                    if (state.isAir() || state.canBeReplaced()) {
                        set(level, p, Blocks.SPRUCE_FENCE.defaultBlockState());
                        placed.add(p);
                    }
                }
            }
        }
        for (BlockPos p : placed) {
            set(level, p, Block.updateFromNeighbourShapes(Blocks.SPRUCE_FENCE.defaultBlockState(), level, p));
        }
    }

    /** A wooden frame with a lantern every few steps, starting at the tunnel's mouth. */
    private static void supports(ServerLevel level, Descent d, int mouth) {
        int armory = d.armoryColumn();
        BlockState post = Blocks.SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y);
        BlockState beam = Blocks.SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, d.right().getAxis());
        for (int s = mouth; s < d.stairsEnd; s += 6) {
            int c = Math.abs(s - armory) <= 1 ? armory + 2 : s;
            if (c >= d.stairsEnd) {
                break;
            }
            int y = d.floor(c);
            for (int l = -2; l <= 2; l += 4) {
                for (int yy = y + 1; yy <= y + 4; yy++) {
                    set(level, d.at(c, l, yy), post);
                }
            }
            for (int l = -2; l <= 2; l++) {
                set(level, d.at(c, l, y + 5), beam);
            }
            set(level, d.at(c, 0, y + 4), lantern(true));
        }
    }

    /** A chest in the right wall of the middle landing, with bows, arrows, a sword and shields. */
    private static void armory(ServerLevel level, Descent d, RandomSource random) {
        int s = d.armoryColumn();
        int y = d.floor(s);
        fillIfOpen(level, d.at(s, 2, y), fill(y));
        fillIfOpen(level, d.at(s, 3, y + 1), fill(y + 1));
        fillIfOpen(level, d.at(s, 3, y + 2), fill(y + 2));
        fillIfOpen(level, d.at(s, 2, y + 3), fill(y + 3));
        chest(level, d.at(s, 2, y + 1), d.right().getOpposite(), WardenWorld.ARMORY, random);
        set(level, d.at(s, 2, y + 2), AIR);
    }

    // ------------------------------------------------------------------ the camp

    private static void camp(ServerLevel level, Descent d, RandomSource random) {
        int f = Descent.FLOOR;
        int a = d.campStart;
        int b = d.campEnd;
        for (int s = a - 2; s <= b + 2; s++) {
            for (int l = -5; l <= 5; l++) {
                for (int y = f - 2; y <= f + 7; y++) {
                    noFluid(level, d.at(s, l, y));
                }
            }
        }
        BlockState bricks = Blocks.DEEPSLATE_BRICKS.defaultBlockState();
        for (int s = a; s <= b; s++) {
            for (int l = -4; l <= 4; l++) {
                fillIfOpen(level, d.at(s, l, f - 1), Blocks.COBBLED_DEEPSLATE.defaultBlockState());
                if (Math.abs(l) <= Descent.CAMP_HALF) {
                    set(level, d.at(s, l, f), Blocks.DEEPSLATE_TILES.defaultBlockState());
                    for (int y = f + 1; y <= f + 4; y++) {
                        set(level, d.at(s, l, y), AIR);
                    }
                    set(level, d.at(s, l, f + 5), Blocks.POLISHED_DEEPSLATE.defaultBlockState());
                } else {
                    for (int y = f; y <= f + 5; y++) {
                        set(level, d.at(s, l, y), bricks);
                    }
                }
            }
        }
        // the front and back walls, with the doorways of the stairs and of the breach
        for (int l = -4; l <= 4; l++) {
            if (Math.abs(l) < 2) {
                continue;
            }
            for (int y = f; y <= f + 5; y++) {
                set(level, d.at(a - 1, l, y), bricks);
                set(level, d.at(b + 1, l, y), bricks);
            }
        }
        for (int l = -1; l <= 1; l++) {
            set(level, d.at(b + 1, l, f), Blocks.POLISHED_DEEPSLATE.defaultBlockState());
            for (int y = f + 1; y <= f + 3; y++) {
                set(level, d.at(b + 1, l, y), AIR);
            }
            set(level, d.at(b + 1, l, f + 4), bricks);
            set(level, d.at(b + 1, l, f + 5), bricks);
        }
        // four beds against the side walls (you set your spawn by clicking one)
        for (int s : new int[]{a + 1, a + 3}) {
            for (int side : new int[]{-1, 1}) {
                Direction facing = side > 0 ? d.right() : d.right().getOpposite();
                BlockState bed = Blocks.BED.red().defaultBlockState().setValue(AbstractBedBlock.FACING, facing);
                set(level, d.at(s, 2 * side, f + 1), bed.setValue(AbstractBedBlock.PART, BedPart.FOOT));
                set(level, d.at(s, 3 * side, f + 1), bed.setValue(AbstractBedBlock.PART, BedPart.HEAD));
            }
        }
        chest(level, d.at(a + 6, 3, f + 1), d.right().getOpposite(), WardenWorld.CAMP, random);
        chest(level, d.at(a + 6, -3, f + 1), d.right(), WardenWorld.CAMP_EXTRA, random);
        set(level, d.at(a + 7, 3, f + 1), Blocks.CRAFTING_TABLE.defaultBlockState());
        set(level, d.at(a + 2, 0, f + 4), lantern(true));
        set(level, d.at(a + 6, 0, f + 4), lantern(true));
        // carpets everywhere else: steps on wool make no vibrations, so the camp is quiet
        for (int s = a; s <= b; s++) {
            for (int l = -Descent.CAMP_HALF; l <= Descent.CAMP_HALF; l++) {
                BlockPos p = d.at(s, l, f + 1);
                if (level.getBlockState(p).isAir()) {
                    set(level, p, (Math.abs(l) <= 1 ? Blocks.CARPET.red() : Blocks.CARPET.gray()).defaultBlockState());
                }
            }
        }
    }

    // ------------------------------------------------------------------ the breach

    /** Is the column at {@code s} already open at the city's floor (room to walk through)? */
    private static boolean open(ServerLevel level, Descent d, int s) {
        for (int l = -1; l <= 1; l++) {
            for (int y = Descent.FLOOR + 2; y <= Descent.FLOOR + 3; y++) {
                BlockPos p = d.at(s, l, y);
                BlockState state = level.getBlockState(p);
                if (!state.getCollisionShape(level, p).isEmpty() || !state.getFluidState().isEmpty()) {
                    return false;
                }
            }
        }
        return true;
    }

    /**
     * A low corridor from the camp to the city, through the rock and then through whatever the city
     * has at its edge (usually a wall), until it opens into the city.
     */
    private static int breach(ServerLevel level, Descent d, int cityFirst) {
        int f = Descent.FLOOR;
        int last = cityFirst + 12;
        for (int s = d.campEnd + 1; s <= last; s++) {
            if (s >= cityFirst - 2 && open(level, d, s)) {
                return s;
            }
            boolean outside = s < cityFirst;
            for (int l = -3; l <= 3; l++) {
                for (int y = f - 2; y <= f + 5; y++) {
                    noFluid(level, d.at(s, l, y));
                }
            }
            for (int l = -1; l <= 1; l++) {
                fillIfOpen(level, d.at(s, l, f), Blocks.POLISHED_DEEPSLATE.defaultBlockState());
                for (int y = f + 1; y <= f + 3; y++) {
                    set(level, d.at(s, l, y), AIR);
                }
            }
            if (outside) {
                for (int l = -2; l <= 2; l++) {
                    fillIfOpen(level, d.at(s, l, f - 1), Blocks.COBBLED_DEEPSLATE.defaultBlockState());
                    fillIfOpen(level, d.at(s, l, f + 4), Blocks.COBBLED_DEEPSLATE.defaultBlockState());
                }
                for (int y = f; y <= f + 3; y++) {
                    fillIfOpen(level, d.at(s, -2, y), Blocks.COBBLED_DEEPSLATE.defaultBlockState());
                    fillIfOpen(level, d.at(s, 2, y), Blocks.COBBLED_DEEPSLATE.defaultBlockState());
                }
            }
        }
        return last;
    }
}
