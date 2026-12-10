package com.naufraghi.block;

import com.naufraghi.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A steaming vent on the volcano: smoke and a hiss, and the stone is hot (it burns bare feet; boots
 * or careful steps are safe). It cannot be broken.
 */
public class FumaroleBlock extends Block {
    public FumaroleBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    @Override
    public void stepOn(Level level, BlockPos pos, BlockState onState, Entity entity) {
        if (!entity.isSteppingCarefully() && entity instanceof LivingEntity living
                && living.getItemBySlot(EquipmentSlot.FEET).isEmpty()) {
            entity.hurt(level.damageSources().hotFloor(), 1.0F);
        }
        super.stepOn(level, pos, onState, entity);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!level.getBlockState(pos.above()).isAir()) {
            return;
        }
        double x = pos.getX() + 0.5;
        double y = pos.getY() + 1.0;
        double z = pos.getZ() + 0.5;
        // the vents in the crater make the tall plume that shows the volcano from far away
        boolean crater = pos.getY() >= level.getSeaLevel() + 28;
        for (int i = 0; i < 2; i++) {
            level.addAlwaysVisibleParticle(crater && i == 0 ? ParticleTypes.CAMPFIRE_SIGNAL_SMOKE : ParticleTypes.CAMPFIRE_COSY_SMOKE, true,
                    x + (random.nextDouble() - 0.5) * 0.3, y, z + (random.nextDouble() - 0.5) * 0.3,
                    (random.nextDouble() - 0.5) * 0.01, 0.045 + random.nextDouble() * 0.03, (random.nextDouble() - 0.5) * 0.01);
        }
        if (random.nextInt(3) == 0) {
            level.addParticle(ParticleTypes.WHITE_SMOKE, x + (random.nextDouble() - 0.5) * 0.5, y + 0.1, z + (random.nextDouble() - 0.5) * 0.5,
                    0.0, 0.06, 0.0);
        }
        if (random.nextInt(40) == 0) {
            level.playLocalSound(x, y, z, ModSounds.FUMAROLE_HISS, SoundSource.BLOCKS, 0.5F, 0.6F + random.nextFloat() * 0.3F, false);
        }
    }
}
