package com.elementi.power;

import com.elementi.ModParticles;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.FarmlandBlock;
import net.minecraft.world.level.block.state.BlockState;

/** What water does to a block it runs over. */
public final class Water {
    private Water() {
    }

    /** Fires go out, lava becomes obsidian (or cobblestone where it was flowing). Returns whether something sizzled. */
    public static boolean quench(ServerLevel level, BlockPos pos) {
        BlockState s = level.getBlockState(pos);
        if (s.isAir()) {
            return false;
        }
        if (s.is(BlockTags.FIRE)) {
            level.removeBlock(pos, false);
            return true;
        }
        if (s.is(Blocks.LAVA)) {
            level.setBlock(pos, (s.getFluidState().isSource() ? Blocks.OBSIDIAN : Blocks.COBBLESTONE).defaultBlockState(), Block.UPDATE_ALL);
            steam(level, pos);
            return true;
        }
        if (s.is(Blocks.LAVA_CAULDRON) || s.getFluidState().is(FluidTags.LAVA)) {
            return false;
        }
        if (s.is(Blocks.MAGMA_BLOCK)) {
            steam(level, pos);
            return false;
        }
        if (CampfireBlock.isLitCampfire(s)) {
            level.setBlock(pos, s.setValue(CampfireBlock.LIT, false), Block.UPDATE_ALL);
            steam(level, pos);
            return true;
        }
        if (s.is(Blocks.FARMLAND)) {
            level.setBlock(pos, s.setValue(FarmlandBlock.MOISTURE, FarmlandBlock.MAX_MOISTURE), Block.UPDATE_CLIENTS);
        }
        return false;
    }

    public static void steam(ServerLevel level, BlockPos pos) {
        level.sendParticles(ModParticles.STEAM, pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5, 4, 0.3, 0.1, 0.3, 0.03);
    }
}
