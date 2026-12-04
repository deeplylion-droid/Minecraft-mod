package com.naufraghi.block;

import com.naufraghi.ModDamage;
import com.naufraghi.ModSounds;
import com.naufraghi.item.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.InsideBlockEffectApplier;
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
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.List;

/**
 * A sea urchin on the sea bed in the shallows: step on it barefoot and its spines go in (sandals or
 * any boots save the feet). Break it to take it: good to eat raw, and Tobia likes them.
 */
public class SeaUrchinBlock extends Block implements SimpleWaterloggedBlock {
    public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;
    private static final VoxelShape SHAPE = Block.box(4.0, 0.0, 4.0, 12.0, 7.0, 12.0);
    /** Ticks between two pricks of the same foot. */
    private static final int AGAIN = 30;
    private static final java.util.Map<LivingEntity, Long> PRICKED = new java.util.WeakHashMap<>();

    public SeaUrchinBlock(BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(WATERLOGGED, true));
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
        return this.defaultBlockState().setValue(WATERLOGGED, fluid.getType() == Fluids.WATER);
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction directionToNeighbour,
                                     BlockPos neighbourPos, BlockState neighbourState, RandomSource random) {
        if (state.getValue(WATERLOGGED)) {
            ticks.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
        }
        return directionToNeighbour == Direction.DOWN && !state.canSurvive(level, pos)
                ? Blocks.AIR.defaultBlockState()
                : super.updateShape(state, level, ticks, pos, directionToNeighbour, neighbourPos, neighbourState, random);
    }

    @Override
    protected FluidState getFluidState(BlockState state) {
        return state.getValue(WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(state);
    }

    /** Picked up with bare hands it pricks; with anything in the hand (a knife, a stick) it does not. */
    @Override
    protected void attack(BlockState state, Level level, BlockPos pos, Player player) {
        if (level instanceof ServerLevel sl && player.getMainHandItem().isEmpty() && !player.isCreative()) {
            player.hurtServer(sl, sl.damageSources().source(com.naufraghi.ModDamage.URCHIN), 1.0F);
            sl.playSound(null, pos, com.naufraghi.ModSounds.URCHIN_PRICK, net.minecraft.sounds.SoundSource.BLOCKS, 0.8F, 1.1F);
            player.sendOverlayMessage(net.minecraft.network.chat.Component.translatable("naufraghi.urchin.hand"));
        }
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity, InsideBlockEffectApplier effectApplier, boolean isPrecise) {
        if (!(level instanceof ServerLevel sl) || !(entity instanceof LivingEntity living) || !living.isAlive() || living.isSpectator()) {
            return;
        }
        // only feet (and bodies) that come down on it: swimming over it is safe
        if (living.getY() > pos.getY() + 0.45 || living instanceof net.minecraft.world.entity.animal.fish.WaterAnimal
                || !(living instanceof Player) && !(living instanceof net.minecraft.world.entity.Mob)) {
            return;
        }
        if (!living.getItemBySlot(EquipmentSlot.FEET).isEmpty()) {
            return;
        }
        long now = sl.getGameTime();
        Long last = PRICKED.get(living);
        if (last != null && now >= last && now - last < AGAIN) {
            return;
        }
        PRICKED.put(living, now);
        if (living.hurtServer(sl, sl.damageSources().source(ModDamage.URCHIN), 2.0F)) {
            sl.playSound(null, pos, ModSounds.URCHIN_PRICK, SoundSource.BLOCKS, 0.9F, 0.9F + sl.getRandom().nextFloat() * 0.2F);
            if (living instanceof ServerPlayer p) {
                p.sendSystemMessage(net.minecraft.network.chat.Component.translatable("naufraghi.urchin.prick"), true);
            }
        }
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        return List.of(new ItemStack(ModItems.SEA_URCHIN));
    }

    @Override
    protected ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean includeData) {
        return new ItemStack(ModItems.SEA_URCHIN);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(WATERLOGGED);
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return true;
    }
}
