package com.tsunami.block;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.TransparentBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;

/** The glass of the dome: it cracks under the pressure of a flood and can be blown out by a breach. */
public class DomeGlassBlock extends TransparentBlock {
    public DomeGlassBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    public static boolean isGlass(Block block) {
        return block instanceof DomeGlassBlock;
    }
}
