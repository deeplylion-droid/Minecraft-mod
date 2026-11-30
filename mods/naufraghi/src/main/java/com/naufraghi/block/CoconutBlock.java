package com.naufraghi.block;

import com.naufraghi.ModDamage;
import com.naufraghi.ModSounds;
import com.naufraghi.world.PalmGrower;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Fallable;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A whole coconut lying on the ground. Hit it and it cracks (three cracks, then it splits in two
 * halves full of water); left alone on sand or earth it sprouts and, in time, grows into a palm.
 */
public class CoconutBlock extends Block implements Fallable {
    public static final IntegerProperty CRACKS = IntegerProperty.create("cracks", 0, 3);
    public static final IntegerProperty SPROUT = IntegerProperty.create("sprout", 0, 3);
    private static final VoxelShape SHAPE = Block.box(4.5, 0.0, 4.5, 11.5, 7.0, 11.5);

    public CoconutBlock(BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(CRACKS, 0).setValue(SPROUT, 0));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        BlockPos below = pos.below();
        return level.getBlockState(below).isFaceSturdy(level, below, Direction.UP);
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction directionToNeighbour,
                                     BlockPos neighbourPos, BlockState neighbourState, RandomSource random) {
        return directionToNeighbour == Direction.DOWN && !state.canSurvive(level, pos)
                ? Blocks.AIR.defaultBlockState()
                : super.updateShape(state, level, ticks, pos, directionToNeighbour, neighbourPos, neighbourState, random);
    }

    @Override
    protected boolean isRandomlyTicking(BlockState state) {
        return state.getValue(CRACKS) == 0;
    }

    /** Whole coconuts on sand, earth or grass, under the open sky, sprout and become palms. */
    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (state.getValue(CRACKS) != 0 || !level.canSeeSky(pos.above()) || random.nextInt(4) != 0) {
            return;
        }
        BlockState soil = level.getBlockState(pos.below());
        if (!soil.is(BlockTags.SAND) && !soil.is(BlockTags.DIRT)) {
            return;
        }
        int sprout = state.getValue(SPROUT);
        if (sprout < 3) {
            level.setBlock(pos, state.setValue(SPROUT, sprout + 1), Block.UPDATE_CLIENTS);
        } else if (random.nextInt(3) == 0) {
            PalmGrower.grow(level, pos, random);
        }
    }

    @Override
    public void onLand(Level level, BlockPos pos, BlockState state, BlockState replacedBlock, FallingBlockEntity entity) {
        level.playSound(null, pos, ModSounds.COCONUT_THUD, SoundSource.BLOCKS, 1.0F, 0.9F + level.getRandom().nextFloat() * 0.2F);
    }

    @Override
    public DamageSource getFallDamageSource(Entity entity) {
        return entity.damageSources().source(ModDamage.COCONUT, entity);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(CRACKS, SPROUT);
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }
}
