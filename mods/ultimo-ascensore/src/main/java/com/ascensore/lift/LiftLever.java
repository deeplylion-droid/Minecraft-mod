package com.ascensore.lift;

import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** The lever of the lift: it looks like the one everybody knows, but it is much easier to hit when one is in a hurry. What it does is in the lift. */
public class LiftLever extends LeverBlock {
    private static final Map<AttachFace, Map<Direction, VoxelShape>> WIDE = Shapes.rotateAttachFace(Block.boxZ(15.0, 15.0, 8.0, 16.0));

    public LiftLever(BlockBehaviour.Properties properties) {
        super(properties);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return WIDE.get(state.getValue(FACE)).get(state.getValue(FACING));
    }

    @Override
    protected boolean isSignalSource(BlockState state) {
        return false;
    }
}
