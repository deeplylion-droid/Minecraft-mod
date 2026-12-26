package com.soldi.block;

import com.soldi.economy.Counter;
import com.soldi.economy.Till;
import com.soldi.item.BanknoteItem;
import com.soldi.net.Net;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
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
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * The counter: a market stall two blocks tall that buys things. Right click with something in hand sells the
 * stack (sneaking, one piece); with an empty hand it shows everything you can sell and for how much.
 */
public class CounterBlock extends HorizontalDirectionalBlock {
    public static final EnumProperty<DoubleBlockHalf> HALF = BlockStateProperties.DOUBLE_BLOCK_HALF;
    /** Pixels, for the counter that faces north (the customers' side). */
    private static final double[] LOWER = {0, 0, 1, 16, 16, 15};
    private static final double[] UPPER = {0, 10, 0, 16, 16, 16, 2, 0, 5, 14, 8, 12};
    private static final VoxelShape[][] SHAPES = new VoxelShape[2][4];

    static {
        for (Direction d : Direction.Plane.HORIZONTAL) {
            SHAPES[0][d.get2DDataValue()] = turn(LOWER, d);
            SHAPES[1][d.get2DDataValue()] = turn(UPPER, d);
        }
    }

    public CounterBlock(BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(HALF, DoubleBlockHalf.LOWER));
    }

    private static VoxelShape turn(double[] b, Direction d) {
        VoxelShape out = Shapes.empty();
        for (int i = 0; i + 5 < b.length; i += 6) {
            VoxelShape s = switch (d) {
                case SOUTH -> Block.box(16 - b[i + 3], b[i + 1], 16 - b[i + 5], 16 - b[i], b[i + 4], 16 - b[i + 2]);
                case WEST -> Block.box(b[i + 2], b[i + 1], 16 - b[i + 3], b[i + 5], b[i + 4], 16 - b[i]);
                case EAST -> Block.box(16 - b[i + 5], b[i + 1], b[i], 16 - b[i + 2], b[i + 4], b[i + 3]);
                default -> Block.box(b[i], b[i + 1], b[i + 2], b[i + 3], b[i + 4], b[i + 5]);
            };
            out = Shapes.or(out, s);
        }
        return out;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, HALF);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES[state.getValue(HALF) == DoubleBlockHalf.LOWER ? 0 : 1][state.getValue(FACING).get2DDataValue()];
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }

    // ------------------------------------------------------------------ two halves

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockPos pos = context.getClickedPos();
        Level level = context.getLevel();
        if (pos.getY() >= level.getMaxY() || !level.getBlockState(pos.above()).canBeReplaced(context)) {
            return null;
        }
        return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity by, ItemStack stack) {
        level.setBlock(pos.above(), state.setValue(HALF, DoubleBlockHalf.UPPER), 3);
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction side, BlockPos otherPos,
                                     BlockState other, RandomSource random) {
        Direction mate = state.getValue(HALF) == DoubleBlockHalf.LOWER ? Direction.UP : Direction.DOWN;
        if (side == mate && !(other.is(this) && other.getValue(HALF) != state.getValue(HALF))) {
            return Blocks.AIR.defaultBlockState();
        }
        return super.updateShape(state, level, ticks, pos, side, otherPos, other, random);
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide() && state.getValue(HALF) == DoubleBlockHalf.UPPER && player.preventsBlockDrops()) {
            // in creative the lower half goes without dropping anything
            BlockPos below = pos.below();
            BlockState lower = level.getBlockState(below);
            if (lower.is(this) && lower.getValue(HALF) == DoubleBlockHalf.LOWER) {
                level.setBlock(below, Blocks.AIR.defaultBlockState(), 35);
                level.levelEvent(player, 2001, below, Block.getId(lower));
            }
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    // ------------------------------------------------------------------ selling

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
                                          BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND || stack.isEmpty() || stack.getItem() instanceof BanknoteItem) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        if (player instanceof ServerPlayer p) {
            if (Counter.sell(p, stack, player.isSecondaryUseActive())) {
                level.playSound(null, pos, com.soldi.ModSounds.SALE, net.minecraft.sounds.SoundSource.BLOCKS, 0.7F, 0.95F + level.getRandom().nextFloat() * 0.1F);
            }
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer p) {
            if (Till.wallet(p) == null) {
                p.sendOverlayMessage(Component.translatable("soldi.msg.counter_closed"));
            } else {
                BlockPos base = state.getValue(HALF) == DoubleBlockHalf.LOWER ? pos : pos.below();
                Net.send(p, new Net.OpenCounter(base.asLong()));
            }
        }
        return InteractionResult.SUCCESS;
    }
}
