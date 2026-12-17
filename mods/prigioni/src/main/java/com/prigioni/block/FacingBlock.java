package com.prigioni.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/** A block that faces whoever places it, with a shape given in pixels for the north facing (turned for the others). */
public class FacingBlock extends HorizontalDirectionalBlock {
    private final VoxelShape[] shapes = new VoxelShape[4];

    public FacingBlock(BlockBehaviour.Properties properties, double... box) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
        for (Direction d : Direction.Plane.HORIZONTAL) {
            this.shapes[d.get2DDataValue()] = box.length >= 6 ? turn(box, d) : Shapes.block();
        }
    }

    /** A box given for the north facing (x1 y1 z1 x2 y2 z2 in pixels, several boxes in a row), turned to {@code d}. */
    public static VoxelShape turn(double[] box, Direction d) {
        VoxelShape out = Shapes.empty();
        for (int i = 0; i + 5 < box.length; i += 6) {
            double x1 = box[i];
            double y1 = box[i + 1];
            double z1 = box[i + 2];
            double x2 = box[i + 3];
            double y2 = box[i + 4];
            double z2 = box[i + 5];
            VoxelShape s = switch (d) {
                case SOUTH -> Block.box(16 - x2, y1, 16 - z2, 16 - x1, y2, 16 - z1);
                case WEST -> Block.box(z1, y1, 16 - x2, z2, y2, 16 - x1);
                case EAST -> Block.box(16 - z2, y1, x1, 16 - z1, y2, x2);
                default -> Block.box(x1, y1, z1, x2, y2, z2);
            };
            out = Shapes.or(out, s);
        }
        return out;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return this.shapes[state.getValue(FACING).get2DDataValue()];
    }

    /**
     * A bench, a treadmill, a sign or a terminal is in the way: walk round it (vanilla only avoids full blocks, so
     * the NPCs pushed against them). Low ones (the runway lights) and those without collision (the cameras) stay passable.
     */
    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        if (type == PathComputationType.WATER) {
            return false;
        }
        VoxelShape c = state.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
        return c.isEmpty() || c.max(Direction.Axis.Y) <= 0.25;
    }
}
