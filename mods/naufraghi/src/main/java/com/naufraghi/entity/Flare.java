package com.naufraghi.entity;

import com.naufraghi.ModSounds;
import com.naufraghi.item.ModItems;
import com.naufraghi.rescue.Ships;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ItemSupplier;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * A signal flare: it climbs with a hiss, then hangs in the sky and sinks slowly, burning red for
 * ten seconds and lighting the ground under it. A passing ship can hardly miss it. Whoever gets it
 * in the face catches fire.
 */
public class Flare extends Projectile implements ItemSupplier {
    private static final EntityDataAccessor<Boolean> HANGING = SynchedEntityData.defineId(Flare.class, EntityDataSerializers.BOOLEAN);
    public static final int BURN_TICKS = 220;
    private int life;
    private boolean signalled;
    private @Nullable BlockPos light;

    public Flare(EntityType<? extends Flare> type, Level level) {
        super(type, level);
    }

    public static Flare shoot(ServerLevel level, Player player) {
        Flare f = new Flare(ModEntities.FLARE, level);
        f.setOwner(player);
        Vec3 look = player.getLookAngle();
        // always mostly upwards, however the pistol is held
        Vec3 dir = new Vec3(look.x * 0.45, Math.max(look.y, 0.0) * 0.8 + 0.9, look.z * 0.45).normalize();
        // from the muzzle of the pistol held up at arm's length (see Poses.FLARE on the client)
        float yaw = player.yBodyRot * net.minecraft.util.Mth.DEG_TO_RAD;
        double side = player.getMainArm() == net.minecraft.world.entity.HumanoidArm.RIGHT ? 0.375 : -0.375;
        Vec3 from = player.position().add(-Math.cos(yaw) * side - Math.sin(yaw) * 0.12, 2.3 * player.getScale(), -Math.sin(yaw) * side + Math.cos(yaw) * 0.12);
        if (!level.getBlockState(net.minecraft.core.BlockPos.containing(from)).getCollisionShape(level, net.minecraft.core.BlockPos.containing(from)).isEmpty()) {
            // a low roof: from in front of the eyes
            from = player.getEyePosition().add(look.scale(0.6)).add(0, -0.15, 0);
        }
        f.setPos(from);
        f.setDeltaMovement(dir.scale(1.9));
        level.addFreshEntity(f);
        return f;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(HANGING, false);
    }

    public boolean hanging() {
        return this.entityData.get(HANGING);
    }

    @Override
    public ItemStack getItem() {
        return new ItemStack(ModItems.FLARE);
    }

    @Override
    public void tick() {
        super.tick();
        this.life++;
        Vec3 v = this.getDeltaMovement();
        if (!this.hanging()) {
            Vec3 from = this.position();
            Vec3 to = from.add(v);
            if (!this.level().isClientSide()) {
                BlockHitResult hit = this.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
                if (hit.getType() == HitResult.Type.BLOCK) {
                    this.setPos(hit.getLocation().add(hit.getDirection().getUnitVec3().scale(0.2)));
                    this.setDeltaMovement(Vec3.ZERO);
                    this.entityData.set(HANGING, true);
                    return;
                }
                Entity owner = this.getOwner();
                for (Entity e : this.level().getEntities(this, new AABB(from, to).inflate(0.35), x -> x instanceof LivingEntity && x.isPickable())) {
                    if (e == owner && this.life < 8) {
                        continue;
                    }
                    e.igniteForSeconds(5.0F);
                    e.hurtServer((ServerLevel) this.level(), this.damageSources().source(net.minecraft.world.damagesource.DamageTypes.FIREWORKS, this, owner), 4.0F);
                    this.setDeltaMovement(v.scale(0.2));
                    this.entityData.set(HANGING, true);
                    return;
                }
            }
            this.setPos(to);
            this.setDeltaMovement(v.x * 0.97, v.y * 0.97 - 0.05, v.z * 0.97);
            if (this.getDeltaMovement().y < 0.1 && this.life > 10 && !this.level().isClientSide()) {
                this.entityData.set(HANGING, true);
            }
        } else {
            // under its little parachute
            this.setDeltaMovement(v.x * 0.9, Math.max(v.y - 0.01, -0.05), v.z * 0.9);
            this.move(MoverType.SELF, this.getDeltaMovement());
        }
        if (this.level() instanceof ServerLevel level) {
            if (this.hanging() && !this.signalled) {
                this.signalled = true;
                Ships.flare(level);
            }
            if (this.life % 4 == 0) {
                this.moveLight(level, this.blockPosition());
            }
            if (this.life % 40 == 5) {
                level.playSound(null, this.getX(), this.getY(), this.getZ(), ModSounds.FLARE_BURN, SoundSource.NEUTRAL, 4.0F, 1.0F);
            }
            if (this.life > BURN_TICKS || this.isInWater()) {
                level.sendParticles(ParticleTypes.LARGE_SMOKE, this.getX(), this.getY(), this.getZ(), 8, 0.2, 0.2, 0.2, 0.01);
                this.discard();
            }
        } else {
            float burn = 1.0F - this.life / (float) BURN_TICKS * 0.5F;
            for (int i = 0; i < 3; i++) {
                this.level().addAlwaysVisibleParticle(new DustParticleOptions(0xFF3A22, 2.6F * burn), true, this.getX() + (this.random.nextDouble() - 0.5) * 0.4,
                        this.getY() + (this.random.nextDouble() - 0.5) * 0.4, this.getZ() + (this.random.nextDouble() - 0.5) * 0.4, 0.0, 0.0, 0.0);
            }
            this.level().addAlwaysVisibleParticle(ParticleTypes.FLAME, true, this.getX(), this.getY(), this.getZ(), (this.random.nextDouble() - 0.5) * 0.06,
                    -0.03, (this.random.nextDouble() - 0.5) * 0.06);
            if (this.life % 2 == 0) {
                this.level().addAlwaysVisibleParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE, true, this.getX(), this.getY() + 0.2, this.getZ(), 0.0, 0.03, 0.0);
            }
        }
    }

    private void moveLight(ServerLevel level, BlockPos to) {
        if (to.equals(this.light)) {
            return;
        }
        this.clearLight(level);
        if (level.getBlockState(to).isAir()) {
            level.setBlock(to, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, 15), 3);
            this.light = to.immutable();
        }
    }

    private void clearLight(ServerLevel level) {
        if (this.light != null) {
            if (level.getBlockState(this.light).is(Blocks.LIGHT)) {
                level.setBlock(this.light, Blocks.AIR.defaultBlockState(), 3);
            }
            this.light = null;
        }
    }

    @Override
    public void remove(Entity.RemovalReason reason) {
        if (this.level() instanceof ServerLevel level) {
            this.clearLight(level);
        }
        super.remove(reason);
    }

    @Override
    protected double getDefaultGravity() {
        return 0.0;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 256.0 * 256.0;
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        // a flare does not outlive a restart
        this.life = BURN_TICKS;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
    }
}
