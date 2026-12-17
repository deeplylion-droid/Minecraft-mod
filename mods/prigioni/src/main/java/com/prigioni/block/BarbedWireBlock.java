package com.prigioni.block;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.WebBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Barbed wire on top of the walls: it holds you like a cobweb and it hurts. */
public class BarbedWireBlock extends WebBlock {
    public BarbedWireBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity, InsideBlockEffectApplier effects, boolean precise) {
        entity.makeStuckInBlock(state, new Vec3(0.3, 0.1, 0.3));
        if (level instanceof ServerLevel sl && entity instanceof LivingEntity le && le.tickCount % 10 == 0) {
            le.hurtServer(sl, sl.damageSources().cactus(), 1.0F);
        }
    }
}
