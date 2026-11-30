package com.naufraghi.entity;

import com.naufraghi.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The seagull: circles high over the beach and the raft crying, glides, now and then comes down to
 * stand on the sand or on the raft; takes off when someone comes close or hits it.
 */
public class Seagull extends PathfinderMob {
    private static final EntityDataAccessor<Boolean> FLYING = SynchedEntityData.defineId(Seagull.class, EntityDataSerializers.BOOLEAN);
    private Vec3 centre = Vec3.ZERO;
    private double angle;
    private int dir = 1;
    private int timer = 600;
    private @Nullable Vec3 landing;
    private double speed = 0.3;

    // client
    public float flap;
    public float flapO;
    public float glide;

    public Seagull(EntityType<? extends Seagull> type, Level level) {
        super(type, level);
        this.xpReward = 1;
        this.setNoGravity(true);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 6.0)
                .add(Attributes.MOVEMENT_SPEED, 0.2)
                .add(Attributes.FLYING_SPEED, 0.5);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(FLYING, true);
    }

    public boolean flying() {
        return this.entityData.get(FLYING);
    }

    private void setFlying(boolean f) {
        this.entityData.set(FLYING, f);
        this.setNoGravity(f);
    }

    @Override
    protected void registerGoals() {
    }

    private double ground(Level level, double x, double z) {
        int h = level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(x), Mth.floor(z));
        return Math.max(h, level.getSeaLevel());
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        this.timer--;
        Player near = level.getNearestPlayer(this, 40.0);
        if (this.flying()) {
            if (this.centre == Vec3.ZERO || this.tickCount % 200 == 0) {
                this.centre = near != null ? near.position() : this.position();
            }
            Vec3 goal;
            double wantY;
            if (this.landing != null) {
                goal = this.landing;
                wantY = this.landing.y;
                if (this.position().distanceTo(this.landing) < 0.6 || this.onGround()) {
                    this.landing = null;
                    this.setFlying(false);
                    this.timer = 200 + this.random.nextInt(400);
                    this.setDeltaMovement(Vec3.ZERO);
                    return;
                }
            } else {
                this.angle += this.dir * 0.012;
                double r = 14.0 + 6.0 * Math.sin(this.tickCount * 0.01 + this.getId());
                goal = new Vec3(this.centre.x + Math.cos(this.angle) * r, 0, this.centre.z + Math.sin(this.angle) * r);
                wantY = this.ground(level, goal.x, goal.z) + 11.0 + 4.0 * Math.sin(this.tickCount * 0.02 + this.getId());
                if (this.timer <= 0) {
                    this.landing = this.landingSpot(level);
                    this.timer = 400 + this.random.nextInt(800);
                    if (this.random.nextInt(3) == 0) {
                        this.dir = -this.dir;
                    }
                }
            }
            this.fly(goal, wantY);
        } else {
            // on the ground: a few steps now and then; off when someone comes close or time is up
            if (near != null && near.distanceTo(this) < 4.5 || this.timer <= 0 || this.isInWater() && !this.onGround()) {
                this.setFlying(true);
                this.setDeltaMovement(this.getDeltaMovement().add(0, 0.45, 0));
                this.playSound(ModSounds.SEAGULL_FLAP, 0.8F, 1.0F);
                this.timer = 600 + this.random.nextInt(900);
                return;
            }
            if (this.random.nextInt(80) == 0) {
                this.getNavigation().moveTo(this.getX() + this.random.nextGaussian() * 2, this.getY(), this.getZ() + this.random.nextGaussian() * 2, 0.6);
            }
        }
    }

    /** A sand block or a raft near the circle to stand on. */
    private @Nullable Vec3 landingSpot(ServerLevel level) {
        for (Raft r : com.naufraghi.raft.Rafts.near(level, this.getBoundingBox().inflate(32.0))) {
            if (this.random.nextBoolean()) {
                var keys = new java.util.ArrayList<>(r.tiles().keySet());
                int k = keys.get(this.random.nextInt(keys.size()));
                return new Vec3(r.getX() + Raft.kx(k), r.deckY() + 0.05, r.getZ() + Raft.kz(k));
            }
        }
        for (int i = 0; i < 12; i++) {
            double x = this.getX() + this.random.nextGaussian() * 16;
            double z = this.getZ() + this.random.nextGaussian() * 16;
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(x), Mth.floor(z));
            BlockPos below = BlockPos.containing(x, y - 1, z);
            if (level.getBlockState(below).is(BlockTags.SAND) && !level.getFluidState(below.above()).is(FluidTags.WATER)) {
                return new Vec3(Mth.floor(x) + 0.5, y, Mth.floor(z) + 0.5);
            }
        }
        return null;
    }

    private void fly(Vec3 goal, double wantY) {
        Vec3 to = new Vec3(goal.x - this.getX(), 0, goal.z - this.getZ());
        float yaw = this.getYRot();
        if (to.lengthSqr() > 0.01) {
            float want = (float) (Mth.atan2(to.z, to.x) * Mth.RAD_TO_DEG) - 90.0F;
            yaw = Mth.approachDegrees(yaw, want, this.landing != null ? 8.0F : 4.0F);
        }
        this.setYRot(yaw);
        this.yBodyRot = yaw;
        this.yHeadRot = yaw;
        double want = this.landing != null ? Math.min(0.3, 0.06 + to.length() * 0.05) : 0.3;
        this.speed += Mth.clamp(want - this.speed, -0.02, 0.02);
        double dy = Mth.clamp(wantY - this.getY(), -0.15, 0.12);
        Vec3 f = Vec3.directionFromRotation(0, yaw);
        this.setDeltaMovement(f.x * this.speed, dy, f.z * this.speed);
        this.setXRot((float) Mth.clamp(-dy * 120.0, -30, 30));
    }

    @Override
    public void travel(Vec3 input) {
        if (this.flying()) {
            this.move(MoverType.SELF, this.getDeltaMovement());
            if (this.horizontalCollision) {
                this.setDeltaMovement(this.getDeltaMovement().add(0, 0.2, 0));
            }
        } else {
            super.travel(input);
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide()) {
            this.flapO = this.flap;
            Vec3 v = new Vec3(this.getX() - this.xo, this.getY() - this.yo, this.getZ() - this.zo);
            // flap climbing and slowly; glide when fast and level or going down
            boolean gliding = v.y < 0.02 && v.horizontalDistance() > 0.18 && Math.sin(this.tickCount * 0.05 + this.getId()) > -0.3;
            this.glide += ((gliding ? 1.0F : 0.0F) - this.glide) * 0.1F;
            this.flap += this.flying() ? 0.6F * (1.0F - 0.85F * this.glide) : 0.0F;
        }
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        boolean hurt = super.hurtServer(level, source, amount);
        if (hurt && !this.flying()) {
            this.setFlying(true);
            this.setDeltaMovement(this.getDeltaMovement().add(0, 0.5, 0));
        }
        if (hurt) {
            this.landing = null;
            this.timer = 900;
        }
        return hurt;
    }

    @Override
    public boolean causeFallDamage(double fallDistance, float damageModifier, DamageSource damageSource) {
        return false;
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return ModSounds.SEAGULL_CRY;
    }

    @Override
    public int getAmbientSoundInterval() {
        return 220;
    }

    @Override
    protected @Nullable SoundEvent getHurtSound(DamageSource source) {
        return ModSounds.SEAGULL_HURT;
    }

    @Override
    protected @Nullable SoundEvent getDeathSound() {
        return ModSounds.SEAGULL_HURT;
    }

    @Override
    protected float getSoundVolume() {
        return 0.9F;
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return distance > 64.0 * 64.0;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 128.0 * 128.0;
    }
}
