package com.naufraghi.world;

import com.naufraghi.block.CoconutBlock;
import com.naufraghi.block.HangingCoconutBlock;
import com.naufraghi.block.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;

/**
 * Grows a coconut palm: a tall ringed trunk that bends (towards the sea when there is one nearby), a
 * star of drooping fronds and coconuts hanging under them. Used by the world generator and by
 * coconuts that sprout on the beach.
 */
public final class PalmGrower {
    private PalmGrower() {
    }

    private static final int[][] DIRS = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {1, -1}, {-1, 1}, {-1, -1}};

    /** From a sprouted coconut: the nut becomes the base of the trunk. */
    public static boolean grow(LevelAccessor level, BlockPos pos, RandomSource random) {
        return place(level, pos, random, 0.4F, true);
    }

    /**
     * @param base   the first trunk block (above the ground)
     * @param ripe   share of ripe coconuts
     * @param sprout true if a coconut (or sapling) stands at {@code base} and may be replaced
     */
    public static boolean place(LevelAccessor level, BlockPos base, RandomSource random, float ripe, boolean sprout) {
        BlockState ground = level.getBlockState(base.below());
        if (!ground.is(BlockTags.SAND) && !ground.is(BlockTags.DIRT)) {
            return false;
        }
        // lean towards open water if there is some around (the classic beach palm), else a random way
        int[] lean = null;
        int seaLevel = level.getSeaLevel();
        int candidates = 0;
        for (int[] d : DIRS) {
            boolean wet = false;
            for (int dist = 5; dist <= 11; dist += 3) {
                BlockPos p = new BlockPos(base.getX() + d[0] * dist, seaLevel - 1, base.getZ() + d[1] * dist);
                if (level.getFluidState(p).is(Fluids.WATER) && level.getBlockState(p.above()).isAir()) {
                    wet = true;
                    break;
                }
            }
            if (wet && random.nextInt(++candidates) == 0) {
                lean = d;
            }
        }
        int height;
        int bend;
        if (lean != null) {
            height = 7 + random.nextInt(4);
            bend = 3 + random.nextInt(3);
        } else {
            lean = DIRS[random.nextInt(DIRS.length)];
            height = 8 + random.nextInt(5);
            bend = random.nextInt(3);
        }
        if (Math.abs(lean[0]) + Math.abs(lean[1]) == 2) {
            bend = Math.max(0, bend - 1); // diagonal steps go further
        }
        // the trunk must have room
        BlockPos[] trunk = new BlockPos[height];
        for (int i = 0; i < height; i++) {
            float t = height <= 1 ? 1.0F : (float) i / (height - 1);
            int off = Math.round(bend * (float) Math.pow(t, 1.7));
            trunk[i] = base.offset(off * lean[0], i, off * lean[1]);
            BlockState s = level.getBlockState(trunk[i]);
            boolean ok = s.isAir() || s.canBeReplaced() || i == 0 && sprout;
            if (!ok) {
                return false;
            }
        }
        BlockPos top = trunk[height - 1];
        if (top.getY() + 3 >= level.getMaxY()) {
            return false;
        }
        for (BlockPos p : trunk) {
            level.setBlock(p, ModBlocks.PALM_LOG.defaultBlockState(), Block.UPDATE_ALL);
        }
        BlockState leaves = ModBlocks.PALM_LEAVES.defaultBlockState();
        // the crown: a 3x3 cushion with a small cap, eight fronds that droop like a staircase
        for (int a = -1; a <= 1; a++) {
            for (int b = -1; b <= 1; b++) {
                leaf(level, top.offset(a, 1, b), leaves);
            }
        }
        leaf(level, top.above(2), leaves);
        for (int[] d : DIRS) {
            boolean diagonal = d[0] != 0 && d[1] != 0;
            if (!diagonal) {
                leaf(level, top.offset(d[0], 2, d[1]), leaves);
                int len = 4 + random.nextInt(2);
                leaf(level, top.offset(2 * d[0], 1, 2 * d[1]), leaves);
                leaf(level, top.offset(3 * d[0], 1, 3 * d[1]), leaves);
                leaf(level, top.offset(4 * d[0], 0, 4 * d[1]), leaves);
                if (len == 5) {
                    leaf(level, top.offset(5 * d[0], -1, 5 * d[1]), leaves);
                }
            } else {
                leaf(level, top.offset(2 * d[0], 0, 2 * d[1]), leaves);
                leaf(level, top.offset(3 * d[0], -1, 3 * d[1]), leaves);
            }
        }
        // coconuts hanging round the top of the trunk, under the fronds
        int nuts = 0;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockPos p = top.relative(side);
            if (level.getBlockState(p).isAir() && random.nextFloat() < 0.55F) {
                int age = random.nextFloat() < ripe ? HangingCoconutBlock.RIPE : random.nextInt(2);
                level.setBlock(p, ModBlocks.HANGING_COCONUT.defaultBlockState().setValue(HangingCoconutBlock.FACING, side.getOpposite())
                        .setValue(HangingCoconutBlock.AGE, age), Block.UPDATE_ALL);
                nuts++;
            }
        }
        if (nuts == 0) {
            Direction side = Direction.Plane.HORIZONTAL.getRandomDirection(random);
            BlockPos p = top.relative(side);
            if (level.getBlockState(p).isAir()) {
                level.setBlock(p, ModBlocks.HANGING_COCONUT.defaultBlockState().setValue(HangingCoconutBlock.FACING, side.getOpposite()),
                        Block.UPDATE_ALL);
            }
        }
        return true;
    }

    private static void leaf(LevelAccessor level, BlockPos p, BlockState leaves) {
        BlockState s = level.getBlockState(p);
        if (s.isAir() || s.canBeReplaced() && !s.liquid()) {
            level.setBlock(p, leaves, Block.UPDATE_ALL);
        }
    }

    /** A fallen coconut or two on the sand under a palm (world generation). */
    public static void scatterNuts(LevelAccessor level, BlockPos base, RandomSource random) {
        int n = random.nextInt(3);
        for (int i = 0; i < n; i++) {
            BlockPos p = base.offset(random.nextInt(7) - 3, 0, random.nextInt(7) - 3);
            for (int dy = 2; dy >= -2; dy--) {
                BlockPos q = p.above(dy);
                if (level.getBlockState(q).isAir() && level.getBlockState(q.below()).is(BlockTags.SAND)) {
                    level.setBlock(q, ModBlocks.COCONUT.defaultBlockState().setValue(CoconutBlock.SPROUT, 0), Block.UPDATE_ALL);
                    break;
                }
            }
        }
    }

    /** Leaves keep living while a palm trunk is near. */
    public static boolean nearTrunk(LevelAccessor level, BlockPos pos) {
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int dy = -3; dy <= 2; dy++) {
            for (int dx = -5; dx <= 5; dx++) {
                for (int dz = -5; dz <= 5; dz++) {
                    m.set(pos.getX() + dx, pos.getY() + dy, pos.getZ() + dz);
                    if (level.getBlockState(m).is(ModBlocks.PALM_LOG)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }
}
