package com.naufraghi.entity;

import com.naufraghi.ModDamage;
import com.naufraghi.ModSounds;
import com.naufraghi.Naufraghi;
import com.naufraghi.server.ModRules;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * The anaconda: thirteen blocks of snake lying in wait in the shallows with only its eyes above the
 * water. It creeps up on whoever comes near the shore, strikes, coils around them (they can't move),
 * then swallows them whole: the body bulges, and inside you are digested unless the others hit it hard
 * enough to make it spit you out (or you cut your way out with a blade). It eats animals too.
 *
 * The entity is the head (where the neck starts); the body follows the head's path ({@link BodyTrail})
 * and can be hit everywhere through its {@link AnacondaPart}s. The server decides, the client draws.
 */
public class Anaconda extends PathfinderMob implements Enemy {
    public static final int LURK = 0;
    public static final int WANDER = 1;
    public static final int STALK = 2;
    public static final int STRIKE = 3;
    public static final int COIL = 4;
    public static final int SWALLOW = 5;
    public static final int DIGEST = 6;
    public static final int SPIT = 7;
    public static final int RETREAT = 8;

    /** Length of the body, blocks. */
    public static final double LENGTH = 13.5;
    public static final int PARTS = 14;
    public static final int COIL_TICKS = 60;
    public static final int SWALLOW_TICKS = 40;
    /** From this tick of the swallow on, the prey is inside. */
    public static final int SWALLOWED_AT = 30;
    public static final int SPIT_TICKS = 24;
    public static final int SPIT_AT = 10;
    /** The head is drawn this high above the entity's feet (its middle). */
    public static final double AXIS = 4.5 / 16.0;
    /** From the neck to the tip of the snout. */
    public static final double SNOUT = 21.0 / 16.0;
    /** Squeezing: damage every second while coiled. */
    public static final float SQUEEZE = 2.0F;

    public static final List<Anaconda> SERVER = new CopyOnWriteArrayList<>();
    public static final List<Anaconda> CLIENT = new CopyOnWriteArrayList<>();

    private static final EntityDataAccessor<Integer> MODE = SynchedEntityData.defineId(Anaconda.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> MODE_TIME = SynchedEntityData.defineId(Anaconda.class, EntityDataSerializers.INT);
    /** What is inside: 0 nothing, 1 small (a crab), 2 medium (a pig), 3 big (a player). */
    private static final EntityDataAccessor<Integer> PREY = SynchedEntityData.defineId(Anaconda.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> PREY_TIME = SynchedEntityData.defineId(Anaconda.class, EntityDataSerializers.INT);
    private static final Identifier HELD = Naufraghi.id("anaconda_coil");

    public final BodyTrail trail = new BodyTrail(LENGTH);
    public final AnacondaPart[] parts = new AnacondaPart[PARTS];
    private boolean registered;

    // ---- server
    private @Nullable UUID targetId;
    private int modeTicks;
    private Vec3 home = Vec3.ZERO;
    private Vec3 holdAt = Vec3.ZERO;
    private float coilAngle;
    private float rescue;
    private float recentHurt;
    private int huntCooldown = 200;
    private int strikeCooldown;
    private int digestClock;
    private int preyGone = -1;

    // ---- client (animation)
    public float tongue;
    public float tongueO;
    public int tongueFlick;
    public long struggleAt = -1000;

    public Anaconda(EntityType<? extends Anaconda> type, Level level) {
        super(type, level);
        this.xpReward = 30;
        for (int i = 0; i < PARTS; i++) {
            this.parts[i] = new AnacondaPart(this, i, 0.9F);
        }
        if (!level.isClientSide()) {
            // the pieces get the ids right after the anaconda's (the client numbers them the same way)
            this.setId(this.getId());
        }
    }

    @Override
    public void setId(int id) {
        super.setId(id);
        if (this.parts[PARTS - 1] != null) {
            for (int i = 0; i < PARTS; i++) {
                this.parts[i].setId(id + i + 1);
            }
        }
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 80.0)
                .add(Attributes.ATTACK_DAMAGE, SQUEEZE)
                .add(Attributes.MOVEMENT_SPEED, 0.25)
                .add(Attributes.ARMOR, 4.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.STEP_HEIGHT, 1.0)
                .add(Attributes.FOLLOW_RANGE, 32.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(MODE, LURK);
        builder.define(MODE_TIME, 0);
        builder.define(PREY, 0);
        builder.define(PREY_TIME, 0);
    }

    public int mode() {
        return this.entityData.get(MODE);
    }

    /** Ticks since the current behaviour started (with the partial tick, for drawing). */
    public float modeAge(float partial) {
        return (int) this.level().getGameTime() - this.entityData.get(MODE_TIME) + partial;
    }

    public int preySize() {
        return this.entityData.get(PREY);
    }

    /** Ticks since the prey went in. */
    public float preyAge(float partial) {
        return (int) this.level().getGameTime() - this.entityData.get(PREY_TIME) + partial;
    }

    /** Where along the body the prey is (blocks from the neck): it slides down after the swallow. */
    public double bulgeAt(float partial) {
        float t = this.preyAge(partial);
        return Mth.lerp(Mth.clamp(t / 90.0F, 0.0F, 1.0F), 0.9, 4.6);
    }

    private void setMode(int m) {
        if (this.mode() != m) {
            this.entityData.set(MODE, m);
            this.entityData.set(MODE_TIME, (int) this.level().getGameTime());
            this.modeTicks = 0;
        }
    }

    /** The prey being held, swallowed or digested (a passenger once swallowed). */
    public @Nullable LivingEntity prey() {
        Entity p = this.getFirstPassenger();
        if (p instanceof LivingEntity l) {
            return l;
        }
        if (this.targetId != null && this.level() instanceof ServerLevel sl && (this.mode() == COIL || this.mode() == STRIKE)) {
            Entity e = sl.getEntity(this.targetId);
            return e instanceof LivingEntity l ? l : null;
        }
        return null;
    }

    public static boolean holding(Entity e) {
        return e.getVehicle() instanceof Anaconda;
    }

    // ------------------------------------------------------------------------------------------ tick

    @Override
    public void tick() {
        super.tick();
        List<Anaconda> list = this.level().isClientSide() ? CLIENT : SERVER;
        if (!this.registered) {
            list.add(this);
            this.registered = true;
        }
        if (this.trail.empty()) {
            this.trail.resetCoiled(this.position(), this.getYRot());
        }
        this.trail.push(this.position(), this.getYRot());
        // after swallowing, the coils loosen into a lazy S behind the head
        float age = this.modeAge(0.0F);
        if (this.mode() == SWALLOW && age >= SWALLOWED_AT || this.mode() == DIGEST && age < 50) {
            this.trail.relax(this.position(), this.getYRot(), 0.07);
        }
        this.placeParts(1.0F);
        if (this.level().isClientSide()) {
            this.clientTick();
        }
    }

    /** The hittable pieces along the body. */
    private void placeParts(float partial) {
        Vec3 head = this.position();
        int size = this.preySize();
        double bulge = size > 0 ? this.bulgeAt(partial) : -10.0;
        for (int i = 0; i < PARTS; i++) {
            AnacondaPart part = this.parts[i];
            double s = (i + 0.5) * LENGTH / PARTS;
            double r = BodyTrail.radius(s, LENGTH) * (1.0 + bulgeFactor(size) * Math.exp(-Math.pow((s - bulge) / 0.9, 2)));
            Vec3 p = this.trail.at(head, s);
            part.resize((float) Math.max(0.5, r * 2.0 + 0.15));
            part.xo = part.getX();
            part.yo = part.getY();
            part.zo = part.getZ();
            part.xOld = part.getX();
            part.yOld = part.getY();
            part.zOld = part.getZ();
            part.setPos(p.x, p.y + Math.max(0.0, r - part.getBbHeight() / 2.0), p.z);
        }
    }

    public static double bulgeFactor(int size) {
        return switch (size) {
            case 1 -> 0.35;
            case 2 -> 0.7;
            case 3 -> 1.0;
            default -> 0.0;
        };
    }

    private void clientTick() {
        this.tongueO = this.tongue;
        if (this.tongueFlick > 0) {
            this.tongueFlick--;
            this.tongue = Mth.sin((12 - this.tongueFlick) / 12.0F * Mth.PI);
        } else {
            this.tongue = 0.0F;
            if (this.random.nextInt(this.mode() == STALK ? 25 : 70) == 0 && this.mode() != SWALLOW && this.mode() != SPIT) {
                this.tongueFlick = 12;
            }
        }
        if (this.mode() == DIGEST && this.preySize() > 0 && this.tickCount % 3 == 0) {
            Vec3 b = this.trail.at(this.position(), this.bulgeAt(0.0F));
            if (this.isInWater()) {
                this.level().addParticle(ParticleTypes.BUBBLE, b.x, b.y + 0.4, b.z, 0, 0.05, 0);
            }
        }
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (id == 61) {
            this.struggleAt = this.tickCount;
        } else {
            super.handleEntityEvent(id);
        }
    }

    @Override
    public void remove(Entity.RemovalReason reason) {
        super.remove(reason);
        SERVER.remove(this);
        CLIENT.remove(this);
        this.releaseHeld();
    }

    @Override
    public void onClientRemoval() {
        super.onClientRemoval();
        CLIENT.remove(this);
    }

    // ------------------------------------------------------------------------------------------ brain

    @Override
    protected void registerGoals() {
        // everything is in customServerAiStep
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        this.modeTicks++;
        if (this.huntCooldown > 0) {
            this.huntCooldown--;
        }
        if (this.strikeCooldown > 0) {
            this.strikeCooldown--;
        }
        this.recentHurt = Math.max(0.0F, this.recentHurt - 0.05F);
        if (this.home == Vec3.ZERO) {
            this.home = this.position();
        }
        if (this.preyGone > 0 && --this.preyGone == 0) {
            this.entityData.set(PREY, 0);
        }
        switch (this.mode()) {
            case LURK -> this.lurk(level);
            case WANDER -> this.wander(level);
            case STALK -> this.stalk(level);
            case STRIKE -> this.strike(level);
            case COIL -> this.coil(level);
            case SWALLOW -> this.swallow(level);
            case DIGEST -> this.digest(level);
            case SPIT -> this.spit(level);
            case RETREAT -> this.retreat(level);
            default -> this.setMode(LURK);
        }
        // sounds now and then
        if (this.tickCount % 140 == 0 && this.random.nextInt(3) == 0 && this.mode() <= STALK) {
            this.playSound(ModSounds.ANACONDA_HISS, 0.8F, 0.85F + this.random.nextFloat() * 0.2F);
        }
    }

    /** Still in the shallows, only the eyes above the water; now and then it moves along the shore. */
    private void lurk(ServerLevel level) {
        this.slither(level, this.home, 0.0, false);
        if (this.modeTicks % 10 == 0) {
            LivingEntity t = this.findPrey(level);
            if (t != null) {
                this.targetId = t.getUUID();
                this.setMode(STALK);
                return;
            }
        }
        if (this.modeTicks > 400 + this.random.nextInt(400)) {
            Vec3 spot = this.findShore(level, this.position(), 16);
            if (spot != null) {
                this.home = spot;
                this.setMode(WANDER);
            } else {
                this.modeTicks = 0;
            }
        }
    }

    private void wander(ServerLevel level) {
        this.slither(level, this.home, 0.09, true);
        if (this.modeTicks % 10 == 0) {
            LivingEntity t = this.findPrey(level);
            if (t != null) {
                this.targetId = t.getUUID();
                this.setMode(STALK);
                return;
            }
        }
        if (this.horizontalDistanceTo(this.home) < 1.2 || this.modeTicks > 600) {
            this.setMode(LURK);
        }
    }

    /** Creeping closer, low and slow, the tongue flicking. */
    private void stalk(ServerLevel level) {
        LivingEntity t = this.target(level);
        if (t == null || this.distanceTo(t) > 22.0 || this.modeTicks > 500) {
            this.targetId = null;
            this.setMode(LURK);
            return;
        }
        this.slither(level, t.position(), this.distanceTo(t) > 9.0 ? 0.13 : 0.08, true);
        if (this.distanceTo(t) < 4.2 && this.strikeCooldown == 0 && this.hasLineOfSight(t)) {
            this.setMode(STRIKE);
            this.playSound(ModSounds.ANACONDA_STRIKE, 1.2F, 1.0F);
        }
    }

    /** The lunge: very fast, straight at the prey's chest. */
    private void strike(ServerLevel level) {
        LivingEntity t = this.target(level);
        if (t == null) {
            this.setMode(LURK);
            return;
        }
        Vec3 aim = t.position().add(0, t.getBbHeight() * 0.45 - AXIS, 0);
        Vec3 to = aim.subtract(this.position());
        double d = to.length();
        float yaw = (float) (Mth.atan2(to.z, to.x) * Mth.RAD_TO_DEG) - 90.0F;
        this.setYRot(yaw);
        this.yBodyRot = yaw;
        this.yHeadRot = yaw;
        this.setXRot((float) (-Math.atan2(to.y, Math.sqrt(to.x * to.x + to.z * to.z)) * Mth.RAD_TO_DEG));
        double sp = Math.min(0.62, d);
        Vec3 v = d > 1.0E-4 ? to.scale(sp / d) : Vec3.ZERO;
        this.setDeltaMovement(v);
        if (d < 1.3) {
            this.grab(level, t);
        } else if (this.modeTicks > 14) {
            // missed
            this.strikeCooldown = 50;
            this.setMode(STALK);
        }
    }

    private void grab(ServerLevel level, LivingEntity t) {
        this.holdAt = t.position();
        this.coilAngle = (float) Math.atan2(this.getZ() - t.getZ(), this.getX() - t.getX());
        this.rescue = 0.0F;
        this.setMode(COIL);
        hold(t, true);
        this.playSound(ModSounds.ANACONDA_SQUEEZE, 1.2F, 1.0F);
        if (t instanceof ServerPlayer sp) {
            sp.sendOverlayMessage(Component.translatable("naufraghi.anaconda.grabbed").withStyle(ChatFormatting.RED));
        }
    }

    /** The prey can't walk or jump while the coils hold it. */
    private static void hold(LivingEntity t, boolean on) {
        AttributeInstance speed = t.getAttribute(Attributes.MOVEMENT_SPEED);
        AttributeInstance jump = t.getAttribute(Attributes.JUMP_STRENGTH);
        for (AttributeInstance a : new AttributeInstance[]{speed, jump}) {
            if (a == null) {
                continue;
            }
            a.removeModifier(HELD);
            if (on) {
                a.addTransientModifier(new AttributeModifier(HELD, -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            }
        }
    }

    /** Wrapped around the prey: the head goes round and up, the body follows into a coil; it squeezes. */
    private void coil(ServerLevel level) {
        LivingEntity t = this.target(level);
        if (t == null || !t.isAlive()) {
            this.setMode(RETREAT);
            return;
        }
        if (t.position().distanceTo(this.holdAt) > 0.4) {
            if (t instanceof ServerPlayer sp) {
                sp.teleportTo(this.holdAt.x, this.holdAt.y, this.holdAt.z);
            } else {
                t.setPos(this.holdAt);
            }
        }
        t.setDeltaMovement(Vec3.ZERO);
        // one and a half loops, from the ankles up to the chest
        this.coilAngle += 0.157F;
        double r = t.getBbWidth() / 2.0 + 0.55;
        double h = 0.12 + Math.min(1.0, this.modeTicks / (double) COIL_TICKS) * (t.getBbHeight() * 0.62 - 0.12);
        Vec3 next = new Vec3(this.holdAt.x + Math.cos(this.coilAngle) * r, this.holdAt.y + h, this.holdAt.z + Math.sin(this.coilAngle) * r);
        Vec3 move = next.subtract(this.position());
        this.setDeltaMovement(move);
        float yaw = (float) (this.coilAngle * Mth.RAD_TO_DEG);
        this.setYRot(yaw);
        this.yBodyRot = yaw;
        this.yHeadRot = yaw;
        this.setXRot(-12.0F);
        if (this.modeTicks % 20 == 10) {
            t.hurtServer(level, this.damageSources().source(ModDamage.CONSTRICTED, this), SQUEEZE);
            this.playSound(ModSounds.ANACONDA_SQUEEZE, 0.9F, 0.9F + this.random.nextFloat() * 0.2F);
            // the squeeze on the victim's screen: red and shaking
            if (t instanceof ServerPlayer sp && net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.canSend(sp, com.naufraghi.net.Net.SharkBite.TYPE)) {
                net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(sp, new com.naufraghi.net.Net.SharkBite(this.getId()));
            }
        }
        if (this.rescue >= this.rescueNeeded(level)) {
            this.letGo(level, t);
            return;
        }
        if (this.modeTicks >= COIL_TICKS && t.isAlive()) {
            hold(t, false);
            if (!t.startRiding(this, true, false)) {
                this.letGo(level, t);
                return;
            }
            // face the prey, the jaws at its chest
            Vec3 c = this.holdAt;
            Vec3 away = new Vec3(this.getX() - c.x, 0, this.getZ() - c.z);
            if (away.lengthSqr() < 1.0E-4) {
                away = new Vec3(1, 0, 0);
            }
            away = away.normalize();
            double back = SNOUT + 0.9;
            this.setPos(c.x + away.x * back, c.y + t.getBbHeight() * 0.45 - AXIS, c.z + away.z * back);
            float face = (float) (Mth.atan2(-away.z, -away.x) * Mth.RAD_TO_DEG) - 90.0F;
            this.setYRot(face);
            this.yBodyRot = face;
            this.yHeadRot = face;
            this.setMode(SWALLOW);
            this.entityData.set(PREY, preyClass(t));
            this.entityData.set(PREY_TIME, (int) level.getGameTime() + SWALLOWED_AT);
            this.preyGone = -1;
            if (t instanceof ServerPlayer sp) {
                sp.sendOverlayMessage(Component.translatable("naufraghi.anaconda.swallowed").withStyle(ChatFormatting.DARK_RED));
            }
        }
    }

    private static int preyClass(LivingEntity t) {
        double v = t.getBbWidth() * t.getBbWidth() * t.getBbHeight();
        return t instanceof Player || v > 0.5 ? 3 : v > 0.2 ? 2 : 1;
    }

    /** Head up, jaws wide, the prey goes in head first. */
    private void swallow(ServerLevel level) {
        LivingEntity t = this.prey();
        if (t == null || !t.isAlive()) {
            this.setMode(RETREAT);
            return;
        }
        // backs off slowly while gulping
        Vec3 back = Vec3.directionFromRotation(0.0F, this.getYRot()).scale(-0.03);
        this.setDeltaMovement(back.x, this.isInWater() ? 0.0 : this.getDeltaMovement().y - 0.08, back.z);
        this.setXRot(-8.0F);
        if (this.modeTicks == 6 || this.modeTicks == 22) {
            this.playSound(ModSounds.ANACONDA_GULP, 1.3F, 0.9F + this.random.nextFloat() * 0.2F);
        }
        if (this.rescue >= this.rescueNeeded(level)) {
            this.setMode(SPIT);
            return;
        }
        if (this.modeTicks >= SWALLOW_TICKS) {
            this.digestClock = 0;
            this.setMode(DIGEST);
        }
    }

    /** Inside: the prey is digested a little at a time; the snake goes back to the water. */
    private void digest(ServerLevel level) {
        LivingEntity t = this.prey();
        if (t == null || !t.isAlive()) {
            // eaten (or gone): the lump stays for a while
            if (this.preyGone < 0) {
                this.preyGone = 900;
                this.huntCooldown = 2400;
            }
            this.slither(level, this.home, 0.04, true);
            if (this.modeTicks > 200) {
                this.setMode(LURK);
            }
            return;
        }
        this.slither(level, this.home, 0.05, true);
        this.digestClock++;
        if (t instanceof Player) {
            int seconds = Math.max(5, level.getGameRules().get(ModRules.ANACONDA_DIGEST_SECONDS));
            // the whole health bar in that many seconds
            int every = Math.max(4, Math.round(seconds * 20.0F / Math.max(1.0F, t.getMaxHealth())));
            if (this.digestClock % every == 0) {
                t.hurtServer(level, this.damageSources().source(ModDamage.DIGESTED, this), 1.0F);
            }
            if (this.digestClock % 60 == 1) {
                this.playSound(ModSounds.ANACONDA_DIGEST, 1.0F, 0.9F + this.random.nextFloat() * 0.2F);
            }
        } else if (this.digestClock > 140) {
            // an animal: gone for good
            t.stopRiding();
            t.discard();
        }
        if (this.rescue >= this.rescueNeeded(level)) {
            this.setMode(SPIT);
        }
    }

    /** Hurt enough: it rears up and spits the prey out. */
    private void spit(ServerLevel level) {
        this.setDeltaMovement(0.0, this.isInWater() ? 0.0 : this.getDeltaMovement().y - 0.08, 0.0);
        this.setXRot(-25.0F);
        if (this.modeTicks == SPIT_AT) {
            LivingEntity t = this.prey();
            this.releaseHeld();
            if (t != null) {
                Vec3 f = Vec3.directionFromRotation(-15.0F, this.getYRot());
                Vec3 mouth = this.position().add(f.scale(SNOUT + 0.6)).add(0, 0.3, 0);
                if (t instanceof ServerPlayer sp) {
                    sp.teleportTo(mouth.x, mouth.y, mouth.z);
                } else {
                    t.setPos(mouth);
                }
                t.setDeltaMovement(f.x * 0.6, 0.4, f.z * 0.6);
                t.needsSync = true;
                t.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 200, 0));
                t.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 1));
                level.sendParticles(ParticleTypes.ITEM_SLIME, mouth.x, mouth.y + 0.5, mouth.z, 30, 0.4, 0.5, 0.4, 0.1);
                if (t instanceof ServerPlayer sp) {
                    sp.sendOverlayMessage(Component.translatable("naufraghi.anaconda.free").withStyle(ChatFormatting.GREEN));
                }
            }
            this.entityData.set(PREY, 0);
            this.playSound(ModSounds.ANACONDA_SPIT, 1.4F, 1.0F);
        }
        if (this.modeTicks >= SPIT_TICKS) {
            this.huntCooldown = 1800;
            this.setMode(RETREAT);
        }
    }

    /** Away from people, into deeper water, for half a minute. */
    private void retreat(ServerLevel level) {
        Player near = level.getNearestPlayer(this, 24.0);
        Vec3 goal = this.home;
        if (near != null) {
            Vec3 away = this.position().subtract(near.position());
            away = new Vec3(away.x, 0, away.z);
            if (away.lengthSqr() < 1.0E-4) {
                away = new Vec3(1, 0, 0);
            }
            goal = this.position().add(away.normalize().scale(8.0));
        }
        this.slither(level, goal, 0.16, true);
        if (this.modeTicks > 600) {
            Vec3 spot = this.findShore(level, this.position(), 20);
            if (spot != null) {
                this.home = spot;
            }
            this.setMode(LURK);
        }
    }

    private void letGo(ServerLevel level, LivingEntity t) {
        hold(t, false);
        this.huntCooldown = 1800;
        this.setMode(RETREAT);
        this.playSound(ModSounds.ANACONDA_HURT, 1.2F, 0.8F);
        if (t instanceof ServerPlayer sp) {
            sp.sendOverlayMessage(Component.translatable("naufraghi.anaconda.free").withStyle(ChatFormatting.GREEN));
        }
    }

    /** Lets go of whatever it is holding or carrying (it died, it was removed). */
    private void releaseHeld() {
        if (this.level() instanceof ServerLevel && this.targetId != null && this.level() instanceof ServerLevel sl) {
            Entity e = sl.getEntity(this.targetId);
            if (e instanceof LivingEntity l) {
                hold(l, false);
            }
        }
        this.ejectPassengers();
    }

    private float rescueNeeded(ServerLevel level) {
        return Math.max(1, level.getGameRules().get(ModRules.ANACONDA_RESCUE_DAMAGE));
    }

    // ------------------------------------------------------------------------------------------ targets

    private @Nullable LivingEntity target(ServerLevel level) {
        if (this.targetId == null) {
            return null;
        }
        Entity e = level.getEntity(this.targetId);
        if (!(e instanceof LivingEntity l) || !l.isAlive() || e instanceof Player p && (p.isCreative() || p.isSpectator())) {
            return null;
        }
        return l;
    }

    /** Who is worth hunting: a player near the water, else (now and then) an animal. */
    private @Nullable LivingEntity findPrey(ServerLevel level) {
        if (this.huntCooldown > 0 || !level.getGameRules().get(ModRules.ANACONDAS)) {
            return null;
        }
        LivingEntity best = null;
        double bestD = 15.0 * 15.0;
        for (ServerPlayer p : level.players()) {
            if (p.isCreative() || p.isSpectator() || !p.isAlive() || holding(p)) {
                continue;
            }
            double d = p.distanceToSqr(this);
            if (d < bestD && nearWater(level, p.blockPosition()) && this.hasLineOfSight(p)) {
                bestD = d;
                best = p;
            }
        }
        if (best != null || this.random.nextInt(20) != 0) {
            return best;
        }
        AABB box = this.getBoundingBox().inflate(12.0, 4.0, 12.0);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box, e -> (e instanceof Animal a && !a.isBaby() || e instanceof Crab)
                && e.getBbWidth() < 1.5 && !holding(e))) {
            double d = e.distanceToSqr(this);
            if (d < bestD) {
                bestD = d;
                best = e;
            }
        }
        return best;
    }

    private static boolean nearWater(ServerLevel level, BlockPos pos) {
        for (BlockPos p : BlockPos.betweenClosed(pos.offset(-3, -2, -3), pos.offset(3, 1, 3))) {
            if (level.getFluidState(p).is(FluidTags.WATER)) {
                return true;
            }
        }
        return false;
    }

    /** A spot in shallow water next to land within {@code range} blocks (or null). */
    public @Nullable Vec3 findShore(ServerLevel level, Vec3 around, int range) {
        for (int i = 0; i < 24; i++) {
            int x = Mth.floor(around.x) + this.random.nextInt(range * 2 + 1) - range;
            int z = Mth.floor(around.z) + this.random.nextInt(range * 2 + 1) - range;
            BlockPos top = level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, new BlockPos(x, 0, z)).below();
            if (shore(level, top)) {
                return Vec3.atBottomCenterOf(top).add(0, 0.55, 0);
            }
        }
        return null;
    }

    /** Water at the surface, one to three blocks deep, with sand or earth within three blocks. */
    public static boolean shore(ServerLevel level, BlockPos top) {
        if (!level.getFluidState(top).is(FluidTags.WATER) || !level.getBlockState(top.above()).isAir()) {
            return false;
        }
        int depth = 0;
        while (depth < 4 && level.getFluidState(top.below(depth + 1)).is(FluidTags.WATER)) {
            depth++;
        }
        if (depth >= 3) {
            return false;
        }
        for (BlockPos p : BlockPos.betweenClosed(top.offset(-3, 0, -3), top.offset(3, 1, 3))) {
            BlockState s = level.getBlockState(p);
            if (s.is(BlockTags.SAND) || s.is(BlockTags.DIRT)) {
                return true;
            }
        }
        return false;
    }

    // ------------------------------------------------------------------------------------------ moving

    /**
     * Towards a goal, the head swaying from side to side (the body makes the S curves from the head's
     * path). In water it keeps its eyes at the surface; on land it crawls on the ground.
     */
    private void slither(ServerLevel level, Vec3 goal, double speed, boolean sway) {
        Vec3 to = new Vec3(goal.x - this.getX(), 0, goal.z - this.getZ());
        float yaw = this.getYRot();
        if (to.lengthSqr() > 0.09 && speed > 0.0) {
            float want = (float) (Mth.atan2(to.z, to.x) * Mth.RAD_TO_DEG) - 90.0F;
            if (sway) {
                want += Mth.sin(this.tickCount * 0.18F) * 35.0F;
            }
            yaw = Mth.approachDegrees(yaw, want, 7.0F);
        }
        this.setYRot(yaw);
        this.yBodyRot = yaw;
        this.yHeadRot = yaw;
        double sp = to.lengthSqr() > 0.09 ? speed : 0.0;
        Vec3 f = Vec3.directionFromRotation(0.0F, yaw).scale(sp);
        double vy;
        if (this.isInWater()) {
            double surface = this.surface(level);
            double want = Double.isNaN(surface) ? this.getY() : surface - 0.36;
            vy = Mth.clamp(want - this.getY(), -0.08, 0.08);
            this.setXRot(Mth.approach(this.getXRot(), 0.0F, 3.0F));
        } else {
            vy = this.getDeltaMovement().y - 0.08;
            if (this.onGround()) {
                vy = Math.max(vy, -0.08);
            }
            this.setXRot(Mth.approach(this.getXRot(), 0.0F, 3.0F));
        }
        this.setDeltaMovement(f.x, Math.max(-0.6, vy), f.z);
    }

    /** The water surface above the entity, or NaN. */
    private double surface(ServerLevel level) {
        BlockPos p = this.blockPosition();
        for (int i = 0; i < 6; i++) {
            BlockPos q = p.above(i);
            if (!level.getFluidState(q).is(FluidTags.WATER)) {
                return i == 0 ? Double.NaN : q.getY();
            }
        }
        return Double.NaN;
    }

    private double horizontalDistanceTo(Vec3 v) {
        double dx = v.x - this.getX();
        double dz = v.z - this.getZ();
        return Math.sqrt(dx * dx + dz * dz);
    }

    @Override
    public void travel(Vec3 input) {
        if (this.isDeadOrDying()) {
            super.travel(input);
            return;
        }
        if (this.level().isClientSide()) {
            return;
        }
        if (this.mode() == COIL) {
            // the coil goes round the prey through anything
            this.setPos(this.position().add(this.getDeltaMovement()));
        } else {
            this.move(MoverType.SELF, this.getDeltaMovement());
        }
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
    public boolean canBreatheUnderwater() {
        return true;
    }

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return this.getPassengers().isEmpty() && (this.mode() == COIL || this.mode() == SWALLOW);
    }

    @Override
    public @Nullable LivingEntity getControllingPassenger() {
        return null;
    }

    @Override
    protected void positionRider(Entity passenger, Entity.MoveFunction move) {
        Vec3 f = Vec3.directionFromRotation(this.getXRot(), this.getYRot());
        Vec3 mouth = this.position().add(0, AXIS, 0).add(f.scale(SNOUT));
        float age = this.modeAge(0.0F);
        if (this.mode() == SWALLOW && age < SWALLOWED_AT) {
            // lying along the snake's axis, head first into the mouth
            double k = Mth.clamp(age / SWALLOWED_AT, 0.0, 1.0);
            double half = passenger.getBbHeight() / 2.0;
            Vec3 centre = mouth.add(f.scale(half - (half * 2.0 + 0.6) * k));
            move.accept(passenger, centre.x, centre.y - half, centre.z);
            return;
        }
        // inside, where the lump is
        Vec3 b = this.trail.at(this.position(), this.preySize() > 0 ? this.bulgeAt(0.0F) : 1.0);
        move.accept(passenger, b.x, b.y + 0.3 - passenger.getEyeHeight(), b.z);
        if (passenger instanceof LivingEntity l) {
            l.setAirSupply(l.getMaxAirSupply());
        }
    }

    // ------------------------------------------------------------------------------------------ damage

    /** A blow on a piece of the body. */
    public boolean hurtFromPart(ServerLevel level, AnacondaPart part, DamageSource source, float damage) {
        return this.hurtServer(level, source, damage);
    }

    @Override
    public boolean isInWall() {
        // it coils round its prey and lies half in the sand: it never suffocates
        return false;
    }

    @Override
    public boolean causeFallDamage(double fallDistance, float damageModifier, DamageSource damageSource) {
        return false;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        Entity by = source.getEntity();
        Entity prey = this.prey();
        if (by != null && by == prey && !source.is(ModDamage.STRUGGLE)) {
            return false;
        }
        if (source.is(net.minecraft.world.damagesource.DamageTypes.IN_WALL) || source.is(net.minecraft.world.damagesource.DamageTypes.CRAMMING)
                || source.is(net.minecraft.world.damagesource.DamageTypes.DROWN)) {
            return false;
        }
        boolean hurt = super.hurtServer(level, source, damage);
        if (!hurt) {
            return false;
        }
        int m = this.mode();
        if ((m == COIL || m == SWALLOW || m == DIGEST) && by != null) {
            // only blows count to make it let go
            this.rescue += damage;
        } else {
            this.recentHurt += damage;
            if (by instanceof LivingEntity l && !(l instanceof Player p && (p.isCreative() || p.isSpectator())) && m != SPIT && m != RETREAT) {
                // it fights back
                this.targetId = l.getUUID();
                this.huntCooldown = 0;
                if (m != STRIKE) {
                    this.setMode(STALK);
                }
            }
            if (this.recentHurt > 16.0F || this.getHealth() < this.getMaxHealth() * 0.3F) {
                this.recentHurt = 0.0F;
                this.setMode(RETREAT);
            }
        }
        return true;
    }

    /** The swallowed player fights from inside (left click): a blade cuts, bare hands barely do. */
    public void struggle(ServerPlayer p) {
        if (this.getFirstPassenger() != p || this.mode() != DIGEST && this.mode() != SWALLOW) {
            return;
        }
        ServerLevel level = p.level();
        float dmg = (float) p.getAttributeValue(Attributes.ATTACK_DAMAGE) * 0.3F;
        this.hurtServer(level, this.damageSources().source(ModDamage.STRUGGLE, p), dmg);
        level.broadcastEntityEvent(this, (byte) 61);
        this.playSound(ModSounds.ANACONDA_HURT, 0.6F, 1.3F);
    }

    @Override
    public void die(DamageSource source) {
        this.releaseHeld();
        super.die(source);
        if (this.level() instanceof ServerLevel sl) {
            com.naufraghi.raft.AnacondaSpawner.died(sl);
        }
    }

    @Override
    protected @Nullable SoundEvent getHurtSound(DamageSource source) {
        return ModSounds.ANACONDA_HURT;
    }

    @Override
    protected @Nullable SoundEvent getDeathSound() {
        return ModSounds.ANACONDA_DEATH;
    }

    @Override
    protected float getSoundVolume() {
        return 1.3F;
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return this.getPassengers().isEmpty() && distance > 128 * 128;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 128 * 128;
    }

    // ------------------------------------------------------------------------------------------ save

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putDouble("HomeX", this.home.x);
        output.putDouble("HomeY", this.home.y);
        output.putDouble("HomeZ", this.home.z);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.home = new Vec3(input.getDoubleOr("HomeX", this.getX()), input.getDoubleOr("HomeY", this.getY()), input.getDoubleOr("HomeZ", this.getZ()));
    }

    // ------------------------------------------------------------------------------------------ commands

    /** For /naufraghi anaconda inghiotti: grab this one now. */
    public void forceGrab(ServerLevel level, LivingEntity t) {
        this.targetId = t.getUUID();
        this.huntCooldown = 0;
        this.setPos(t.getX() + 1.0, t.getY(), t.getZ());
        this.trail.reset(this.position(), this.getYRot());
        this.grab(level, t);
    }

    public static boolean isAlive(@Nullable Entity e) {
        return e != null && e.isAlive();
    }
}
