package com.ascensore.world;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/** One of the four corners of a big tile (two blocks by two). */
public class TileBlock extends Block {
    public static final IntegerProperty PART = IntegerProperty.create("part", 0, 3);

    public TileBlock(BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(PART, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(PART);
    }

    /** The right corner for this place. */
    public BlockState at(int x, int z) {
        return this.defaultBlockState().setValue(PART, (x & 1) + 2 * (z & 1));
    }
}
