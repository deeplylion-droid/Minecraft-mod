package com.tsunami.block;

import com.tsunami.bunker.Rooms;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A piece of furniture of a room that looks somewhere: a click makes the room do its job. */
public class FurnitureBlock extends HorizontalDirectionalBlock {
    private final VoxelShape shape;
    private final VoxelShape collision;

    public FurnitureBlock(BlockBehaviour.Properties properties, double height) {
        this(properties, height, height);
    }

    /** The outline is {@code height} px tall, but you stand on it at {@code collision} px (the treadmill's belt). */
    public FurnitureBlock(BlockBehaviour.Properties properties, double height, double collision) {
        super(properties);
        this.shape = Block.box(0.0, 0.0, 0.0, 16.0, height, 16.0);
        this.collision = collision == height ? this.shape : Block.box(0.0, 0.0, 0.0, 16.0, collision, 16.0);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return this.shape;
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return this.collision;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer sp) {
            Rooms.use(sp, pos, state);
        }
        return InteractionResult.SUCCESS;
    }
}
