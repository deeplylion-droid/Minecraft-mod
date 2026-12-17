package com.prigioni.defense;

import com.prigioni.ModSounds;
import com.prigioni.data.ModData;
import com.prigioni.data.Side;
import com.prigioni.item.ModItems;
import com.prigioni.util.Fx;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * A sentry turret of a prison: it turns its head to the nearest target of its prison (bandits, escaping
 * prisoners, the rival director inside the walls) and shoots bursts at it. Escapees go down, bandits and
 * intruders are hurt. Its director takes it back by hitting it while sneaking; explosions can wreck it.
 */
public class Turret extends Entity {
    public static final double RANGE = 30.0;
    public static final int RELOAD = 18;
    public static final float DAMAGE = 5.0F;
    public static final double MUZZLE_Y = 13.0 / 16.0;
    public static final double MUZZLE_FORWARD = 0.75;
    public static final float MAX_HEALTH = 40.0F;

    private static final EntityDataAccessor<Float> DATA_YAW = SynchedEntityData.defineId(Turret.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_PITCH = SynchedEntityData.defineId(Turret.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> DATA_SHOT = SynchedEntityData.defineId(Turret.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_SIDE = SynchedEntityData.defineId(Turret.class, EntityDataSerializers.INT);

    private LivingEntity target;
    private int reload;
    private int localShot = -100;
    private boolean aimed;
    private float health = MAX_HEALTH;
    private int lastHit = -100;
    public float headYaw;
    public float headYawO;
    public float headPitch;
    public float headPitchO;

    public Turret(EntityType<? extends Turret> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_YAW, 0.0F);
        builder.define(DATA_PITCH, 0.0F);
        builder.define(DATA_SHOT, 0);
        builder.define(DATA_SIDE, 0);
    }

    public Side side() {
        Side s = Side.byOrdinal(this.entityData.get(DATA_SIDE));
        return s == null ? Side.POOR : s;
    }

    public void setSide(Side side) {
        this.entityData.set(DATA_SIDE, side.ordinal());
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (DATA_SHOT.equals(key)) {
            this.localShot = this.tickCount;
        }
    }

    public float sinceShot(float partial) {
        return this.tickCount - this.localShot + partial;
    }

    public float aimYaw() {
        return this.entityData.get(DATA_YAW);
    }

    public float aimPitch() {
        return this.entityData.get(DATA_PITCH);
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.aimed) {
            this.aimed = true;
            this.headYaw = this.headYawO = this.getYRot();
            if (!this.level().isClientSide()) {
                this.entityData.set(DATA_YAW, this.getYRot());
            }
        }
        this.headYawO = this.headYaw;
        this.headPitchO = this.headPitch;
        this.headYaw = Mth.approachDegrees(this.headYaw, this.aimYaw(), 14.0F);
        this.headPitch = Mth.approach(this.headPitch, this.aimPitch(), 8.0F);
        if (!(this.level() instanceof ServerLevel level)) {
            return;
        }
        if (!this.onGround() && !level.noCollision(this, this.getBoundingBox().move(0.0, -0.05, 0.0))) {
            this.setOnGround(true);
        }
        if (this.tickCount % 5 == 0 && (this.target == null || !Guns.hostile(level.getServer(), this.side(), this.target, true)
                || this.target.distanceToSqr(this) > RANGE * RANGE)) {
            this.target = Guns.findTarget(level, this, this.side(), RANGE, true);
        }
        if (this.target == null) {
            this.entityData.set(DATA_YAW, this.getYRot() + 50.0F * Mth.sin(this.tickCount * 0.03F));
            this.entityData.set(DATA_PITCH, 4.0F);
            return;
        }
        Vec3 muzzle = this.muzzle();
        Vec3 aim = this.target.position().add(0.0, this.target.getBbHeight() * 0.55, 0.0);
        Vec3 d = aim.subtract(muzzle);
        float yaw = (float) (Mth.atan2(d.z, d.x) * Mth.RAD_TO_DEG) - 90.0F;
        float pitch = (float) -(Mth.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)) * Mth.RAD_TO_DEG);
        this.entityData.set(DATA_YAW, yaw);
        this.entityData.set(DATA_PITCH, Mth.clamp(pitch, -50.0F, 35.0F));
        if (this.tickCount % 30 == 0) {
            level.playSound(null, this.getX(), this.getY(), this.getZ(), ModSounds.TURRET_TURN, SoundSource.BLOCKS, 0.5F, 1.0F);
        }
        if (--this.reload <= 0 && Math.abs(Mth.wrapDegrees(this.headYaw - yaw)) < 8.0F && Guns.clear(level, this, muzzle, aim)) {
            this.reload = RELOAD;
            this.entityData.set(DATA_SHOT, this.tickCount);
            level.playSound(null, muzzle.x, muzzle.y, muzzle.z, ModSounds.TURRET_SHOT, SoundSource.BLOCKS, 1.3F, 0.9F + this.random.nextFloat() * 0.2F);
            Fx.send(level, Fx.TRACER, this, this.target, aim, 1.0F, 96.0);
            Guns.hit(level, this, this.target, DAMAGE);
        }
    }

    public Vec3 muzzle() {
        Vec3 f = Vec3.directionFromRotation(this.headPitch, this.headYaw);
        return this.position().add(0.0, MUZZLE_Y, 0.0).add(f.scale(MUZZLE_FORWARD));
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        Entity by = source.getEntity();
        if (by instanceof Player p && p.isShiftKeyDown() && (ModData.directorSide(p) == this.side() || p.isCreative())) {
            // the director packs it up
            this.spawnAtLocation(level, new ItemStack(ModItems.TURRET));
            level.sendParticles(ParticleTypes.POOF, this.getX(), this.getY() + 0.6, this.getZ(), 10, 0.3, 0.3, 0.3, 0.02);
            this.discard();
            return true;
        }
        if (!source.is(net.minecraft.tags.DamageTypeTags.IS_EXPLOSION) || this.tickCount - this.lastHit < 10) {
            return false;
        }
        this.lastHit = this.tickCount;
        this.health -= amount;
        if (this.health <= 0.0F) {
            level.sendParticles(ParticleTypes.LARGE_SMOKE, this.getX(), this.getY() + 0.6, this.getZ(), 20, 0.3, 0.4, 0.3, 0.05);
            Fx.sparks(level, this.position().add(0.0, 0.7, 0.0), 12);
            ItemEntity scrap = new ItemEntity(level, this.getX(), this.getY() + 0.5, this.getZ(), new ItemStack(net.minecraft.world.item.Items.IRON_NUGGET, 6));
            level.addFreshEntity(scrap);
            this.discard();
        }
        return true;
    }

    @Override
    public boolean isPickable() {
        return true;
    }

    @Override
    public boolean canBeCollidedWith(Entity other) {
        return true;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        this.headYaw = input.getFloatOr("yaw", 0.0F);
        this.entityData.set(DATA_YAW, this.headYaw);
        this.health = input.getFloatOr("health", MAX_HEALTH);
        Side s = Side.byOrdinal(input.getIntOr("side", 0));
        this.setSide(s == null ? Side.POOR : s);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        output.putFloat("yaw", this.headYaw);
        output.putFloat("health", this.health);
        output.putInt("side", this.side().ordinal());
    }
}
