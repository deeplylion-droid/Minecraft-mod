package com.troll.entity;

import com.troll.ModSounds;
import com.troll.arena.Arena;
import com.troll.arena.ArenaData;
import com.troll.arena.ArenaFile;
import com.troll.creature.CreatureAct;
import com.troll.creature.CreatureBody;
import com.troll.creature.CreatureFile;
import com.troll.creature.CreaturePowers;
import com.troll.creature.Creatures;
import com.troll.net.Net;
import com.troll.server.Fx;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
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

/**
 * A shark that swims by itself: hostile in the flooded arena, or a friend called by the creature (it has an owner,
 * fights for him and leaves after a while). It has the size, the health and the bite of one of the file's stages.
 * No goals: it wanders between points in the water, charges, bites, swims off and starts again.
 */
public class Shark extends WaterAnimal implements Enemy {
    public static final int WANDER = 0;
    public static final int CHARGE = 1;
    public static final int BITE = 2;
    public static final int AWAY = 3;

    private static final int BITE_TICKS = 12;
    /** The jaws snap shut this many ticks after they open. */
    private static final int SNAP = 5;

    private static final EntityDataAccessor<Integer> STAGE = SynchedEntityData.defineId(Shark.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> MODE = SynchedEntityData.defineId(Shark.class, EntityDataSerializers.INT);
    /** Game time when the mode started. */
    private static final EntityDataAccessor<Integer> SINCE = SynchedEntityData.defineId(Shark.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> HOSTILE = SynchedEntityData.defineId(Shark.class, EntityDataSerializers.BOOLEAN);

    // ---- server
    private @Nullable UUID owner;
    /** Ticks it still stays (-1 = no limit). */
    private int left = -1;
    private @Nullable UUID targetId;
    private int modeTicks;
    private double speed;
    private @Nullable Vec3 point;
    private int pointTicks;
    private int patience = 40;

    // ---- client (drawing)
    public float swim;
    public float swimO;
    public float bend;
    public float bendO;
    public float pitch;
    public float pitchO;
    /** 0 in the water ... 1 lying on land (it fades in a few ticks). */
    public float dry;
    public float dryO;
    private float lastYaw;

    public Shark(EntityType<? extends Shark> type, Level level) {
        super(type, level);
        this.xpReward = 5;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 20.0)
                .add(Attributes.ATTACK_DAMAGE, 5.0)
                .add(Attributes.MOVEMENT_SPEED, 1.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.4)
                .add(Attributes.FOLLOW_RANGE, 32.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(STAGE, 1);
        builder.define(MODE, WANDER);
        builder.define(SINCE, 0);
        builder.define(HOSTILE, true);
    }

    /** What it is: the stage whose body it has, whose friend it is (null = everybody's enemy) and for how long. */
    public void setup(int stage, @Nullable UUID owner, int ticks) {
        this.entityData.set(STAGE, stage);
        this.owner = owner;
        this.left = ticks;
        this.entityData.set(HOSTILE, owner == null);
        this.body(true);
    }

    public int stage() {
        return this.entityData.get(STAGE);
    }

    public boolean hostile() {
        return this.entityData.get(HOSTILE);
    }

    public @Nullable UUID owner() {
        return this.owner;
    }

    public float length() {
        return CreatureFile.of(this.level()).stage(this.stage()).length();
    }

    private void body(boolean heal) {
        CreatureFile.Stage s = CreatureFile.of(this.level()).stage(this.stage());
        base(this.getAttribute(Attributes.MAX_HEALTH), s.health());
        base(this.getAttribute(Attributes.ATTACK_DAMAGE), s.damage());
        this.refreshDimensions();
        if (heal) {
            this.setHealth(this.getMaxHealth());
        }
    }

    private static void base(@Nullable AttributeInstance i, double v) {
        if (i != null) {
            i.setBaseValue(v);
        }
    }

    @Override
    protected EntityDimensions getDefaultDimensions(Pose pose) {
        // called by the constructor too, before the synched data is there
        if (this.entityData == null) {
            return super.getDefaultDimensions(pose);
        }
        CreatureFile f = CreatureFile.of(this.level());
        return CreatureBody.dimensions(f, f.stage(this.stage()).length());
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (STAGE.equals(key)) {
            this.refreshDimensions();
        }
    }

    public int mode() {
        return this.entityData.get(MODE);
    }

    private void setMode(int m) {
        if (this.mode() != m) {
            this.entityData.set(MODE, m);
            this.modeTicks = 0;
            this.point = null;
            this.entityData.set(SINCE, (int) this.level().getGameTime());
        }
    }

    /** What to draw, as for a player creature: the bite, or nothing. */
    public int act() {
        return this.mode() == BITE ? CreatureAct.BITE : CreatureAct.NONE;
    }

    /** Ticks since the mode began (partial for drawing). */
    public float modeAge(float partial) {
        return (int) this.level().getGameTime() - this.entityData.get(SINCE) + partial;
    }

    // ------------------------------------------------------------------ brain

    @Override
    protected void registerGoals() {
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        this.modeTicks++;
        if (this.left > 0 && --this.left == 0) {
            this.goAway();
            return;
        }
        if (this.owner != null && this.tickCount % 40 == 0) {
            // his friend is not the creature any more (or left): nothing to do here
            ServerPlayer o = level.getServer().getPlayerList().getPlayer(this.owner);
            if (o == null || !CreatureBody.is(o) || o.level() != level) {
                this.goAway();
                return;
            }
        }
        if (!this.isInWater()) {
            this.speed = 0.0;
            if (this.onGround() && this.tickCount % 12 == 0) {
                // stranded: it thrashes about
                this.setDeltaMovement(this.random.nextGaussian() * 0.16, 0.34, this.random.nextGaussian() * 0.16);
                this.setYRot(this.getYRot() + (float) this.random.nextGaussian() * 40.0F);
            }
            return;
        }
        LivingEntity target = this.target(level);
        if (target == null && this.tickCount % 10 == 0) {
            target = this.pick(level);
            this.targetId = target == null ? null : target.getUUID();
        }
        switch (this.mode()) {
            case CHARGE -> this.charge(level, target);
            case BITE -> this.bite(level, target);
            case AWAY -> this.away(level);
            default -> this.wander(level, target);
        }
    }

    private @Nullable LivingEntity target(ServerLevel level) {
        if (this.targetId == null) {
            return null;
        }
        if (level.getEntity(this.targetId) instanceof LivingEntity e && this.wants(e) && e.distanceToSqr(this) < 40.0 * 40.0) {
            return e;
        }
        this.targetId = null;
        return null;
    }

    /** Does it go for this one? */
    private boolean wants(LivingEntity e) {
        if (e == this || !e.isAlive() || !e.isInWater()) {
            return false;
        }
        if (e instanceof Player p && (p.isSpectator() || p.isCreative())) {
            return false;
        }
        if (this.owner != null) {
            if (this.owner.equals(e.getUUID()) || e instanceof Shark s && this.owner.equals(s.owner)) {
                return false;
            }
            return e instanceof Player || e instanceof Enemy;
        }
        if (e instanceof Player p) {
            if (!ArenaFile.get().hostile) {
                return false;
            }
            return !CreatureBody.is(p) || ArenaFile.get().huntCreature && !CreaturePowers.feared(p, this.stage());
        }
        // friends of the creature are fair game for the hostile ones
        return e instanceof Shark s && s.owner != null;
    }

    private @Nullable LivingEntity pick(ServerLevel level) {
        LivingEntity best = null;
        double bestD = 28.0 * 28.0;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(28.0), this::wants)) {
            double d = e.distanceToSqr(this);
            // people first
            if (!(e instanceof Player)) {
                d *= 2.5;
            }
            if (d < bestD && this.hasLineOfSight(e)) {
                bestD = d;
                best = e;
            }
        }
        return best;
    }

    /** From point to point in the water; with somebody in sight, a short while of circling, then the charge. */
    private void wander(ServerLevel level, @Nullable LivingEntity target) {
        if (this.point == null || --this.pointTicks <= 0 || this.point.distanceToSqr(this.position()) < 1.5) {
            this.point = this.somewhere(level, target == null ? this.position() : target.position(), 9.0);
            this.pointTicks = 70;
        }
        if (this.horizontalCollision && this.pointTicks < 60) {
            this.pointTicks = 0;
        }
        this.swimTo(level, this.point == null ? this.position() : this.point, target == null ? 0.13 : 0.19, 6.0F);
        if (target != null && this.modeTicks > this.patience) {
            this.setMode(CHARGE);
            Fx.sound(this, ModSounds.CREATURE_DASH, 0.8F, 0.9F);
        }
    }

    private void charge(ServerLevel level, @Nullable LivingEntity target) {
        if (target == null || this.modeTicks > 120) {
            this.setMode(AWAY);
            return;
        }
        Vec3 aim = CreatureBody.middle(target).subtract(0.0, this.getBbHeight() * 0.5, 0.0);
        this.swimTo(level, aim, 0.34 + this.length() * 0.012, 14.0F);
        if (this.mouth().distanceTo(CreatureBody.middle(target)) < 0.7 + this.length() * 0.18 + target.getBbWidth() * 0.5
                || this.getBoundingBox().inflate(0.15).intersects(target.getBoundingBox())) {
            this.setMode(BITE);
        }
    }

    private void bite(ServerLevel level, @Nullable LivingEntity target) {
        this.swimTo(level, target == null ? this.position().add(this.getLookAngle()) : target.position(), this.speed * 0.8, 10.0F);
        if (this.modeTicks == SNAP) {
            Fx.sound(this, ModSounds.CREATURE_BITE, 1.2F, Mth.clamp(1.4F - this.length() * 0.08F, 0.6F, 1.4F));
            if (target != null && this.mouth().distanceTo(CreatureBody.middle(target)) < 1.4 + this.length() * 0.25 + target.getBbWidth() * 0.5) {
                ServerPlayer friend = this.owner == null ? null : level.getServer().getPlayerList().getPlayer(this.owner);
                DamageSource src = friend == null ? Creatures.source(level, Creatures.BITE, this)
                        : new DamageSource(Creatures.source(level, Creatures.BITE, null).typeHolder(), this, friend);
                if (target.hurtServer(level, src, (float) this.getAttributeValue(Attributes.ATTACK_DAMAGE))) {
                    Vec3 pull = this.mouth().subtract(target.position()).scale(0.2);
                    target.setDeltaMovement(target.getDeltaMovement().add(pull.x, -0.2, pull.z));
                    target.syncVelocity = true;
                    if (target instanceof ServerPlayer sp) {
                        Fx.to(sp, Net.BITTEN, 0);
                    }
                }
            }
            Vec3 m = this.mouth();
            level.sendParticles(ParticleTypes.BUBBLE, m.x, m.y, m.z, 16, 0.3, 0.3, 0.3, 0.12);
        }
        if (this.modeTicks >= BITE_TICKS) {
            this.setMode(AWAY);
        }
    }

    private void away(ServerLevel level) {
        if (this.point == null) {
            LivingEntity from = this.target(level);
            Vec3 best = null;
            double far = -1.0;
            for (int i = 0; i < 6; i++) {
                Vec3 p = this.somewhere(level, this.position(), 12.0);
                if (p != null) {
                    double d = p.distanceToSqr(from == null ? this.position() : from.position());
                    if (d > far) {
                        far = d;
                        best = p;
                    }
                }
            }
            this.point = best == null ? this.position() : best;
        }
        this.swimTo(level, this.point, 0.26, 9.0F);
        if (this.modeTicks > 55 || this.point.distanceToSqr(this.position()) < 1.5) {
            this.patience = 30 + this.random.nextInt(50);
            this.setMode(WANDER);
        }
    }

    /** It turns and swims off for good: bubbles, and it is gone. */
    public void goAway() {
        if (this.level() instanceof ServerLevel level && this.isAlive()) {
            Vec3 m = CreatureBody.middle(this);
            level.sendParticles(ParticleTypes.BUBBLE, m.x, m.y, m.z, 60, this.length() * 0.3, 0.4, this.length() * 0.3, 0.2);
            level.sendParticles(ParticleTypes.SPLASH, m.x, m.y, m.z, 30, this.length() * 0.3, 0.3, this.length() * 0.3, 0.2);
            this.discard();
        }
    }

    // ------------------------------------------------------------------ swimming

    public Vec3 mouth() {
        return CreatureBody.middle(this).add(Vec3.directionFromRotation(this.getXRot(), this.getYRot()).scale(this.length() * 0.42));
    }

    /** A point of water around {@code near} where the body fits (inside the arena, if there is one). Null if none was found. */
    private @Nullable Vec3 somewhere(ServerLevel level, Vec3 near, double range) {
        ArenaData.Square sq = ArenaData.get(level.getServer()).square(level);
        for (int i = 0; i < 14; i++) {
            double x = near.x + (this.random.nextDouble() * 2.0 - 1.0) * range;
            double z = near.z + (this.random.nextDouble() * 2.0 - 1.0) * range;
            double y = near.y + (this.random.nextDouble() * 1.6 - 0.8) * range * 0.6;
            double half = this.getBbWidth() * 0.5 + 0.2;
            if (sq != null) {
                x = Mth.clamp(x, sq.minX() + half, sq.minX() + ArenaData.SIZE - half);
                z = Mth.clamp(z, sq.minZ() + half, sq.minZ() + ArenaData.SIZE - half);
            }
            Vec3 p = new Vec3(x, y, z);
            if (fits(level, this, p)) {
                return p;
            }
        }
        return null;
    }

    /** Is there water all the way through the body put here, and no blocks? */
    private static boolean fits(ServerLevel level, Shark s, Vec3 p) {
        EntityDimensions d = s.getDimensions(Pose.STANDING);
        AABB box = d.makeBoundingBox(p);
        return water(level, p.add(0.0, 0.1, 0.0)) && water(level, p.add(0.0, d.height() - 0.05, 0.0)) && level.noCollision(s, box);
    }

    private static boolean water(ServerLevel level, Vec3 p) {
        return level.getFluidState(BlockPos.containing(p)).is(FluidTags.WATER);
    }

    /** Turns at a limited rate, accelerates gently, never pokes out of the water more than its fin. */
    private void swimTo(ServerLevel level, Vec3 goal, double want, float turn) {
        Vec3 to = goal.subtract(this.position());
        float yaw = this.getYRot();
        if (to.horizontalDistanceSqr() > 0.05) {
            yaw = Mth.approachDegrees(yaw, (float) (Mth.atan2(to.z, to.x) * Mth.RAD_TO_DEG) - 90.0F, turn);
        }
        this.setYRot(yaw);
        this.yBodyRot = yaw;
        this.yHeadRot = yaw;
        // it slows down when what it wants is behind it
        double facing = to.horizontalDistanceSqr() < 0.05 ? 1.0
                : Vec3.directionFromRotation(0.0F, yaw).dot(new Vec3(to.x, 0.0, to.z).normalize());
        double v = want * (facing > 0.5 ? 1.0 : 0.55);
        this.speed += Mth.clamp(v - this.speed, -0.03, 0.022);
        double most = this.mode() == CHARGE ? 0.26 : 0.11;
        double dy = Mth.clamp(to.y, -most, most);
        double top = this.getY() + this.getBbHeight();
        if (dy > 0.0 && !water(level, new Vec3(this.getX(), top + dy, this.getZ()))) {
            dy = 0.0;
        }
        float pitch = (float) Mth.clamp(-Math.atan2(dy, Math.max(0.06, this.speed)) * Mth.RAD_TO_DEG, -35.0, 35.0);
        this.setXRot(Mth.approach(this.getXRot(), pitch, 3.0F));
        Vec3 f = Vec3.directionFromRotation(0.0F, yaw);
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

    // ------------------------------------------------------------------ client

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide()) {
            this.swimO = this.swim;
            this.bendO = this.bend;
            this.pitchO = this.pitch;
            this.dryO = this.dry;
            this.dry = Mth.clamp(this.dry + (!this.isInWater() && this.onGround() ? 0.25F : -0.25F), 0.0F, 1.0F);
            double dx = this.getX() - this.xo;
            double dz = this.getZ() - this.zo;
            this.swim += this.isDeadOrDying() ? 0.02F : 0.05F + (float) Math.sqrt(dx * dx + dz * dz) * 0.5F;
            float turn = Mth.wrapDegrees(this.getYRot() - this.lastYaw);
            this.lastYaw = this.getYRot();
            this.bend += (Mth.clamp(turn * 2.2F, -30.0F, 30.0F) - this.bend) * 0.2F;
            this.pitch += (this.getXRot() - this.pitch) * 0.25F;
        }
    }

    // ------------------------------------------------------------------ life and death

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (source.is(DamageTypes.IN_WALL) || source.is(DamageTypes.CRAMMING) || source.is(DamageTypes.FALL)) {
            return false;
        }
        boolean hurt = super.hurtServer(level, source, amount);
        if (hurt && source.getEntity() instanceof LivingEntity e && this.isAlive()) {
            if (this.wants(e)) {
                this.targetId = e.getUUID();
            }
            if (this.mode() != BITE && amount >= this.getMaxHealth() * 0.2F) {
                this.setMode(AWAY);
            }
        }
        return hurt;
    }

    @Override
    protected void tickDeath() {
        // belly up towards the surface, then gone
        this.deathTime++;
        if (this.level() instanceof ServerLevel level) {
            if (water(level, new Vec3(this.getX(), this.getY() + this.getBbHeight(), this.getZ()))) {
                this.setPos(this.getX(), this.getY() + 0.05, this.getZ());
            }
            if (this.deathTime >= 50 && !this.isRemoved()) {
                level.broadcastEntityEvent(this, (byte) 60);
                this.remove(RemovalReason.KILLED);
            }
        }
    }

    @Override
    protected @Nullable SoundEvent getHurtSound(DamageSource source) {
        return ModSounds.CREATURE_CUB;
    }

    @Override
    protected @Nullable SoundEvent getDeathSound() {
        return ModSounds.CREATURE_ROAR;
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return null;
    }

    @Override
    public float getVoicePitch() {
        return Mth.clamp(1.5F - this.length() * 0.08F, 0.7F, 1.5F);
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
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
        return distance < 160.0 * 160.0;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putInt("stage", this.stage());
        output.putInt("left", this.left);
        if (this.owner != null) {
            output.putString("owner", this.owner.toString());
        }
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.entityData.set(STAGE, input.getIntOr("stage", 1));
        this.left = input.getIntOr("left", -1);
        String o = input.getStringOr("owner", "");
        try {
            this.owner = o.isEmpty() ? null : UUID.fromString(o);
        } catch (IllegalArgumentException e) {
            this.owner = null;
        }
        this.entityData.set(HOSTILE, this.owner == null);
        this.body(false);
    }

    // ------------------------------------------------------------------ finding them, finding room for them

    public static List<Shark> ofOwner(ServerLevel level, UUID owner) {
        List<Shark> list = new ArrayList<>();
        for (Entity e : level.getAllEntities()) {
            if (e instanceof Shark s && owner.equals(s.owner)) {
                list.add(s);
            }
        }
        return list;
    }

    /** Up to {@code count} points of deep enough water between {@code min} and {@code max} blocks from here (inside the arena). */
    public static List<Vec3> placesAround(ServerLevel level, Vec3 at, int count, double min, double max) {
        List<Vec3> list = new ArrayList<>();
        ArenaData.Square sq = ArenaData.get(level.getServer()).square(level);
        for (int i = 0; i < 220 && list.size() < count; i++) {
            double a = level.getRandom().nextDouble() * Math.PI * 2.0;
            double r = min + level.getRandom().nextDouble() * (max - min);
            Vec3 p = new Vec3(at.x + Math.cos(a) * r, at.y + (level.getRandom().nextDouble() * 2.0 - 1.0) * 6.0, at.z + Math.sin(a) * r);
            if (sq != null && (p.x < sq.minX() + 1.6 || p.x > sq.minX() + ArenaData.SIZE - 1.6 || p.z < sq.minZ() + 1.6 || p.z > sq.minZ() + ArenaData.SIZE - 1.6)) {
                continue;
            }
            if (water(level, p) && water(level, p.add(0.0, 1.2, 0.0)) && Arena.clear(level, p, 1.0)
                    && list.stream().allMatch(o -> o.distanceToSqr(p) > 4.0)) {
                list.add(p);
            }
        }
        return list;
    }
}
