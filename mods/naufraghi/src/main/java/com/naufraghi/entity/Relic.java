package com.naufraghi.entity;

import com.naufraghi.escape.Temple;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The relic of the sunken temple: the tide blade floating over its altar, turning slowly in a halo of
 * light. Who touches it takes it, and wakes the temple's guardian. Nothing else moves or hurts it.
 */
public class Relic extends Entity {
    /** Where the guardian waits (above the temple's roof), as a block position; none if unknown. */
    private long guard = Long.MIN_VALUE;

    public Relic(EntityType<? extends Relic> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.blocksBuilding = false;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
    }

    public void setGuard(BlockPos at) {
        this.guard = at.asLong();
    }

    public @Nullable BlockPos guardSpot() {
        return this.guard == Long.MIN_VALUE ? null : BlockPos.of(this.guard);
    }

    @Override
    public void tick() {
        super.tick();
        this.setDeltaMovement(Vec3.ZERO);
        Level level = this.level();
        if (level.isClientSide() && this.tickCount % 3 == 0) {
            double a = this.tickCount * 0.21;
            level.addParticle(ParticleTypes.GLOW, this.getX() + Math.cos(a) * 0.55, this.getY() + 0.3 + this.random.nextDouble() * 1.1,
                    this.getZ() + Math.sin(a) * 0.55, 0.0, 0.02, 0.0);
            if (this.random.nextInt(4) == 0) {
                level.addParticle(ParticleTypes.BUBBLE, this.getX() + this.random.nextGaussian() * 0.3, this.getY() + 0.2,
                        this.getZ() + this.random.nextGaussian() * 0.3, 0.0, 0.08, 0.0);
            }
        }
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand, Vec3 location) {
        if (hand != InteractionHand.MAIN_HAND || player.isSpectator()) {
            return InteractionResult.PASS;
        }
        if (player instanceof ServerPlayer sp && !this.isRemoved()) {
            Temple.takeRelic(sp, this);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        // a hit grabs it as well as a click does
        if (!this.isRemoved() && source.getEntity() instanceof ServerPlayer sp && !sp.isSpectator() && source.getDirectEntity() == sp) {
            Temple.takeRelic(sp, this);
            return true;
        }
        return false;
    }

    @Override
    public boolean isPickable() {
        return !this.isRemoved();
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean isPushedByFluid() {
        return false;
    }

    @Override
    public boolean fireImmune() {
        return true;
    }

    @Override
    public boolean isIgnoringBlockTriggers() {
        return true;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 96 * 96;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        output.putLong("Guard", this.guard);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        this.guard = input.getLongOr("Guard", Long.MIN_VALUE);
    }
}
