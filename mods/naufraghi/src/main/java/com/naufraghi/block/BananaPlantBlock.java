package com.naufraghi.block;

import com.naufraghi.item.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.VegetationBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayList;
import java.util.List;

/**
 * A banana plant. A shoot (age 0) grows in about a day into a plant taller than a man with big
 * arching leaves (age 2), then a bunch ripens (age 3): right click to pick it, and another one
 * grows. Breaking the plant gives its shoot back (and the bunch if there is one).
 */
public class BananaPlantBlock extends VegetationBlock implements BonemealableBlock {
    public static final IntegerProperty AGE = BlockStateProperties.AGE_3;
    private static final VoxelShape[] SHAPES = {
            Block.box(5.0, 0.0, 5.0, 11.0, 6.0, 11.0),
            Block.box(3.0, 0.0, 3.0, 13.0, 14.0, 13.0),
            Block.box(3.0, 0.0, 3.0, 13.0, 28.0, 13.0),
            Block.box(3.0, 0.0, 3.0, 13.0, 28.0, 13.0)};

    public BananaPlantBlock(BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(AGE, 0));
    }

    @Override
    protected boolean mayPlaceOn(BlockState state, BlockGetter level, BlockPos pos) {
        return state.is(BlockTags.SAND) || state.is(BlockTags.DIRT);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES[state.getValue(AGE)];
    }

    @Override
    protected boolean isRandomlyTicking(BlockState state) {
        return state.getValue(AGE) < 3;
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        int age = state.getValue(AGE);
        // a random tick comes about once a minute: the plant is grown in a day, a new bunch takes half a day
        if (age < 3 && random.nextInt(age == 2 ? 9 : 5) == 0 && level.getRawBrightness(pos.above(), 0) >= 9) {
            grow(level, pos, state);
        }
    }

    private static void grow(ServerLevel level, BlockPos pos, BlockState state) {
        BlockState next = state.setValue(AGE, Math.min(3, state.getValue(AGE) + 1));
        level.setBlock(pos, next, 2);
        level.gameEvent(GameEvent.BLOCK_CHANGE, pos, GameEvent.Context.of(next));
    }

    /** How many bananas a bunch gives. */
    public static int bunch(RandomSource random) {
        return 3 + random.nextInt(3);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (state.getValue(AGE) < 3) {
            return super.useWithoutItem(state, level, pos, player, hit);
        }
        if (level instanceof ServerLevel sl) {
            pick(sl, pos, state, player);
        }
        return InteractionResult.SUCCESS;
    }

    /** Takes the bunch off (the bananas fall at the foot of the plant). */
    public static void pick(ServerLevel level, BlockPos pos, BlockState state, Player player) {
        Block.popResource(level, pos, new ItemStack(ModItems.BANANA, bunch(level.getRandom())));
        level.playSound(null, pos, SoundEvents.SWEET_BERRY_BUSH_PICK_BERRIES, SoundSource.BLOCKS, 1.0F, 0.5F + level.getRandom().nextFloat() * 0.2F);
        BlockState next = state.setValue(AGE, 2);
        level.setBlock(pos, next, 2);
        level.gameEvent(GameEvent.BLOCK_CHANGE, pos, GameEvent.Context.of(player, next));
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        List<ItemStack> drops = new ArrayList<>();
        drops.add(new ItemStack(ModItems.BANANA_SHOOT));
        if (state.getValue(AGE) == 3) {
            drops.add(new ItemStack(ModItems.BANANA, 4));
        }
        return drops;
    }

    @Override
    protected ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean includeData) {
        return new ItemStack(ModItems.BANANA_SHOOT);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(AGE);
    }

    @Override
    public boolean isValidBonemealTarget(LevelReader level, BlockPos pos, BlockState state, net.minecraft.world.level.block.BonemealSource source) {
        return state.getValue(AGE) < 3;
    }

    @Override
    public boolean isBonemealSuccess(Level level, RandomSource random, BlockPos pos, BlockState state, net.minecraft.world.level.block.BonemealSource source) {
        return true;
    }

    @Override
    public void performBonemeal(ServerLevel level, RandomSource random, BlockPos pos, BlockState state, net.minecraft.world.level.block.BonemealSource source) {
        grow(level, pos, state);
    }
}
