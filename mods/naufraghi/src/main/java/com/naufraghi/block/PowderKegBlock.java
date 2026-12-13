package com.naufraghi.block;

import com.naufraghi.entity.PrimedKeg;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/** A keg of black powder: a flint and steel (or a fire charge) on the fuse, and run. */
public class PowderKegBlock extends Block {
    private static final VoxelShape SHAPE = Block.box(2.0, 0.0, 2.0, 14.0, 14.0, 14.0);

    public PowderKegBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
                                          BlockHitResult hit) {
        if (!stack.is(Items.FLINT_AND_STEEL) && !stack.is(Items.FIRE_CHARGE)) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        if (level instanceof ServerLevel server) {
            prime(server, pos, player, PrimedKeg.FUSE);
            if (stack.is(Items.FLINT_AND_STEEL)) {
                stack.hurtAndBreak(1, player, hand.asEquipmentSlot());
            } else {
                stack.consume(1, player);
            }
            level.playSound(null, pos, SoundEvents.FLINTANDSTEEL_USE, SoundSource.BLOCKS, 1.0F, 1.0F);
        }
        return InteractionResult.SUCCESS;
    }

    /** Another explosion near: it goes off too, a moment later. */
    @Override
    public void wasExploded(ServerLevel level, BlockPos pos, Explosion explosion) {
        PrimedKeg keg = new PrimedKeg(level, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, explosion.getIndirectSourceEntity());
        keg.setFuse(10 + level.getRandom().nextInt(16));
        level.addFreshEntity(keg);
    }

    @Override
    public boolean dropFromExplosion(Explosion explosion) {
        return false;
    }

    public static void prime(ServerLevel level, BlockPos pos, @Nullable LivingEntity by, int fuse) {
        level.setBlock(pos, level.getFluidState(pos).isSource() ? Blocks.WATER.defaultBlockState() : Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        PrimedKeg keg = new PrimedKeg(level, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, by);
        keg.setFuse(fuse);
        level.addFreshEntity(keg);
        level.playSound(null, keg.getX(), keg.getY(), keg.getZ(), com.naufraghi.ModSounds.KEG_FUSE, SoundSource.BLOCKS, 1.0F, 1.0F);
    }
}
