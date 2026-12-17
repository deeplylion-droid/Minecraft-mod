package com.tsunami.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.EntityCollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Quicksand left by the sand tsunami: you sink into it slowly (like powder snow, but heavier), the items and
 * the blocks stand on it.
 */
public class QuicksandBlock extends Block {
    /** How much it slows (the rest of the movement each tick). */
    private static final Vec3 STUCK = new Vec3(0.45, 0.2, 0.45);

    public QuicksandBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (context instanceof EntityCollisionContext ec && ec.getEntity() instanceof LivingEntity) {
            // the creatures sink: a thin floor at the bottom so they stop at one block
            return Block.box(0.0, 0.0, 0.0, 16.0, 1.0, 16.0);
        }
        return Shapes.block();
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity, InsideBlockEffectApplier effects, boolean intersects) {
        if (entity instanceof LivingEntity living) {
            living.makeStuckInBlock(state, STUCK);
            if (level instanceof ServerLevel server && server.getGameTime() % 10 == 0) {
                server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SAND.defaultBlockState()), living.getX(), pos.getY() + 1.0,
                        living.getZ(), 4, 0.3, 0.05, 0.3, 0.05);
            }
        }
    }

    @Override
    protected VoxelShape getVisualShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.empty();
    }
}
