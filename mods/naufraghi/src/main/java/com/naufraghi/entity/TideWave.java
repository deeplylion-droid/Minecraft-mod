package com.naufraghi.entity;

import com.naufraghi.ModDamage;
import com.naufraghi.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * The wave thrown by the tide blade: a wall of water as wide as three people that runs ahead along the
 * ground or the sea, knocks down and sweeps away whoever it meets (once each), puts out fires and breaks
 * against a wall. Server and clients move it the same way (forward at {@link #SPEED}, following the ground).
 */
public class TideWave extends Entity {
    /** Blocks per tick. */
    public static final double SPEED = 0.85;
    /** Ticks it runs (about fifteen blocks). */
    public static final int LIFE = 18;
    /** Half its width and its height, in blocks. */
    public static final double HALF_WIDTH = 1.7;
    public static final double HEIGHT = 2.2;
    public static final float DAMAGE = 8.0F;
    /** How hard it throws who it hits (horizontal, vertical). */
    public static final double PUSH = 1.45;
    public static final double LIFT = 0.55;

    private @Nullable UUID owner;
    private final Set<Integer> hit = new HashSet<>();

    public TideWave(EntityType<? extends TideWave> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.blocksBuilding = false;
    }

    /** Throws a wave from where the player stands, the way they look (on the level). */
    public static void cast(ServerLevel level, Player player) {
        TideWave wave = new TideWave(ModEntities.TIDE_WAVE, level);
        float yaw = player.getYRot();
        Vec3 dir = Vec3.directionFromRotation(0.0F, yaw);
        Vec3 at = player.position().add(dir.scale(1.2));
        wave.owner = player.getUUID();
        wave.snapTo(at.x, ground(level, at.x, at.z, player.getY()), at.z, yaw, 0.0F);
        level.addFreshEntity(wave);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.TIDE_WAVE, SoundSource.PLAYERS, 2.0F, 0.9F);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
    }

    /** Ticks since it was thrown, with the partial tick. */
    public float age(float partial) {
        return this.tickCount + partial;
    }

    @Override
    public void tick() {
        super.tick();
        Level level = this.level();
        if (this.tickCount > LIFE) {
            if (!level.isClientSide()) {
                this.discard();
            }
            return;
        }
        Vec3 dir = Vec3.directionFromRotation(0.0F, this.getYRot());
        double nx = this.getX() + dir.x * SPEED;
        double nz = this.getZ() + dir.z * SPEED;
        double want = ground(level, nx, nz, this.getY());
        if (want - this.getY() > 1.3) {
            // a wall: the wave breaks on it
            this.breakUp();
            return;
        }
        double ny = Mth.lerp(0.6, this.getY(), want);
        this.setPos(nx, ny, nz);
        this.setDeltaMovement(dir.scale(SPEED));
        if (level.isClientSide()) {
            this.clientFx(dir);
            return;
        }
        ServerLevel sl = (ServerLevel) level;
        this.sweep(sl, dir);
        // put out the fires it runs through
        BlockPos.betweenClosedStream(this.box().inflate(0.2)).forEach(p -> {
            BlockState s = sl.getBlockState(p);
            if (s.is(Blocks.FIRE)) {
                sl.removeBlock(p, false);
            }
        });
    }

    private AABB box() {
        Vec3 dir = Vec3.directionFromRotation(0.0F, this.getYRot());
        double hx = Math.abs(dir.z) * HALF_WIDTH + Math.abs(dir.x) * 0.9;
        double hz = Math.abs(dir.x) * HALF_WIDTH + Math.abs(dir.z) * 0.9;
        return new AABB(this.getX() - hx, this.getY() - 0.3, this.getZ() - hz, this.getX() + hx, this.getY() + HEIGHT, this.getZ() + hz);
    }

    private void sweep(ServerLevel level, Vec3 dir) {
        Entity owner = this.owner == null ? null : level.getEntity(this.owner);
        for (Entity e : level.getEntities(this, this.box(), e -> e != owner && !(e instanceof TideWave) && !this.hit.contains(e.getId()))) {
            if (e instanceof LivingEntity living && !living.isSpectator()) {
                this.hit.add(e.getId());
                DamageSource src = this.damageSources().source(ModDamage.TIDE, this, owner);
                living.hurtServer(level, src, DAMAGE);
                living.clearFire();
                double resist = 1.0 - Math.min(0.8, living.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE));
                living.setDeltaMovement(dir.x * PUSH * resist, LIFT * resist, dir.z * PUSH * resist);
                living.needsSync = true;
                level.sendParticles(ParticleTypes.SPLASH, e.getX(), e.getY() + e.getBbHeight() * 0.6, e.getZ(), 30, 0.4, 0.4, 0.4, 0.3);
                level.playSound(null, e.getX(), e.getY(), e.getZ(), ModSounds.TIDE_HIT, SoundSource.PLAYERS, 1.2F, 0.9F + this.random.nextFloat() * 0.2F);
            } else if (e instanceof ItemEntity item) {
                this.hit.add(e.getId());
                item.setDeltaMovement(dir.x * 0.7, 0.35, dir.z * 0.7);
            } else if (e instanceof Shark || e instanceof Anaconda) {
                this.hit.add(e.getId());
            }
        }
    }

    private void breakUp() {
        Level level = this.level();
        if (level instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.SPLASH, this.getX(), this.getY() + 1.2, this.getZ(), 80, 1.2, 0.8, 1.2, 0.4);
            sl.sendParticles(ParticleTypes.CLOUD, this.getX(), this.getY() + 1.0, this.getZ(), 12, 1.0, 0.5, 1.0, 0.05);
            sl.playSound(null, this.getX(), this.getY(), this.getZ(), ModSounds.TIDE_HIT, SoundSource.PLAYERS, 1.6F, 0.7F);
            this.discard();
        }
    }

    private void clientFx(Vec3 dir) {
        Level level = this.level();
        Vec3 side = new Vec3(-dir.z, 0, dir.x);
        for (int i = 0; i < 5; i++) {
            double t = (this.random.nextDouble() * 2.0 - 1.0) * HALF_WIDTH;
            double crest = HEIGHT * (1.0 - Math.pow(Math.abs(t) / HALF_WIDTH, 4.0)) * this.grow(0.0F);
            level.addParticle(this.random.nextInt(3) == 0 ? ParticleTypes.CLOUD : ParticleTypes.SPLASH,
                    this.getX() + side.x * t + dir.x * 0.4, this.getY() + crest * (0.7 + this.random.nextDouble() * 0.35),
                    this.getZ() + side.z * t + dir.z * 0.4, dir.x * 0.2, 0.05, dir.z * 0.2);
        }
        if (this.tickCount % 2 == 0) {
            double t = (this.random.nextDouble() * 2.0 - 1.0) * HALF_WIDTH;
            level.addParticle(ParticleTypes.FALLING_WATER, this.getX() + side.x * t, this.getY() + 1.5, this.getZ() + side.z * t, 0, 0, 0);
        }
    }

    /** 0..1: how big the wave is (it rises in the first ticks and falls in the last ones). */
    public float grow(float partial) {
        float a = this.age(partial);
        return Mth.clamp(Math.min(a / 4.0F, (LIFE + 1 - a) / 5.0F), 0.0F, 1.0F);
    }

    /** The level the wave runs on near {@code y}: the top of the ground, or the sea a little under its surface. */
    public static double ground(Level level, double x, double z, double y) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        int top = Mth.floor(y + 1.5);
        for (int yy = top; yy > top - 6; yy--) {
            p.set(Mth.floor(x), yy, Mth.floor(z));
            BlockState s = level.getBlockState(p);
            if (s.getFluidState().is(FluidTags.WATER)) {
                return yy + 0.9 - 0.45;
            }
            VoxelShape shape = s.getCollisionShape(level, p);
            if (!shape.isEmpty()) {
                return yy + shape.max(net.minecraft.core.Direction.Axis.Y);
            }
        }
        return y - 0.5;
    }

    @Override
    public boolean isPickable() {
        return false;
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
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        return false;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 128 * 128;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }
}
