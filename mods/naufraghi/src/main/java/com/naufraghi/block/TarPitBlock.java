package com.naufraghi.block;

import com.naufraghi.ModSounds;
import com.naufraghi.item.ModItems;
import com.naufraghi.tobia.Glyphs;
import com.naufraghi.tobia.Signs;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A pool of natural tar in the mangrove swamp. Sticky: you sink in and walk slowly. Scoop the tar with
 * an empty coconut shell or a glass bottle; the pool seeps full again in a few minutes. It cannot be dug up.
 */
public class TarPitBlock extends Block {
    public static final BooleanProperty FULL = BooleanProperty.create("full");
    private static final VoxelShape SHAPE = Block.column(16.0, 0.0, 13.0);
    /** Chance per random tick that an empty pool fills again (about every six minutes). */
    private static final float SEEP = 0.2F;

    public TarPitBlock(BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FULL, true));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FULL);
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected boolean isRandomlyTicking(BlockState state) {
        return !state.getValue(FULL);
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (random.nextFloat() < SEEP) {
            level.setBlock(pos, state.setValue(FULL, true), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
                                          BlockHitResult hit) {
        if (!stack.is(ModItems.COCONUT_SHELL) && !stack.is(Items.GLASS_BOTTLE)) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        if (!state.getValue(FULL)) {
            if (level.isClientSide()) {
                player.sendOverlayMessage(Signs.component(Signs.of(ModItems.TAR, Glyphs.CROSS, Glyphs.HOURGLASS)));
            }
            return InteractionResult.SUCCESS;
        }
        if (level instanceof ServerLevel sl) {
            stack.consume(1, player);
            ItemStack tar = new ItemStack(ModItems.TAR);
            if (!player.getInventory().add(tar) && !tar.isEmpty()) {
                net.minecraft.world.entity.item.ItemEntity e = new net.minecraft.world.entity.item.ItemEntity(sl, player.getX(), player.getY() + 0.5,
                        player.getZ(), tar);
                e.setNoPickUpDelay();
                sl.addFreshEntity(e);
            }
            sl.setBlock(pos, state.setValue(FULL, false), Block.UPDATE_CLIENTS);
            sl.playSound(null, pos, ModSounds.TAR_COLLECT, SoundSource.BLOCKS, 1.0F, 0.8F + sl.getRandom().nextFloat() * 0.2F);
            sl.sendParticles(ParticleTypes.SQUID_INK, pos.getX() + 0.5, pos.getY() + 0.85, pos.getZ() + 0.5, 6, 0.2, 0.02, 0.2, 0.01);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (state.getValue(FULL) && random.nextInt(6) == 0 && level.getBlockState(pos.above()).isAir()) {
            double x = pos.getX() + 0.2 + random.nextDouble() * 0.6;
            double z = pos.getZ() + 0.2 + random.nextDouble() * 0.6;
            level.addParticle(ParticleTypes.BUBBLE_POP, x, pos.getY() + 0.82, z, 0.0, 0.01, 0.0);
            if (random.nextInt(4) == 0) {
                level.playLocalSound(x, pos.getY() + 0.8, z, ModSounds.TAR_BUBBLE, SoundSource.BLOCKS, 0.3F, 0.7F + random.nextFloat() * 0.3F, false);
            }
        }
    }
}
