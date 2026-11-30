package com.naufraghi.entity;

import com.naufraghi.ModSounds;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * The grappling hook on its rope: thrown, it floats where it lands; whatever drifts against it gets
 * caught; reeled in (use the hook again), it comes back dragging its catch to the thrower's hands.
 */
public class HookEntity extends ThrowableProjectile {
    public static final int FLYING = 0;
    public static final int FLOATING = 1;
    public static final int REELING = 2;
    public static final int STUCK = 3;
    public static final double MAX_ROPE = 26.0;
    private static final EntityDataAccessor<Integer> STATE = SynchedEntityData.defineId(HookEntity.class, EntityDataSerializers.INT);

    public HookEntity(EntityType<? extends HookEntity> type, Level level) {
        super(type, level);
    }

    public static HookEntity throwFrom(ServerLevel level, Player player, float power) {
        HookEntity h = new HookEntity(ModEntities.HOOK, level);
        h.setOwner(player);
        h.setPos(player.getX(), player.getEyeY() - 0.15, player.getZ());
        h.shootFromRotation(player, player.getXRot(), player.getYRot(), 0.0F, 0.6F + 1.3F * power, 1.0F);
        level.addFreshEntity(h);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.HOOK_THROW, SoundSource.PLAYERS, 1.0F, 0.9F + power * 0.2F);
        return h;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(STATE, FLYING);
    }

    public int state() {
        return this.entityData.get(STATE);
    }

    public void reel() {
        if (this.state() != REELING) {
            this.entityData.set(STATE, REELING);
            this.level().playSound(null, this.getX(), this.getY(), this.getZ(), ModSounds.HOOK_REEL, SoundSource.PLAYERS, 0.8F, 1.0F);
        }
    }

    public @Nullable Player thrower() {
        return this.getOwner() instanceof Player p ? p : null;
    }

    /** The hook a player has out, if any. */
    public static @Nullable HookEntity of(Player p) {
        List<HookEntity> hooks = p.level().getEntitiesOfClass(HookEntity.class, p.getBoundingBox().inflate(MAX_ROPE + 8.0),
                h -> h.getOwner() == p && h.isAlive());
        return hooks.isEmpty() ? null : hooks.getFirst();
    }

    @Override
    public void tick() {
        Player owner = this.thrower();
        if (!this.level().isClientSide() && (owner == null || !owner.isAlive() || owner.level() != this.level())) {
            this.discard();
            return;
        }
        int state = this.state();
        if (state == FLYING) {
            super.tick();
            if (this.isInWater() && !this.level().isClientSide()) {
                this.entityData.set(STATE, FLOATING);
                this.setDeltaMovement(Vec3.ZERO);
                this.level().playSound(null, this.getX(), this.getY(), this.getZ(), ModSounds.HOOK_SPLASH, SoundSource.PLAYERS, 1.0F, 1.0F);
            }
        } else {
            this.baseTick();
            if (this.level() instanceof ServerLevel level && owner != null) {
                if (state == FLOATING) {
                    double surface = Raft.surface(level, this.getX(), this.getY(), this.getZ());
                    if (!Double.isNaN(surface)) {
                        this.setPos(this.getX(), surface - 0.08, this.getZ());
                    }
                } else if (state == REELING) {
                    Vec3 hand = owner.position().add(0.0, owner.getBbHeight() * 0.55, 0.0);
                    Vec3 to = hand.subtract(this.position());
                    double d = to.length();
                    if (d < 1.4) {
                        this.land(level, owner);
                        return;
                    }
                    Vec3 step = to.scale(Math.min(0.5, d) / d);
                    // on the water it skims the surface; out of it, straight to the hand
                    double surface = Raft.surface(level, this.getX(), this.getY(), this.getZ());
                    Vec3 next = this.position().add(step);
                    if (!Double.isNaN(surface) && d > 3.0) {
                        next = new Vec3(next.x, Math.max(next.y, surface - 0.08), next.z);
                    }
                    this.setPos(next);
                    if (this.tickCount % 4 == 0) {
                        level.sendParticles(ParticleTypes.SPLASH, this.getX(), this.getY() + 0.1, this.getZ(), 3, 0.1, 0.0, 0.1, 0.05);
                    }
                }
                if (this.distanceTo(owner) > MAX_ROPE) {
                    this.reel();
                }
                this.catchAround(level);
            }
        }
    }

    /** Debris and items floating against the hook get caught on it. */
    private void catchAround(ServerLevel level) {
        if (this.state() == STUCK) {
            return;
        }
        for (Debris d : level.getEntitiesOfClass(Debris.class, this.getBoundingBox().inflate(1.1))) {
            if (d.hookedTo() < 0) {
                d.hookTo(this);
                level.playSound(null, d.getX(), d.getY(), d.getZ(), ModSounds.HOOK_CATCH, SoundSource.PLAYERS, 0.9F, 1.0F);
            }
        }
        for (ItemEntity i : level.getEntitiesOfClass(ItemEntity.class, this.getBoundingBox().inflate(0.8), ItemEntity::isInWater)) {
            i.setPos(this.getX(), this.getY(), this.getZ());
            i.setDeltaMovement(Vec3.ZERO);
        }
    }

    /** Back in the hands: everything caught goes into the inventory. */
    private void land(ServerLevel level, Player owner) {
        for (Debris d : level.getEntitiesOfClass(Debris.class, this.getBoundingBox().inflate(3.0), d -> d.hookedTo() == this.getId())) {
            d.collect(level, owner);
        }
        for (ItemEntity i : level.getEntitiesOfClass(ItemEntity.class, this.getBoundingBox().inflate(1.5))) {
            owner.getInventory().placeItemBackInInventory(i.getItem().copy(), net.minecraft.util.Prediction.SERVER_ONLY);
            i.discard();
        }
        this.discard();
    }

    @Override
    protected void onHitEntity(EntityHitResult hit) {
        if (hit.getEntity() instanceof Debris d && this.level() instanceof ServerLevel) {
            d.hookTo(this);
            this.entityData.set(STATE, FLOATING);
            this.setDeltaMovement(Vec3.ZERO);
        }
    }

    @Override
    protected boolean canHitEntity(Entity target) {
        return target instanceof Debris;
    }

    @Override
    protected void onHitBlock(BlockHitResult hit) {
        super.onHitBlock(hit);
        if (!this.level().isClientSide()) {
            this.entityData.set(STATE, STUCK);
            this.setDeltaMovement(Vec3.ZERO);
        }
    }

    @Override
    protected double getDefaultGravity() {
        return 0.04;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 96.0 * 96.0;
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.discard(); // hooks are not kept across restarts
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
    }
}
