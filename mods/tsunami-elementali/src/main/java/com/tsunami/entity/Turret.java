package com.tsunami.entity;

import com.tsunami.ModSounds;
import com.tsunami.element.Element;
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
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * A defence turret on the bunker's platform: it turns its head to the nearest creature of the tsunamis
 * within {@link #RANGE} blocks that it can see and shoots bolts of energy at it. It cannot be hurt.
 */
public class Turret extends Entity {
    public static final double RANGE = 28.0;
    /** Ticks between two shots. */
    public static final int RELOAD = 16;
    public static final float DAMAGE = 5.0F;
    /** Bosses take this much of a turret's damage: the turrets help, the players must fight. */
    public static final float BOSS_SHARE = 0.1F;
    /** Where the muzzle is above the turret's feet (blocks), at rest. */
    /** The barrels' trunnion (13 px up in the model), where the shots start. */
    public static final double MUZZLE_Y = 13.0 / 16.0;
    /** From the trunnion to the mouths of the two barrels (11 px, plus the 1 px the trunnion sits forward). */
    public static final double MUZZLE_FORWARD = 0.75;
    /** The two barrels are this far to the left and right of the middle (2.6 px). */
    public static final double MUZZLE_SIDE = 2.6 / 16.0;

    private static final EntityDataAccessor<Float> DATA_YAW = SynchedEntityData.defineId(Turret.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_PITCH = SynchedEntityData.defineId(Turret.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> DATA_SHOT = SynchedEntityData.defineId(Turret.class, EntityDataSerializers.INT);

    private LivingEntity target;
    private int reload;
    private int localShot = -100;
    private boolean aimed;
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
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (DATA_SHOT.equals(key)) {
            this.localShot = this.tickCount;
        }
    }

    /** Ticks since the last shot (the barrel kicks back, the muzzle flashes). */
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
            // it starts looking where it was placed facing
            this.aimed = true;
            this.headYaw = this.headYawO = this.getYRot();
            if (!this.level().isClientSide()) {
                this.entityData.set(DATA_YAW, this.getYRot());
            }
        }
        // the head turns smoothly to the synced aim on both sides
        this.headYawO = this.headYaw;
        this.headPitchO = this.headPitch;
        this.headYaw = Mth.approachDegrees(this.headYaw, this.aimYaw(), 14.0F);
        this.headPitch = Mth.approach(this.headPitch, this.aimPitch(), 8.0F);
        if (!(this.level() instanceof ServerLevel level)) {
            return;
        }
        if (this.tickCount % 5 == 0 && (this.target == null || !this.valid(level, this.target))) {
            this.target = this.find(level);
        }
        if (this.target == null) {
            // nobody to shoot: it scans left and right
            this.entityData.set(DATA_YAW, this.getYRot() + 40.0F * Mth.sin(this.tickCount * 0.035F));
            this.entityData.set(DATA_PITCH, 4.0F);
            return;
        }
        Vec3 muzzle = this.muzzle();
        Vec3 aim = this.target.position().add(0.0, this.target.getBbHeight() * 0.5, 0.0);
        Vec3 d = aim.subtract(muzzle);
        float yaw = (float) (Mth.atan2(d.z, d.x) * Mth.RAD_TO_DEG) - 90.0F;
        float pitch = (float) -(Mth.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)) * Mth.RAD_TO_DEG);
        this.entityData.set(DATA_YAW, yaw);
        this.entityData.set(DATA_PITCH, Mth.clamp(pitch, -45.0F, 30.0F));
        // only when the shot really gets there from the barrel (the target can step behind the dome between two checks)
        if (--this.reload <= 0 && Math.abs(Mth.wrapDegrees(this.headYaw - yaw)) < 8.0F && this.clear(level, muzzle, aim)) {
            // the laser battery of floor 5 halves the reload
            this.reload = com.tsunami.bunker.Boosts.battery(level.getServer()) ? RELOAD / 2 : RELOAD;
            ElementBolt.shoot(level, this, null, ElementBolt.ENERGY, muzzle, aim, 1.6F, DAMAGE, 0.3F);
            this.entityData.set(DATA_SHOT, this.tickCount);
            level.playSound(null, muzzle.x, muzzle.y, muzzle.z, ModSounds.TURRET_SHOT, SoundSource.BLOCKS, 1.0F, 0.9F + this.random.nextFloat() * 0.2F);
        }
    }

    /** How far it shoots: {@link #RANGE}, more with the laser battery of floor 5. */
    public static double range(ServerLevel level) {
        return RANGE + (com.tsunami.bunker.Boosts.battery(level.getServer()) ? com.tsunami.bunker.Boosts.TURRET_RANGE : 0.0);
    }

    public Vec3 muzzle() {
        Vec3 f = Vec3.directionFromRotation(this.headPitch, this.headYaw);
        return this.position().add(0.0, MUZZLE_Y, 0.0).add(f.scale(MUZZLE_FORWARD));
    }

    private boolean valid(ServerLevel level, LivingEntity e) {
        double range = range(level);
        return e.isAlive() && e.distanceToSqr(this) < range * range && (e instanceof ElementalMob || e instanceof AcidSlime || e instanceof ElementalBoss)
                && this.sees(level, e);
    }

    private boolean sees(ServerLevel level, LivingEntity e) {
        Vec3 from = this.position().add(0.0, MUZZLE_Y, 0.0);
        Vec3 to = e.position().add(0.0, e.getBbHeight() * 0.5, 0.0);
        // also from where the bolt leaves the barrel once the head points at it: grazing the dome, the line from the
        // middle was clear while the shot hit the glass
        Vec3 out = from.add(to.subtract(from).normalize().scale(MUZZLE_FORWARD));
        return this.clear(level, from, to) && this.clear(level, out, to);
    }

    private boolean clear(ServerLevel level, Vec3 from, Vec3 to) {
        return level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.MISS;
    }

    /** The nearest monster it can see; a boss only when no smaller monster is in range. */
    private LivingEntity find(ServerLevel level) {
        LivingEntity best = null;
        LivingEntity boss = null;
        double range = range(level);
        double bestD = range * range;
        double bossD = range * range;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(this.blockPosition()).inflate(range))) {
            if (!(e instanceof Elemental) || !e.isAlive()) {
                continue;
            }
            double d = e.distanceToSqr(this);
            if (e instanceof ElementalBoss) {
                if (d < bossD && this.sees(level, e)) {
                    bossD = d;
                    boss = e;
                }
            } else if (d < bestD && this.sees(level, e)) {
                bestD = d;
                best = e;
            }
        }
        return best != null ? best : boss;
    }

    /** Which element its bolts are not: none (energy). */
    public Element element() {
        return null;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        return false;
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
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        output.putFloat("yaw", this.headYaw);
    }
}
