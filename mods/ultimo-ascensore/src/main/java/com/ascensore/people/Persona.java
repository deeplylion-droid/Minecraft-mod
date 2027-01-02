package com.ascensore.people;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.InterpolationHandler;
import net.minecraft.world.entity.LinearInterpolationHandler;
import net.minecraft.world.entity.WalkAnimationState;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Somebody who comes towards the lift: a person, or something that looks like one until it turns. It has no will of its own: the server moves it (see
 * {@link com.ascensore.game.Actor}) and says what it is doing; the clients draw it, each action starting from the same tick for everybody.
 */
public class Persona extends Entity {
    /** What it is doing. */
    public static final int STAND = 0;
    public static final int WALK = 1;
    public static final int RUN = 2;
    public static final int LIMP = 3;
    /** Leaning out of a side door. */
    public static final int PEEK = 4;
    /** Standing and looking back, afraid. */
    public static final int LOOK_BACK = 5;
    /** In the lift, at its place. */
    public static final int ABOARD = 6;
    /** In the lift, something is coming. */
    public static final int AFRAID = 7;
    /** Outside the closed doors, banging on them. */
    public static final int BANG = 8;
    /** Out at last. */
    public static final int CHEER = 9;
    /** Something has got him by the head. */
    public static final int HELD = 10;
    /** From here on it is a monster, seen as such. */
    public static final int STARE = 20;
    public static final int TURN = 21;
    public static final int RUSH = 22;
    public static final int AT_DOOR = 23;
    public static final int STRIKE = 24;
    /** Coming slowly. */
    public static final int CREEP = 25;

    /** The arm of the hatch: how much bigger than its model (so that its fingers reach the floor of the cabin), and the ticks it spends looking for somebody. */
    public static final float ARM = 4.0F / 3.0F;
    public static final int SEEK = 76;

    private static final EntityDataAccessor<String> KIND = SynchedEntityData.defineId(Persona.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> SKIN = SynchedEntityData.defineId(Persona.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Integer> ACT = SynchedEntityData.defineId(Persona.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Long> ACT_AT = SynchedEntityData.defineId(Persona.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Integer> TELLS = SynchedEntityData.defineId(Persona.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> LOOK_YAW = SynchedEntityData.defineId(Persona.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> LOOK_PITCH = SynchedEntityData.defineId(Persona.class, EntityDataSerializers.FLOAT);

    /** Client: how the legs go, how far it has walked (blocks), where the head is now. */
    public final WalkAnimationState walk = new WalkAnimationState();
    public float stride;
    public float strideOld;
    public float headYaw;
    public float headYawOld;
    public float headPitch;
    public float headPitchOld;

    public Persona(EntityType<? extends Persona> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(KIND, "");
        builder.define(SKIN, "");
        builder.define(ACT, STAND);
        builder.define(ACT_AT, 0L);
        builder.define(TELLS, 0);
        builder.define(LOOK_YAW, 0.0F);
        builder.define(LOOK_PITCH, 0.0F);
    }

    @Override
    protected InterpolationHandler createInterpolationHandler() {
        return LinearInterpolationHandler.create(this, 2);
    }

    // ------------------------------------------------------------------ who

    /** The monster it is ("" = a person). */
    public String kind() {
        return this.entityData.get(KIND);
    }

    /** Which skin: one of the jar ("a12"), a file of the server ("file:nome"), a player ("player:uuid"). */
    public String skin() {
        return this.entityData.get(SKIN);
    }

    public int tells() {
        return this.entityData.get(TELLS);
    }

    public void who(String kind, String skin, int tells) {
        this.entityData.set(KIND, kind);
        this.entityData.set(SKIN, skin);
        this.entityData.set(TELLS, tells);
    }

    public void tells(int tells) {
        this.entityData.set(TELLS, tells);
    }

    // ------------------------------------------------------------------ what

    public int act() {
        return this.entityData.get(ACT);
    }

    /** Ticks since it began doing it. */
    public float actAge(float partial) {
        return Math.max(0.0F, this.level().getGameTime() - this.entityData.get(ACT_AT) + partial);
    }

    public void act(int act) {
        if (this.act() != act) {
            this.entityData.set(ACT, act);
            this.entityData.set(ACT_AT, this.level().getGameTime());
        }
    }

    /** It no longer looks like a person. */
    public boolean revealed() {
        return this.act() >= STARE;
    }

    /** Turns the head: degrees from the body (left positive, as the yaw goes) and up or down. */
    public void look(float yaw, float pitch) {
        this.entityData.set(LOOK_YAW, Mth.clamp(yaw, -180.0F, 180.0F));
        this.entityData.set(LOOK_PITCH, Mth.clamp(pitch, -70.0F, 70.0F));
    }

    // ------------------------------------------------------------------ on the client

    @Override
    public void tick() {
        double x = this.getX();
        double z = this.getZ();
        super.tick();
        if (this.level().isClientSide()) {
            double dx = this.getX() - this.xo;
            double dz = this.getZ() - this.zo;
            float d = (float) Math.sqrt(dx * dx + dz * dz);
            if (d > 3.0F) {
                d = 0.0F;
            }
            this.strideOld = this.stride;
            this.stride += d;
            this.walk.update(Math.min(d * 4.0F, 1.0F), 0.4F, 1.0F);
            this.headYawOld = this.headYaw;
            this.headPitchOld = this.headPitch;
            float k = this.act() == LOOK_BACK ? 0.45F : 0.28F;
            this.headYaw += (this.entityData.get(LOOK_YAW) - this.headYaw) * k;
            this.headPitch += (this.entityData.get(LOOK_PITCH) - this.headPitch) * k;
        }
    }

    public float stride(float partial) {
        return Mth.lerp(partial, this.strideOld, this.stride);
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 96.0 * 96.0;
    }

    // ------------------------------------------------------------------ nothing touches it

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        return false;
    }

    /** The arm that comes down from the hatch: the only thing that can be hit. */
    public boolean hangs() {
        return "braccio".equals(this.kind());
    }

    /** Its own place is the hatch, in the dark: the light is the one of the cabin below. */
    @Override
    public Vec3 getLightProbePosition(float partial) {
        Vec3 p = super.getLightProbePosition(partial);
        return this.hangs() ? p.add(0.0, -3.2, 0.0) : p;
    }

    @Override
    public boolean isPickable() {
        return this.hangs() && !this.isRemoved();
    }

    @Override
    protected AABB makeBoundingBox(Vec3 at) {
        return this.hangs() ? new AABB(at.x - 0.75, at.y - 3.95, at.z - 0.75, at.x + 0.75, at.y, at.z + 0.75) : super.makeBoundingBox(at);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
        super.onSyncedDataUpdated(accessor);
        if (KIND.equals(accessor)) {
            this.setPos(this.position());
        }
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
    }
}
