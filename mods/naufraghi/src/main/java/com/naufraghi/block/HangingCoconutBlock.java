package com.naufraghi.block;

import com.naufraghi.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

import java.util.Map;

/**
 * A coconut hanging on the side of a palm trunk, right under the fronds. It ripens (green, yellowish,
 * brown) and a ripe one falls by itself now and then, or when someone shakes the trunk; it lands as a
 * coconut on the ground (and on the head of whoever is under it).
 */
public class HangingCoconutBlock extends HorizontalDirectionalBlock {
    public static final IntegerProperty AGE = BlockStateProperties.AGE_2;
    public static final int RIPE = 2;
    /** Facing = the side where the trunk is; the nut leans on that side of its block. */
    private static final Map<Direction, VoxelShape> SHAPES = Shapes.rotateHorizontal(Block.box(4.5, 3.0, 0.0, 11.5, 10.0, 7.0));

    public HangingCoconutBlock(BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(AGE, 0));
    }

    @Override
    protected boolean isRandomlyTicking(BlockState state) {
        return true;
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        int age = state.getValue(AGE);
        if (age < RIPE) {
            if (random.nextInt(6) == 0) {
                level.setBlock(pos, state.setValue(AGE, age + 1), Block.UPDATE_CLIENTS);
            }
        } else if (random.nextInt(40) == 0) {
            drop(level, pos, state);
        }
    }

    /** A ripe coconut lets go: it falls as a coconut block (and hurts whoever it lands on). */
    public static void drop(ServerLevel level, BlockPos pos, BlockState state) {
        BlockState ground = ModBlocks.COCONUT.defaultBlockState();
        level.removeBlock(pos, false);
        FallingBlockEntity falling = FallingBlockEntity.fall(level, pos, ground);
        falling.setHurtsEntities(1.5F, 6);
        level.playSound(null, pos, ModSounds.COCONUT_RUSTLE, SoundSource.BLOCKS, 0.7F, 0.9F + level.getRandom().nextFloat() * 0.2F);
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return level.getBlockState(pos.relative(state.getValue(FACING))).is(ModBlocks.PALM_LOG);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(FACING));
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = this.defaultBlockState();
        for (Direction direction : context.getNearestLookingDirections()) {
            if (direction.getAxis().isHorizontal()) {
                state = state.setValue(FACING, direction);
                if (state.canSurvive(context.getLevel(), context.getClickedPos())) {
                    return state;
                }
            }
        }
        return null;
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction directionToNeighbour,
                                     BlockPos neighbourPos, BlockState neighbourState, RandomSource random) {
        return directionToNeighbour == state.getValue(FACING) && !state.canSurvive(level, pos)
                ? net.minecraft.world.level.block.Blocks.AIR.defaultBlockState()
                : super.updateShape(state, level, ticks, pos, directionToNeighbour, neighbourPos, neighbourState, random);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, AGE);
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }

    /** The trunk was shaken: every ripe coconut on this palm falls. */
    public static int shake(Level level, BlockPos top) {
        if (!(level instanceof ServerLevel server)) {
            return 0;
        }
        int n = 0;
        for (BlockPos p : BlockPos.betweenClosed(top.offset(-2, -2, -2), top.offset(2, 1, 2))) {
            BlockState s = level.getBlockState(p);
            if (s.is(ModBlocks.HANGING_COCONUT) && s.getValue(AGE) == RIPE) {
                drop(server, p.immutable(), s);
                n++;
            }
        }
        return n;
    }
}
