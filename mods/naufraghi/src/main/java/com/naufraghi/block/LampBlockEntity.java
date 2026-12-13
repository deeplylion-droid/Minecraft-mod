package com.naufraghi.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Only there so that the client draws the turning beam (see LampRenderer). */
public class LampBlockEntity extends BlockEntity {
    public LampBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.LAMP_ENTITY, pos, state);
    }
}
