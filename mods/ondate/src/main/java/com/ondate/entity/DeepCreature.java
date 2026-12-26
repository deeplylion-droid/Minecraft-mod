package com.ondate.entity;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * A creature of the abyss of this mod: what it does is written in its synched data (the action and the game time it began),
 * so every client plays the same animation from the same tick. In a game {@code SeaMonsters} swims for it; anywhere else
 * (/summon, the egg) it drifts about by itself.
 */
public abstract class DeepCreature extends Mob implements Enemy {
    public static final int NONE = 0;
    /** The anglerfish: rears back and snaps on the glass. */
    public static final int BITE = 1;
    /** The anglerfish: shakes its lure in front of somebody. */
    public static final int LURE = 2;
    /** The anglerfish: a head butt. */
    public static final int BUTT = 3;
    /** The squid: both tentacles slam. */
    public static final int SLAM = 4;
    /** The squid: its arms wrapped around the house. */
    public static final int HUG = 5;
    /** The squid: a cloud of ink, and away. */
    public static final int INK = 6;

    private static final EntityDataAccessor<Integer> ACTION = SynchedEntityData.defineId(DeepCreature.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> SINCE = SynchedEntityData.defineId(DeepCreature.class, EntityDataSerializers.INT);

    // ---- client: how it swims, for the drawing
    public float swim;
    public float swimO;
    public float going;
    public float goingO;
    public float bend;
    public float bendO;
    /** How much its arms are around the house, 0 to 1. */
    public float hug;
    public float hugO;
    private float lastYaw;
    /** A place to drift to, when nobody drives it. */
    private Vec3 drift = Vec3.ZERO;

    protected DeepCreature(EntityType<? extends DeepCreature> type, Level level) {
        super(type, level);
        this.xpReward = 10;
        this.setNoGravity(true);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(ACTION, NONE);
        builder.define(SINCE, 0);
    }

    /** Starts an action (server). */
    public void act(int action) {
        this.entityData.set(ACTION, action);
        this.entityData.set(SINCE, (int) this.level().getGameTime());
    }

    public int action() {
        return this.entityData.get(ACTION);
    }

    /** Ticks since the action began (partial for drawing). */
    public float actionAge(float partial) {
        return (int) this.level().getGameTime() - this.entityData.get(SINCE) + partial;
    }

    @Override
    protected void registerGoals() {
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        // by itself (not in a game): it drifts in the water, slowly
        if (!this.isInWater()) {
            this.setDeltaMovement(this.getDeltaMovement().add(0.0, -0.06, 0.0));
            return;
        }
        if (this.tickCount % 100 == 1 || this.drift.equals(Vec3.ZERO)) {
            this.drift = new Vec3(this.random.nextGaussian(), this.random.nextGaussian() * 0.25, this.random.nextGaussian()).normalize();
        }
        if (this.horizontalCollision) {
            this.drift = this.drift.scale(-1.0);
        }
        Vec3 v = this.getDeltaMovement().scale(0.94).add(this.drift.scale(0.004));
        this.setDeltaMovement(v);
        if (v.horizontalDistanceSqr() > 1.0E-5) {
            this.setYRot(net.minecraft.util.Mth.approachDegrees(this.getYRot(), (float) (net.minecraft.util.Mth.atan2(v.z, v.x) * 57.2957763671875) - 90.0F, 2.0F));
            this.yBodyRot = this.getYRot();
            this.yHeadRot = this.getYRot();
        }
    }

    @Override
    public void travel(Vec3 input) {
        this.move(MoverType.SELF, this.getDeltaMovement());
    }

    @Override
    public boolean canBreatheUnderwater() {
        return true;
    }

    @Override
    public boolean isPushedByFluid() {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void doPush(net.minecraft.world.entity.Entity entity) {
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (source.is(DamageTypes.IN_WALL) || source.is(DamageTypes.CRAMMING) || source.is(DamageTypes.FALL) || source.is(DamageTypes.DROWN)) {
            return false;
        }
        return super.hurtServer(level, source, amount);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide()) {
            this.swimO = this.swim;
            this.goingO = this.going;
            this.bendO = this.bend;
            this.hugO = this.hug;
            // (also while it dies: its arms open only as far as it has drifted off)
            this.hug += net.minecraft.util.Mth.clamp(this.openArms() - this.hug, -0.12F, 0.12F);
            double dx = this.getX() - this.xo;
            double dy = this.getY() - this.yo;
            double dz = this.getZ() - this.zo;
            float speed = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
            this.going += (net.minecraft.util.Mth.clamp(speed * 7.0F, 0.0F, 1.0F) - this.going) * 0.15F;
            this.swim += this.isDeadOrDying() ? 0.0F : this.strokes(speed);
            float turn = net.minecraft.util.Mth.wrapDegrees(this.getYRot() - this.lastYaw);
            this.lastYaw = this.getYRot();
            this.bend += (net.minecraft.util.Mth.clamp(turn * 3.0F, -35.0F, 35.0F) - this.bend) * 0.15F;
        }
    }

    /** Client: how much its pose must be that of the hug. */
    protected float openArms() {
        return 0.0F;
    }

    /** Strokes a tick at a speed (1 = the whole animation): the bigger the body, the slower it beats. */
    protected float strokes(float speed) {
        return 0.02F + speed * 0.08F;
    }

    /** From its middle to the pane of glass in front of it, where its blows land, at its scale. */
    public abstract double reach();

    /** The tick of the blow, in the animation of an action. */
    public static int blowTick(int action) {
        return switch (action) {
            case BITE -> 10;
            case BUTT -> 9;
            case SLAM -> 12;
            default -> 0;
        };
    }

    /** How long its death lasts (it rolls over, then it is gone). */
    protected abstract int deathTicks();

    /** How it moves while it dies (server), at a tick of its death: it goes down slowly. */
    protected Vec3 sinking(int tick) {
        return this.getDeltaMovement().scale(0.9).add(0.0, -0.004, 0.0);
    }

    @Override
    protected void tickDeath() {
        this.deathTime++;
        if (this.level().isClientSide()) {
            return; // (the server moves it)
        }
        this.setDeltaMovement(this.sinking(this.deathTime));
        if (this.isNoAi()) {
            this.move(MoverType.SELF, this.getDeltaMovement()); // (nobody else does: see aiStep)
        }
        if (this.deathTime >= this.deathTicks() && !this.isRemoved()) {
            this.level().broadcastEntityEvent(this, (byte) 60);
            this.remove(net.minecraft.world.entity.Entity.RemovalReason.KILLED);
        }
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    public void knockback(double power, double x, double z, DamageSource source, float damage, boolean comesFromEffect) {
        super.knockback(power * 0.4, x, z, source, damage, comesFromEffect);
    }

    @Override
    protected float getSoundVolume() {
        return 1.6F;
    }
}
