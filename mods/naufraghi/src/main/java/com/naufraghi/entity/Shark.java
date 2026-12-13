package com.naufraghi.entity;

import com.naufraghi.ModDamage;
import com.naufraghi.ModSounds;
import com.naufraghi.net.Net;
import com.naufraghi.raft.RaftAim;
import com.naufraghi.raft.Rafts;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.fish.WaterAnimal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.UUID;

/**
 * The great white. It cruises at the surface with its fin out, circles whoever goes into the water,
 * charges and bites; when everybody stays on the raft it comes for the raft and tears logs off it until
 * someone stabs it. Hurt enough, it goes away for a while.
 *
 * The server decides where it goes; the client only draws it (swimming, turning, biting).
 */
public class Shark extends WaterAnimal implements Enemy {
    public static final int CRUISE = 0;
    public static final int STALK = 1;
    public static final int CHARGE = 2;
    public static final int BITE = 3;
    public static final int RAFT = 4;
    public static final int RETREAT = 5;

    /** Ticks of a bite: jaws open, snap at SNAP, shake, let go. */
    public static final int BITE_TICKS = 16;
    public static final int SNAP = 7;
    /** Damage of a bite on a player (its own damage type: not scaled by difficulty). */
    public static final float BITE_DAMAGE = 7.0F;
    /** Damage to a raft tile at each tug (a log has 100, planks 200). */
    public static final int RAFT_BITE = 8;
    /** The body axis is this high above the entity's feet; the fin top is FIN above it. */
    public static final double AXIS = 11.0 / 16.0;
    public static final double FIN_TOP = 35.0 / 16.0;
    /** Where the mouth is, ahead of the entity position. */
    public static final double MOUTH = 1.45;
    /** Logs what the shark decides (-Dnaufraghi.debug=true). */
    public static final boolean DEBUG = Boolean.getBoolean("naufraghi.debug") || java.nio.file.Files.exists(java.nio.file.Path.of("naufraghi.debug"));

    private static final EntityDataAccessor<Integer> MODE = SynchedEntityData.defineId(Shark.class, EntityDataSerializers.INT);
    /** Game time when the current bite (or raft hold) started. */
    private static final EntityDataAccessor<Integer> ACTION_TIME = SynchedEntityData.defineId(Shark.class, EntityDataSerializers.INT);

    // ---- server
    private @Nullable UUID targetId;
    private @Nullable UUID raftId;
    private int raftX;
    private int raftZ;
    private int modeTicks;
    private double circle;
    private int circleDir = 1;
    private double speed;
    private float fear;
    private int nextRaftAttack = 1200;
    private int tensionCooldown;
    private Vec3 home = Vec3.ZERO;

    // ---- client (animation)
    public float swim;
    public float swimO;
    public float bend;
    public float bendO;
    private float lastYaw;
    public float pitchSmooth;
    public float pitchSmoothO;

    public Shark(EntityType<? extends Shark> type, Level level) {
        super(type, level);
        this.xpReward = 20;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 60.0)
                .add(Attributes.ATTACK_DAMAGE, BITE_DAMAGE)
                .add(Attributes.MOVEMENT_SPEED, 1.0)
                .add(Attributes.ARMOR, 2.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.9)
                .add(Attributes.FOLLOW_RANGE, 64.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(MODE, CRUISE);
        builder.define(ACTION_TIME, 0);
    }

    public int mode() {
        return this.entityData.get(MODE);
    }

    private void setMode(int m) {
        if (this.mode() != m) {
            if (DEBUG) {
                com.naufraghi.Naufraghi.LOGGER.info("[shark] {} {} -> {} at {} {} {}", this.getId(), this.mode(), m, (int) this.getX(), (int) this.getY(), (int) this.getZ());
            }
            this.entityData.set(MODE, m);
            this.modeTicks = 0;
            if (m == BITE || m == RAFT) {
                this.entityData.set(ACTION_TIME, (int) this.level().getGameTime());
            }
        }
    }

    /** Ticks since the current bite or raft hold started (with the partial tick, for drawing). */
    public float actionAge(float partial) {
        return (int) this.level().getGameTime() - this.entityData.get(ACTION_TIME) + partial;
    }

    // ------------------------------------------------------------------------------------------ brain

    @Override
    protected void registerGoals() {
        // everything is in customServerAiStep
    }

    private @Nullable Player target(ServerLevel level) {
        if (this.targetId == null) {
            return null;
        }
        Player p = level.getPlayerByUUID(this.targetId);
        if (p == null || !p.isAlive() || p.isSpectator() || p.isCreative() || p.distanceToSqr(this) > 80 * 80) {
            this.targetId = null;
            return null;
        }
        return p;
    }

    /** The closest player worth hunting: survival players at sea (a bleeding one counts as three times closer). */
    private @Nullable Player pickTarget(ServerLevel level) {
        Player best = null;
        double bestD = 64 * 64;
        for (ServerPlayer p : level.players()) {
            if (p.isSpectator() || p.isCreative() || !p.isAlive()) {
                continue;
            }
            double d = p.distanceToSqr(this);
            if (p.hasEffect(com.naufraghi.effect.ModEffects.BLEEDING) && d < 96 * 96) {
                // it smells blood from far away
                d /= 9.0;
            }
            if (d < bestD) {
                bestD = d;
                best = p;
            }
        }
        return best;
    }

    /** A player in the water (not on a raft, not standing in the shallows). */
    public static boolean swimming(Player p) {
        return p.isInWater() && RaftAim.standingOn(p) == null && !(p.onGround() && p.getFluidHeight(FluidTags.WATER) < 1.0);
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        this.modeTicks++;
        if (this.tensionCooldown > 0) {
            this.tensionCooldown--;
        }
        if (this.nextRaftAttack > 0) {
            this.nextRaftAttack--;
        }
        this.fear = Math.max(0.0F, this.fear - 0.01F);
        if (!this.isInWater()) {
            // stranded: thrash and slide back towards the water
            this.speed = 0.0;
            if (this.onGround() && this.tickCount % 12 == 0) {
                this.setDeltaMovement(this.random.nextGaussian() * 0.15, 0.35, this.random.nextGaussian() * 0.15);
                this.setYRot(this.getYRot() + (float) this.random.nextGaussian() * 40.0F);
            }
            return;
        }
        Player target = this.target(level);
        if (target == null && this.tickCount % 20 == 0) {
            target = this.pickTarget(level);
            this.targetId = target == null ? null : target.getUUID();
        }
        if (target != null) {
            this.home = target.position();
        }
        switch (this.mode()) {
            case CRUISE -> this.cruise(level, target);
            case STALK -> this.stalk(level, target);
            case CHARGE -> this.charge(level, target);
            case BITE -> this.bite(level, target);
            case RAFT -> this.raftAttack(level);
            case RETREAT -> this.retreat(level, target);
            default -> this.setMode(CRUISE);
        }
    }

    /** Lazy circles far around the player, the fin cutting the surface. */
    private void cruise(ServerLevel level, @Nullable Player target) {
        double r = 22.0 + 6.0 * Math.sin(this.tickCount * 0.004 + this.getId());
        this.circle += this.circleDir * 0.0075;
        Vec3 c = this.home;
        Vec3 goal = new Vec3(c.x + Math.cos(this.circle) * r, 0, c.z + Math.sin(this.circle) * r);
        this.swimTo(level, goal, this.finDepth(level, goal), 0.17);
        if (target == null) {
            return;
        }
        if (swimming(target) && this.modeTicks > 60) {
            this.targetId = target.getUUID();
            this.setMode(STALK);
            if (this.tensionCooldown == 0 && target instanceof ServerPlayer sp && ServerPlayNetworking.canSend(sp, Net.SharkNear.TYPE)) {
                ServerPlayNetworking.send(sp, new Net.SharkNear(this.getId()));
                this.tensionCooldown = 1200;
            }
            return;
        }
        Raft raft = RaftAim.standingOn(target);
        if (raft == null) {
            for (Raft rr : Rafts.near(level, target.getBoundingBox().inflate(6.0))) {
                raft = rr;
            }
        }
        if (raft != null && this.nextRaftAttack == 0 && this.modeTicks > 200) {
            int[] edge = this.edgeTile(raft);
            if (edge != null) {
                this.raftId = raft.getUUID();
                this.raftX = edge[0];
                this.raftZ = edge[1];
                this.setMode(RAFT);
                this.entityData.set(ACTION_TIME, Integer.MIN_VALUE / 2);
            }
        }
    }

    /** Closer circles around a swimmer, for a few seconds, then the charge. */
    private void stalk(ServerLevel level, @Nullable Player target) {
        if (target == null || !swimming(target)) {
            this.setMode(CRUISE);
            return;
        }
        if (target.hasEffect(com.naufraghi.effect.ModEffects.BLEEDING)) {
            // blood in the water: less patience
            this.modeTicks += 2;
        }
        double r = Math.max(6.0, 11.0 - this.modeTicks * 0.02);
        this.circle += this.circleDir * 0.03;
        Vec3 c = target.position();
        Vec3 goal = new Vec3(c.x + Math.cos(this.circle) * r, 0, c.z + Math.sin(this.circle) * r);
        // at the swimmer's depth: at the surface the fin shows, deeper it sinks out of sight
        double fin = this.finDepth(level, goal);
        double want = Math.min(fin, Math.max(this.floorBelow(level, goal) + 0.2, c.y + 0.3 - AXIS));
        this.swimTo(level, goal, want, 0.22);
        if (this.modeTicks > 100 + this.random.nextInt(60) || this.modeTicks > 60 && this.distanceTo(target) < 5.0) {
            this.setMode(CHARGE);
            this.level().playSound(null, this.getX(), this.getY(), this.getZ(), ModSounds.SHARK_SPLASH, SoundSource.HOSTILE, 1.4F, 0.9F);
        }
    }

    /** Straight at the swimmer, fast. */
    private void charge(ServerLevel level, @Nullable Player target) {
        if (target == null || !swimming(target) || this.modeTicks > 220) {
            this.setMode(target == null ? CRUISE : RETREAT);
            return;
        }
        Vec3 aim = target.position().add(0, target.getBbHeight() * 0.4 - AXIS, 0);
        this.swimTo(level, aim, aim.y, 0.40);
        if (this.mouth().distanceTo(target.position().add(0, target.getBbHeight() * 0.5, 0)) < 2.4
                || this.getBoundingBox().intersects(target.getBoundingBox().inflate(0.3))) {
            this.setMode(BITE);
        }
    }

    /** Jaws open, snap shut, shake the prey, let go and swim off. */
    private void bite(ServerLevel level, @Nullable Player target) {
        this.speed *= 0.85;
        if (target != null) {
            this.swimTo(level, target.position(), target.getY() - AXIS + 0.3, this.speed);
        } else {
            this.move(MoverType.SELF, Vec3.ZERO);
        }
        if (this.modeTicks == SNAP) {
            this.playSound(ModSounds.SHARK_BITE, 1.6F, 0.9F + this.random.nextFloat() * 0.2F);
            if (target != null && this.mouth().distanceTo(target.position().add(0, target.getBbHeight() * 0.5, 0)) < 2.8) {
                DamageSource src = this.damageSources().source(ModDamage.SHARK, this);
                if (target.hurtServer(level, src, BITE_DAMAGE)) {
                    // dragged along a little and pushed under
                    Vec3 pull = this.mouth().subtract(target.position()).scale(0.25);
                    target.setDeltaMovement(target.getDeltaMovement().add(pull.x, -0.25, pull.z));
                    target.needsSync = true;
                    level.sendParticles(ParticleTypes.DAMAGE_INDICATOR, target.getX(), target.getY() + 1.0, target.getZ(), 6, 0.3, 0.3, 0.3, 0.1);
                    if (target instanceof ServerPlayer sp && ServerPlayNetworking.canSend(sp, Net.SharkBite.TYPE)) {
                        ServerPlayNetworking.send(sp, new Net.SharkBite(this.getId()));
                    }
                }
            }
            level.sendParticles(ParticleTypes.BUBBLE, this.mouth().x, this.mouth().y, this.mouth().z, 25, 0.5, 0.4, 0.5, 0.15);
        }
        if (this.modeTicks >= BITE_TICKS) {
            this.setMode(RETREAT);
        }
    }

    /** Swim to a log at the edge of the raft, bite it and tug until it breaks or someone hurts us. */
    private void raftAttack(ServerLevel level) {
        Raft raft = this.raftId != null && level.getEntity(this.raftId) instanceof Raft r ? r : null;
        if (raft == null || !raft.isAlive() || !raft.hasTile(this.raftX, this.raftZ) || this.modeTicks > 900) {
            this.raftDone();
            return;
        }
        // the side of the tile that faces open water
        int[] out = this.outward(raft, this.raftX, this.raftZ);
        Vec3 tile = new Vec3(raft.getX() + this.raftX, raft.getY(), raft.getZ() + this.raftZ);
        Vec3 side = tile.add(out[0] * 0.6, 0, out[1] * 0.6);
        // the mouth goes to the side of the tile, the body points away from the raft
        Vec3 stand = side.add(out[0] * MOUTH, 0, out[1] * MOUTH);
        double depth = raft.getY() - AXIS - 0.35;
        int hold = this.entityData.get(ACTION_TIME);
        boolean holding = (int) level.getGameTime() - hold < 100000 && hold != Integer.MIN_VALUE / 2;
        if (!holding) {
            Vec3 approach = stand.add(out[0] * 6.0, 0, out[1] * 6.0);
            double dStand = horizontal(this.position(), stand);
            Vec3 goal = dStand > 7.0 ? approach : stand;
            this.swimTo(level, goal, dStand > 7.0 ? this.finDepth(level, goal) : depth, dStand > 7.0 ? 0.3 : 0.16);
            if (dStand < 0.9) {
                this.entityData.set(ACTION_TIME, (int) level.getGameTime());
                this.playSound(ModSounds.SHARK_BITE, 1.5F, 0.8F);
            }
            return;
        }
        // holding on: face the raft, stay put, tug every second
        this.speed = 0.0;
        float yaw = (float) (Mth.atan2(-out[1], -out[0]) * Mth.RAD_TO_DEG) - 90.0F;
        this.setYRot(Mth.approachDegrees(this.getYRot(), yaw, 10.0F));
        this.yBodyRot = this.getYRot();
        this.yHeadRot = this.getYRot();
        Vec3 to = new Vec3(stand.x - this.getX(), depth - this.getY(), stand.z - this.getZ());
        this.setDeltaMovement(to.scale(0.25));
        this.move(MoverType.SELF, this.getDeltaMovement());
        int age = (int) level.getGameTime() - hold;
        if (age > 0 && age % 20 == 10) {
            raft.damageTile(this.raftX, this.raftZ, RAFT_BITE);
            this.playSound(ModSounds.RAFT_BITE, 1.4F, 0.8F + this.random.nextFloat() * 0.3F);
            level.playSound(null, raft.getX(), raft.getY(), raft.getZ(), ModSounds.RAFT_CREAK, SoundSource.BLOCKS, 1.0F, 0.7F);
            level.sendParticles(ParticleTypes.SPLASH, side.x, raft.getY() + 0.2, side.z, 20, 0.5, 0.1, 0.5, 0.2);
            // everybody on the raft feels it
            for (ServerPlayer p : level.players()) {
                if (RaftAim.standingOn(p) == raft && ServerPlayNetworking.canSend(p, Net.RaftShake.TYPE)) {
                    ServerPlayNetworking.send(p, new Net.RaftShake(raft.getId()));
                }
            }
            if (!raft.hasTile(this.raftX, this.raftZ)) {
                this.raftDone();
            }
        }
    }

    private void raftDone() {
        this.raftId = null;
        this.nextRaftAttack = 1800 + this.random.nextInt(1800);
        this.setMode(RETREAT);
    }

    /** Swim away, deep, for a while. */
    private void retreat(ServerLevel level, @Nullable Player target) {
        Vec3 from = target != null ? target.position() : this.home;
        Vec3 away = this.position().subtract(from);
        away = new Vec3(away.x, 0, away.z);
        if (away.lengthSqr() < 0.01) {
            away = new Vec3(1, 0, 0);
        }
        Vec3 goal = this.position().add(away.normalize().scale(12.0));
        this.swimTo(level, goal, this.floorBelow(level, goal) + 1.5, 0.3);
        int length = this.fear > 0 ? 400 : 120;
        if (this.modeTicks > length) {
            this.fear = 0;
            this.circleDir = this.random.nextBoolean() ? 1 : -1;
            this.circle = Math.atan2(this.getZ() - from.z, this.getX() - from.x);
            this.setMode(CRUISE);
        }
    }

    /** The tile of the raft on the edge closest to us. */
    private int @Nullable [] edgeTile(Raft raft) {
        int[] best = null;
        double bestD = Double.MAX_VALUE;
        for (int key : raft.tiles().keySet()) {
            int x = Raft.kx(key);
            int z = Raft.kz(key);
            if (this.outward(raft, x, z) == null) {
                continue;
            }
            double d = this.distanceToSqr(raft.getX() + x, raft.getY(), raft.getZ() + z);
            if (d < bestD) {
                bestD = d;
                best = new int[]{x, z};
            }
        }
        return best;
    }

    /** A direction from the tile to open water (no tile there), the one facing us most. */
    private int @Nullable [] outward(Raft raft, int x, int z) {
        int[] best = null;
        double bestDot = -2;
        Vec3 toMe = new Vec3(this.getX() - (raft.getX() + x), 0, this.getZ() - (raft.getZ() + z));
        for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
            if (raft.hasTile(x + d[0], z + d[1])) {
                continue;
            }
            double dot = toMe.lengthSqr() < 0.01 ? 0 : (d[0] * toMe.x + d[1] * toMe.z) / toMe.length();
            if (dot > bestDot) {
                bestDot = dot;
                best = d;
            }
        }
        return best;
    }

    // ------------------------------------------------------------------------------------------ swimming

    /** Where the mouth is now. */
    public Vec3 mouth() {
        Vec3 f = Vec3.directionFromRotation(this.getXRot(), this.getYRot());
        return this.position().add(0, AXIS - 0.15, 0).add(f.scale(MOUTH));
    }

    private static double horizontal(Vec3 a, Vec3 b) {
        double dx = a.x - b.x;
        double dz = a.z - b.z;
        return Math.sqrt(dx * dx + dz * dz);
    }

    /** The water surface over a point (NaN if no water). */
    private double surface(Level level, double x, double z) {
        return Raft.surface(level, x, this.getY() + 1.0, z);
    }

    /** Height of the entity that keeps the fin out of the water: the "fin on the horizon". */
    private double finDepth(Level level, Vec3 at) {
        double s = this.surface(level, at.x, at.z);
        if (Double.isNaN(s)) {
            s = this.surface(level, this.getX(), this.getZ());
        }
        if (Double.isNaN(s)) {
            return this.getY();
        }
        // the back just under the surface: the top of the body is 21.5 px above the feet
        return Math.max(s - 1.42, this.floorBelow(level, at) + 0.2);
    }

    private double floorBelow(Level level, Vec3 at) {
        BlockPos.MutableBlockPos p = BlockPos.containing(at.x, this.getY() + 1, at.z).mutable();
        for (int i = 0; i < 24; i++) {
            if (!level.getFluidState(p).is(FluidTags.WATER)) {
                return p.getY() + 1.0;
            }
            p.move(0, -1, 0);
        }
        return p.getY();
    }

    /** Can we get at a point to bite: at least 2 blocks of water there. */
    private boolean reachable(Level level, Vec3 p) {
        double s = this.surface(level, p.x, p.z);
        if (Double.isNaN(s)) {
            return false;
        }
        return level.getFluidState(BlockPos.containing(p.x, s - 2.0, p.z)).is(FluidTags.WATER);
    }

    /** Is the water deep enough there for us (3 blocks)? */
    private boolean deep(Level level, double x, double z) {
        double s = this.surface(level, x, z);
        if (Double.isNaN(s)) {
            return false;
        }
        BlockPos p = BlockPos.containing(x, s - 3.0, z);
        return level.getFluidState(p).is(FluidTags.WATER);
    }

    /**
     * Steer towards a point: turns at a limited rate (wider when fast), pitches towards the wanted
     * depth, accelerates gently. Shallow water ahead: turn away.
     */
    private void swimTo(ServerLevel level, Vec3 goal, double wantY, double wantSpeed) {
        Vec3 to = new Vec3(goal.x - this.getX(), 0, goal.z - this.getZ());
        boolean close = this.mode() == CHARGE && to.lengthSqr() < 10.0 * 10.0;
        float yaw = this.getYRot();
        if (to.lengthSqr() > 0.04) {
            float want = (float) (Mth.atan2(to.z, to.x) * Mth.RAD_TO_DEG) - 90.0F;
            // shallows ahead: turn back towards deep water (charging, only if the prey itself is out of reach)
            Vec3 ahead = this.position().add(Vec3.directionFromRotation(0, yaw).scale(2.5 + this.speed * 5));
            boolean charging = this.mode() == CHARGE;
            boolean blocked = charging ? !this.reachable(level, goal) : !this.deep(level, ahead.x, ahead.z);
            if (blocked && this.mode() != BITE && this.mode() != RAFT) {
                want = yaw + 25.0F * this.circleDir;
                if (this.mode() == CHARGE || this.mode() == STALK) {
                    this.setMode(RETREAT);
                }
            }
            float rate = close ? 12.0F : (float) (7.0 - this.speed * 8.0);
            yaw = Mth.approachDegrees(yaw, want, Math.max(2.5F, rate));
        }
        this.setYRot(yaw);
        this.yBodyRot = yaw;
        this.yHeadRot = yaw;
        this.speed += Mth.clamp(wantSpeed - this.speed, -0.03, 0.02);
        double vmax = this.mode() == CHARGE ? 0.3 : 0.12;
        double dy = Mth.clamp(wantY - this.getY(), -vmax, vmax);
        double s = this.surface(level, this.getX(), this.getZ());
        if (!Double.isNaN(s) && this.getY() + dy > s - 1.2) {
            dy = Math.min(dy, s - 1.2 - this.getY());
        }
        float pitch = (float) Mth.clamp(-Math.atan2(dy, Math.max(0.05, this.speed)) * Mth.RAD_TO_DEG, -30, 30);
        this.setXRot(Mth.approach(this.getXRot(), pitch, 2.0F));
        Vec3 f = Vec3.directionFromRotation(0, yaw);
        this.setDeltaMovement(f.x * this.speed, dy, f.z * this.speed);
    }

    @Override
    public void travel(Vec3 input) {
        if (this.isInWater() && !this.isDeadOrDying()) {
            this.move(MoverType.SELF, this.getDeltaMovement());
        } else {
            super.travel(input);
        }
    }

    // ------------------------------------------------------------------------------------------ ticking, client

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide()) {
            this.clientTick();
        }
    }

    private void clientTick() {
        this.swimO = this.swim;
        this.bendO = this.bend;
        this.pitchSmoothO = this.pitchSmooth;
        Vec3 v = new Vec3(this.getX() - this.xo, 0, this.getZ() - this.zo);
        double sp = v.length();
        int m = this.mode();
        float beat = (float) (0.16 + sp * 1.1);
        if (m == RAFT) {
            beat = 0.55F;
        } else if (m == BITE) {
            beat = 0.45F;
        }
        if (this.isDeadOrDying()) {
            beat = 0.03F;
        }
        this.swim += beat;
        float yawRate = Mth.wrapDegrees(this.getYRot() - this.lastYaw);
        this.lastYaw = this.getYRot();
        this.bend += (Mth.clamp(yawRate * 2.2F, -30, 30) - this.bend) * 0.15F;
        this.pitchSmooth += (this.getXRot() - this.pitchSmooth) * 0.2F;
        // the fin cuts the surface: a wake of spray
        double s = Raft.surface(this.level(), this.getX(), this.getY() + 2.0, this.getZ());
        if (!Double.isNaN(s) && sp > 0.05 && !this.isDeadOrDying()) {
            Vec3 back = Vec3.directionFromRotation(0, this.getYRot()).scale(-1.2);
            double finY = this.getY() + FIN_TOP;
            if (finY > s && this.getY() + AXIS < s) {
                for (int i = 0; i < 2; i++) {
                    this.level().addParticle(ParticleTypes.SPLASH, this.getX() + back.x + this.random.nextGaussian() * 0.15, s + 0.05,
                            this.getZ() + back.z + this.random.nextGaussian() * 0.15, 0, 0.05, 0);
                }
                if (this.random.nextInt(3) == 0) {
                    this.level().addParticle(ParticleTypes.BUBBLE, this.getX() + back.x * 2, s - 0.2, this.getZ() + back.z * 2, 0, 0, 0);
                }
            }
        }
    }

    // ------------------------------------------------------------------------------------------ damage, death

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        boolean hurt = super.hurtServer(level, source, amount);
        if (hurt && source.getEntity() instanceof Player p) {
            this.fear += amount;
            if (this.mode() == RAFT) {
                // let go of the raft at once
                this.raftDone();
                this.fear += 4.0F;
            }
            if (this.fear >= 9.0F && this.mode() != RETREAT) {
                this.targetId = p.getUUID();
                this.setMode(RETREAT);
            } else if (this.mode() == CRUISE && swimming(p)) {
                this.targetId = p.getUUID();
                this.setMode(CHARGE);
            }
        }
        return hurt;
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (this.level() instanceof ServerLevel level) {
            com.naufraghi.raft.SharkSpawner.died(level, this);
        }
    }

    @Override
    protected void tickDeath() {
        // belly up, floating to the surface, then gone
        this.deathTime++;
        if (this.level() instanceof ServerLevel level) {
            double s = Raft.surface(level, this.getX(), this.getY() + 2.0, this.getZ());
            double y = this.getY();
            if (!Double.isNaN(s) && y < s - 0.9) {
                this.setPos(this.getX(), y + 0.04, this.getZ());
            }
            if (this.deathTime >= 100 && !this.isRemoved()) {
                level.broadcastEntityEvent(this, (byte) 60);
                this.remove(RemovalReason.KILLED);
            }
        }
    }

    @Override
    protected @Nullable SoundEvent getHurtSound(DamageSource source) {
        return ModSounds.SHARK_HURT;
    }

    @Override
    protected @Nullable SoundEvent getDeathSound() {
        return ModSounds.SHARK_DEATH;
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return null;
    }

    @Override
    protected float getSoundVolume() {
        return 1.4F;
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return distance > 100.0 * 100.0;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void doPush(Entity entity) {
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 200.0 * 200.0;
    }

    @Override
    public int getMaxHeadXRot() {
        return 30;
    }

    // ------------------------------------------------------------------------------------------ saving

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putInt("raft_cooldown", this.nextRaftAttack);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.nextRaftAttack = input.getIntOr("raft_cooldown", 1200);
    }

    /** For pictures: hold a pose (mode) as if biting, with the clock started now. */
    public void pose(int mode) {
        this.entityData.set(MODE, mode);
        this.entityData.set(ACTION_TIME, (int) this.level().getGameTime());
    }

    /**
     * The temple's guardian: woken by who took the relic, it goes straight for them, bigger and tougher than
     * the sharks of the open sea.
     */
    public void guard(Player p) {
        this.targetId = p.getUUID();
        this.home = p.position();
        this.setPersistenceRequired();
        var health = this.getAttribute(Attributes.MAX_HEALTH);
        if (health != null) {
            health.setBaseValue(100.0);
            this.setHealth(100.0F);
        }
        this.setMode(STALK);
        // a short stalk: it was waiting
        this.modeTicks = 70;
    }

    /** For tests and videos: go for the raft now. */
    public void provokeRaft() {
        this.nextRaftAttack = 0;
        if (this.mode() == CRUISE) {
            this.modeTicks = 1000;
        }
    }

    /** Sharks near a point (for the spawner). */
    public static List<Shark> near(ServerLevel level, Vec3 at, double r) {
        return level.getEntitiesOfClass(Shark.class, new AABB(at, at).inflate(r));
    }
}
