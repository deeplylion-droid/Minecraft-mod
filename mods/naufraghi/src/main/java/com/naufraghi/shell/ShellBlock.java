package com.naufraghi.shell;

import com.naufraghi.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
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
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.List;

/**
 * A collection shell lying on the sand or on the sea bed, one of fifteen kinds. No collision; right
 * click (or break it) to pick it up. It twinkles now and then so it can be spotted from a few blocks;
 * the ghost shell glows and is gone with the daylight.
 */
public class ShellBlock extends HorizontalDirectionalBlock implements SimpleWaterloggedBlock {
    public static final IntegerProperty KIND = IntegerProperty.create("kind", 0, ShellKind.COUNT - 1);
    public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;
    private static final VoxelShape SHAPE = Block.box(3.0, 0.0, 3.0, 13.0, 4.0, 13.0);

    public ShellBlock(BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(KIND, 0).setValue(WATERLOGGED, false));
    }

    public static ShellKind kind(BlockState state) {
        return ShellKind.byIndex(state.getValue(KIND));
    }

    public static BlockState state(Block block, ShellKind kind, Direction facing, boolean wet) {
        return block.defaultBlockState().setValue(KIND, kind.ordinal()).setValue(FACING, facing).setValue(WATERLOGGED, wet);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.empty();
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        BlockPos below = pos.below();
        return level.getBlockState(below).isFaceSturdy(level, below, Direction.UP);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        FluidState fluid = context.getLevel().getFluidState(context.getClickedPos());
        return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite())
                .setValue(WATERLOGGED, fluid.getType() == Fluids.WATER);
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction directionToNeighbour,
                                     BlockPos neighbourPos, BlockState neighbourState, RandomSource random) {
        if (state.getValue(WATERLOGGED)) {
            ticks.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
        }
        return directionToNeighbour == Direction.DOWN && !state.canSurvive(level, pos)
                ? (state.getValue(WATERLOGGED) ? Blocks.WATER.defaultBlockState() : Blocks.AIR.defaultBlockState())
                : super.updateShape(state, level, ticks, pos, directionToNeighbour, neighbourPos, neighbourState, random);
    }

    @Override
    protected FluidState getFluidState(BlockState state) {
        return state.getValue(WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(state);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, KIND, WATERLOGGED);
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return true;
    }

    // ------------------------------------------------------------------ picking it up

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel server) {
            ItemStack stack = new ItemStack(kind(state).item());
            level.setBlock(pos, state.getValue(WATERLOGGED) ? Blocks.WATER.defaultBlockState() : Blocks.AIR.defaultBlockState(), 3);
            player.getInventory().placeItemBackInInventory(stack, net.minecraft.util.Prediction.SERVER_ONLY);
            server.playSound(null, pos.getX() + 0.5, pos.getY() + 0.2, pos.getZ() + 0.5, ModSounds.SHELL_PICKUP, SoundSource.PLAYERS, 0.8F,
                    0.9F + level.getRandom().nextFloat() * 0.3F);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        return List.of(new ItemStack(kind(state).item()));
    }

    @Override
    protected ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean includeData) {
        return new ItemStack(kind(state).item());
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
        Tide.forget(level, pos);
        super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
    }

    // ------------------------------------------------------------------ the ghost shell fades with the day

    @Override
    protected boolean isRandomlyTicking(BlockState state) {
        return kind(state) == ShellKind.GHOST;
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (kind(state) == ShellKind.GHOST && level.isBrightOutside() && Tide.isTidal(level, pos)) {
            level.sendParticles(ParticleTypes.GLOW, pos.getX() + 0.5, pos.getY() + 0.3, pos.getZ() + 0.5, 10, 0.2, 0.2, 0.2, 0.02);
            level.setBlock(pos, state.getValue(WATERLOGGED) ? Blocks.WATER.defaultBlockState() : Blocks.AIR.defaultBlockState(), 3);
        }
    }

    // ------------------------------------------------------------------ twinkles

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        ShellKind kind = kind(state);
        int chance = kind == ShellKind.GHOST ? 2 : kind == ShellKind.GOLDEN ? 3 : kind.tier == ShellKind.Tier.COMMON ? 9 : 6;
        if (random.nextInt(chance) != 0) {
            return;
        }
        ParticleOptions p = kind == ShellKind.GHOST ? ParticleTypes.GLOW : kind == ShellKind.GOLDEN ? ParticleTypes.WAX_ON : ParticleTypes.WAX_OFF;
        level.addParticle(p, pos.getX() + 0.3 + random.nextDouble() * 0.4, pos.getY() + 0.15 + random.nextDouble() * 0.25,
                pos.getZ() + 0.3 + random.nextDouble() * 0.4, 0.0, 0.01, 0.0);
    }
}
