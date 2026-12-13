package com.poliziotti.entity;

import com.poliziotti.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * A graffiti on a wall, 2 x 2 blocks: sprayed little by little, washed off by the water pistol or scrubbed
 * off with four punches. Its position is the middle of the picture, just off the wall.
 */
public class Graffiti extends Entity {
    public static final int DESIGNS = 8;
    public static final float SIZE = 2.0F;
    /** How far off the wall it is drawn. */
    public static final double OFF_WALL = 0.03;

    private static final EntityDataAccessor<Integer> DATA_DESIGN = SynchedEntityData.defineId(Graffiti.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_FACE = SynchedEntityData.defineId(Graffiti.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_START = SynchedEntityData.defineId(Graffiti.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_TICKS = SynchedEntityData.defineId(Graffiti.class, EntityDataSerializers.INT);
    /** 1 = fresh paint, 0 = gone. */
    private static final EntityDataAccessor<Float> DATA_PAINT = SynchedEntityData.defineId(Graffiti.class, EntityDataSerializers.FLOAT);
    /** How much of it got sprayed when the spraying stopped (-1: it went all the way). */
    private static final EntityDataAccessor<Float> DATA_DONE = SynchedEntityData.defineId(Graffiti.class, EntityDataSerializers.FLOAT);

    public Graffiti(EntityType<? extends Graffiti> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    /** Starts a graffiti on the face {@code face} of the wall block {@code wall}, sprayed in {@code ticks}. */
    public static @Nullable Graffiti spray(ServerLevel level, BlockPos wall, Direction face, @Nullable Entity by, int ticks) {
        Graffiti g = ModEntities.GRAFFITI.create(level, EntitySpawnReason.TRIGGERED);
        if (g == null) {
            return null;
        }
        Vec3 c = Vec3.atCenterOf(wall).add(face.getStepX() * (0.5 + OFF_WALL), 0.5, face.getStepZ() * (0.5 + OFF_WALL));
        g.setFace(face);
        g.setPos(c);
        g.entityData.set(DATA_DESIGN, level.getRandom().nextInt(DESIGNS));
        g.entityData.set(DATA_START, (int) level.getGameTime());
        g.entityData.set(DATA_TICKS, Math.max(1, ticks));
        level.addFreshEntity(g);
        return g;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_DESIGN, 0);
        builder.define(DATA_FACE, Direction.NORTH.get3DDataValue());
        builder.define(DATA_START, 0);
        builder.define(DATA_TICKS, 1);
        builder.define(DATA_PAINT, 1.0F);
        builder.define(DATA_DONE, -1.0F);
    }

    public int design() {
        return this.entityData.get(DATA_DESIGN);
    }

    public Direction face() {
        Direction d = Direction.from3DDataValue(this.entityData.get(DATA_FACE));
        return d.getAxis().isHorizontal() ? d : Direction.NORTH;
    }

    private void setFace(Direction face) {
        this.entityData.set(DATA_FACE, face.get3DDataValue());
        this.setYRot(face.toYRot());
        this.setBoundingBox(this.makeBoundingBox(this.position()));
    }

    /** How much of it is painted, 0..1. */
    public float progress(float partial) {
        float done = this.entityData.get(DATA_DONE);
        if (done >= 0.0F) {
            return done;
        }
        float t = (float) (this.level().getGameTime() - this.entityData.get(DATA_START)) + partial;
        return Math.max(0.0F, Math.min(1.0F, t / this.entityData.get(DATA_TICKS)));
    }

    public float paint() {
        return this.entityData.get(DATA_PAINT);
    }

    /** The crook was interrupted: what is there stays. */
    public void stopSpraying() {
        if (this.entityData.get(DATA_DONE) < 0.0F) {
            this.entityData.set(DATA_DONE, Math.max(0.15F, this.progress(0.0F)));
        }
    }

    /** Water or punches take some paint off. */
    public void scrub(ServerLevel level, float amount) {
        float p = this.paint() - amount;
        Vec3 c = this.position();
        level.sendParticles(new DustParticleOptions(0xE040A0, 1.0F), c.x, c.y, c.z, 6, 0.6, 0.6, 0.6, 0.0);
        if (p <= 0.0F) {
            level.playSound(null, c.x, c.y, c.z, ModSounds.WATER_SQUIRT, SoundSource.BLOCKS, 0.8F, 1.5F);
            this.discard();
        } else {
            this.entityData.set(DATA_PAINT, p);
        }
    }

    @Override
    protected AABB makeBoundingBox(Vec3 pos) {
        if (this.entityData == null) {
            return super.makeBoundingBox(pos);
        }
        Direction face = this.face();
        double half = SIZE / 2.0;
        double thin = 0.06;
        double hx = face.getAxis() == Direction.Axis.X ? thin : half;
        double hz = face.getAxis() == Direction.Axis.Z ? thin : half;
        return new AABB(pos.x - hx, pos.y - half, pos.z - hz, pos.x + hx, pos.y + half, pos.z + hz);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (DATA_FACE.equals(key)) {
            this.setYRot(this.face().toYRot());
            this.setBoundingBox(this.makeBoundingBox(this.position()));
        }
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (source.getEntity() instanceof Player) {
            this.scrub(level, 0.26F);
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
    public boolean canBeCollidedWith(@Nullable Entity other) {
        return false;
    }

    @Override
    public void tick() {
        super.tick();
        // gone if the wall goes
        if (this.level() instanceof ServerLevel level && this.tickCount % 40 == 0) {
            BlockPos wall = BlockPos.containing(this.position().subtract(this.face().getStepX() * 0.5, 0.5, this.face().getStepZ() * 0.5));
            if (level.getBlockState(wall).isAir()) {
                this.discard();
            }
        }
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 128.0 * 128.0;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput out) {
        out.putInt("Design", this.design());
        out.putInt("Face", this.face().get3DDataValue());
        out.putFloat("Paint", this.paint());
        out.putFloat("Done", Math.max(0.0F, this.progress(0.0F)));
    }

    @Override
    protected void readAdditionalSaveData(ValueInput in) {
        this.entityData.set(DATA_DESIGN, in.getIntOr("Design", 0));
        this.setFace(Direction.from3DDataValue(in.getIntOr("Face", 2)));
        this.entityData.set(DATA_PAINT, in.getFloatOr("Paint", 1.0F));
        this.entityData.set(DATA_DONE, in.getFloatOr("Done", 1.0F));
    }
}
