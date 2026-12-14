package com.tsunami.block;

import com.tsunami.bunker.Rooms;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Furniture two blocks tall (the healing pod, the potion machine): a click on either half works. */
public class TallFurnitureBlock extends HorizontalDirectionalBlock {
    public static final EnumProperty<DoubleBlockHalf> HALF = BlockStateProperties.DOUBLE_BLOCK_HALF;
    /** The pod is open in front: the player walks in, so only the back and the sides stop. */
    private final boolean walkIn;

    public TallFurnitureBlock(BlockBehaviour.Properties properties, boolean walkIn) {
        super(properties);
        this.walkIn = walkIn;
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(HALF, DoubleBlockHalf.LOWER));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, HALF);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockPos pos = context.getClickedPos();
        Level level = context.getLevel();
        if (pos.getY() >= level.getMaxY() || !level.getBlockState(pos.above()).canBeReplaced(context)) {
            return null;
        }
        return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity by, ItemStack itemStack) {
        level.setBlockAndUpdate(pos.above(), state.setValue(HALF, DoubleBlockHalf.UPPER));
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction dir,
            BlockPos neighbourPos, BlockState neighbourState, RandomSource random) {
        DoubleBlockHalf half = state.getValue(HALF);
        if (dir.getAxis() == Direction.Axis.Y && (half == DoubleBlockHalf.LOWER) == (dir == Direction.UP)) {
            if (!neighbourState.is(this) || neighbourState.getValue(HALF) == half) {
                return Blocks.AIR.defaultBlockState();
            }
        }
        return state;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.block();
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (!this.walkIn) {
            return Shapes.block();
        }
        // the back wall and the two side panels, 2 px thick
        VoxelShape back = switch (state.getValue(FACING)) {
            case SOUTH -> Block.box(0.0, 0.0, 0.0, 16.0, 16.0, 2.0);
            case EAST -> Block.box(0.0, 0.0, 0.0, 2.0, 16.0, 16.0);
            case WEST -> Block.box(14.0, 0.0, 0.0, 16.0, 16.0, 16.0);
            default -> Block.box(0.0, 0.0, 14.0, 16.0, 16.0, 16.0);
        };
        VoxelShape sides = state.getValue(FACING).getAxis() == Direction.Axis.Z
                ? Shapes.or(Block.box(0.0, 0.0, 0.0, 2.0, 16.0, 16.0), Block.box(14.0, 0.0, 0.0, 16.0, 16.0, 16.0))
                : Shapes.or(Block.box(0.0, 0.0, 0.0, 16.0, 16.0, 2.0), Block.box(0.0, 0.0, 14.0, 16.0, 16.0, 16.0));
        VoxelShape floor = state.getValue(HALF) == DoubleBlockHalf.LOWER ? Block.box(0.0, 0.0, 0.0, 16.0, 2.0, 16.0) : Shapes.empty();
        return Shapes.or(back, sides, floor);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer sp) {
            Rooms.use(sp, state.getValue(HALF) == DoubleBlockHalf.UPPER ? pos.below() : pos, state);
        }
        return InteractionResult.SUCCESS;
    }
}
