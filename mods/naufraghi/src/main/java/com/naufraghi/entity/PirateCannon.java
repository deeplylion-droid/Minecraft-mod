package com.naufraghi.entity;

import com.naufraghi.ModSounds;
import com.naufraghi.escape.EscapeData;
import com.naufraghi.escape.Pirates;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * One of the brig's six guns, behind a gun port. While the ship lies at anchor it fires on whoever is in
 * range on its side (on the beach, swimming, on a raft): a long arc, the barrel kicks back, smoke from the
 * port. Five blows and it is spiked; they all fall silent with the captain.
 */
public class PirateCannon extends Entity {
    /** Range (blocks), the arc each side of the port, how often (ticks), the ball's speed. */
    public static final double MIN_RANGE = 8.0, MAX_RANGE = 70.0;
    public static final float ARC = 55.0F;
    public static final int RELOAD_MIN = 110, RELOAD_RANDOM = 90;
    public static final float SPEED = 2.1F;
    public static final int HITS = 5;
    public static final int RECOIL_TICKS = 14;

    private static final EntityDataAccessor<Float> PITCH = SynchedEntityData.defineId(PirateCannon.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Long> FIRED_AT = SynchedEntityData.defineId(PirateCannon.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Integer> DAMAGE = SynchedEntityData.defineId(PirateCannon.class, EntityDataSerializers.INT);

    private int reload = 60;

    public PirateCannon(EntityType<? extends PirateCannon> type, Level level) {
        super(type, level);
        this.reload = 60 + level.getRandom().nextInt(120);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(PITCH, 0.0F);
        builder.define(FIRED_AT, Long.MIN_VALUE);
        builder.define(DAMAGE, 0);
    }

    public float barrelPitch() {
        return this.entityData.get(PITCH);
    }

    /** Ticks since it fired (for the recoil), or a large number. */
    public float sinceFired(float partial) {
        long t = this.entityData.get(FIRED_AT);
        return t == Long.MIN_VALUE ? 1000.0F : this.level().getGameTime() - t + partial;
    }

    public int damage() {
        return this.entityData.get(DAMAGE);
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.isNoGravity()) {
            this.setDeltaMovement(this.getDeltaMovement().add(0, -0.04, 0));
            this.move(net.minecraft.world.entity.MoverType.SELF, this.getDeltaMovement());
            this.setDeltaMovement(this.getDeltaMovement().multiply(0.5, 0.98, 0.5));
        }
        if (this.level().isClientSide()) {
            float since = this.sinceFired(0.0F);
            if (since < 30 && this.tickCount % 3 == 0) {
                Vec3 m = this.muzzle();
                this.level().addParticle(ParticleTypes.SMOKE, m.x, m.y, m.z, 0.0, 0.03, 0.0);
            }
            return;
        }
        if (!(this.level() instanceof ServerLevel level)) {
            return;
        }
        EscapeData d = EscapeData.get(level.getServer());
        if (d.pirates != Pirates.ANCHORED || this.damage() >= HITS) {
            return;
        }
        if (--this.reload > 0) {
            return;
        }
        this.reload = 20;
        Player target = this.pick(level);
        if (target == null) {
            return;
        }
        this.fire(level, target);
        this.reload = RELOAD_MIN + this.random.nextInt(RELOAD_RANDOM);
    }

    /** The muzzle at rest (the model's barrel is about 1.3 blocks long, its mouth 0.6 above the deck). */
    public Vec3 muzzle() {
        Vec3 dir = Vec3.directionFromRotation(-this.barrelPitch(), this.getYRot());
        return this.position().add(0.0, 0.62, 0.0).add(dir.scale(1.05));
    }

    private @Nullable Player pick(ServerLevel level) {
        Player best = null;
        double bestD = Double.MAX_VALUE;
        // from just outside the gun port (the bulwark round it would block the view)
        Vec3 from = this.position().add(0, 0.62, 0).add(Vec3.directionFromRotation(0.0F, this.getYRot()).scale(2.0));
        for (Player p : level.players()) {
            if (!p.isAlive() || p.isSpectator() || p.isCreative()) {
                continue;
            }
            Vec3 to = p.position().add(0, 0.9, 0);
            double hd = Math.hypot(to.x - from.x, to.z - from.z);
            if (hd < MIN_RANGE || hd > MAX_RANGE) {
                continue;
            }
            // only what is in front of its port
            float yaw = (float) (Mth.atan2(-(to.x - from.x), to.z - from.z) * Mth.RAD_TO_DEG);
            if (Math.abs(Mth.wrapDegrees(yaw - this.getYRot())) > ARC) {
                continue;
            }
            // and that it can see
            HitResult hit = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
            if (hit.getType() != HitResult.Type.MISS) {
                continue;
            }
            if (hd < bestD) {
                bestD = hd;
                best = p;
            }
        }
        return best;
    }

    private void fire(ServerLevel level, Player target) {
        Vec3 from = this.position().add(0, 0.62, 0);
        // where it will be when the ball gets there, roughly
        double hd0 = Math.hypot(target.getX() - from.x, target.getZ() - from.z);
        double flight = hd0 / (SPEED * 0.9);
        Vec3 aim = target.position().add(target.getDeltaMovement().multiply(1, 0, 1).scale(flight * 0.6));
        // a ball bursts as soon as it touches the sea: for a swimmer the shot is aimed at the water above him
        // (aimed at the swimmer himself, it came down a long way short, where its path met the surface)
        double surface = level.getSeaLevel() - 0.5;
        if (target.isInWater() && aim.y < surface) {
            aim = new Vec3(aim.x, surface, aim.z);
        }
        double dx = aim.x - from.x;
        double dz = aim.z - from.z;
        double dy = aim.y + 0.5 - from.y;
        double hd = Math.sqrt(dx * dx + dz * dz) * 1.04;
        double v = SPEED;
        double g = Cannonball.GRAVITY;
        double disc = v * v * v * v - g * (g * hd * hd + 2.0 * dy * v * v);
        double pitch = disc < 0 ? Math.PI / 4.0 : Math.atan((v * v - Math.sqrt(disc)) / (g * hd));
        float yaw = (float) (Mth.atan2(-dx, dz) * Mth.RAD_TO_DEG);
        // the barrel turns only a little on the carriage
        yaw = this.getYRot() + Mth.clamp(Mth.wrapDegrees(yaw - this.getYRot()), -ARC, ARC);
        float pitchDeg = (float) Math.toDegrees(pitch);
        this.entityData.set(PITCH, Mth.clamp(pitchDeg, -8.0F, 40.0F));
        this.entityData.set(FIRED_AT, level.getGameTime());
        Vec3 dir = Vec3.directionFromRotation(-pitchDeg, yaw);
        // outside the port, or the ball would burst on the bulwark
        Vec3 mouth = from.add(dir.scale(2.0));
        Cannonball ball = new Cannonball(level, mouth.x, mouth.y, mouth.z);
        Entity owner = this.captain(level);
        if (owner != null) {
            ball.setOwner(owner);
        }
        float spread = switch (level.getDifficulty()) {
            case HARD -> 1.2F;
            case NORMAL -> 2.4F;
            default -> 3.6F;
        };
        ball.shoot(dir.x, dir.y, dir.z, (float) v, spread);
        level.addFreshEntity(ball);
        level.playSound(null, mouth.x, mouth.y, mouth.z, ModSounds.CANNON_FIRE, SoundSource.HOSTILE, 5.0F, 0.85F + this.random.nextFloat() * 0.15F);
        level.sendParticles(ParticleTypes.EXPLOSION, mouth.x, mouth.y, mouth.z, 1, 0, 0, 0, 0);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, mouth.x, mouth.y, mouth.z, 24, 0.3, 0.3, 0.3, 0.06);
        level.sendParticles(ParticleTypes.FLAME, mouth.x, mouth.y, mouth.z, 8, 0.15, 0.15, 0.15, 0.04);
        for (ServerPlayer p : level.players()) {
            double dd = p.distanceToSqr(this);
            if (dd < 20 * 20) {
                com.naufraghi.net.Net.shake(p, 6, (float) (0.6 * (1.0 - Math.sqrt(dd) / 20.0)));
            }
        }
    }

    private @Nullable Entity captain(ServerLevel level) {
        EscapeData d = EscapeData.get(level.getServer());
        return d.captain == null ? null : level.getEntity(d.captain);
    }

    // ------------------------------------------------------------------ spiking it

    @Override
    public boolean isPickable() {
        return !this.isRemoved();
    }

    @Override
    public boolean canBeCollidedWith(@Nullable Entity other) {
        return true;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (this.isInvulnerableToBase(source) || !(source.getEntity() instanceof Player)) {
            return false;
        }
        int hits = this.damage() + 1;
        this.entityData.set(DAMAGE, hits);
        level.playSound(null, this.getX(), this.getY() + 0.5, this.getZ(), SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 0.6F,
                1.2F + this.random.nextFloat() * 0.3F);
        level.sendParticles(ParticleTypes.CRIT, this.getX(), this.getY() + 0.6, this.getZ(), 8, 0.3, 0.2, 0.3, 0.2);
        if (hits >= HITS) {
            // spiked: it will not fire again (it stays on the deck, tipped off its carriage)
            level.playSound(null, this.getX(), this.getY() + 0.5, this.getZ(), SoundEvents.ANVIL_DESTROY, SoundSource.BLOCKS, 0.8F, 0.8F);
            level.sendParticles(ParticleTypes.LARGE_SMOKE, this.getX(), this.getY() + 0.6, this.getZ(), 10, 0.3, 0.2, 0.3, 0.02);
        }
        return true;
    }

    @Override
    public boolean shouldBeSaved() {
        return true;
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        this.entityData.set(DAMAGE, input.getIntOr("Hits", 0));
        this.entityData.set(PITCH, input.getFloatOr("Pitch", 0.0F));
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        output.putInt("Hits", this.damage());
        output.putFloat("Pitch", this.barrelPitch());
    }
}
