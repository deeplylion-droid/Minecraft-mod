package com.dolci.sweet;

import com.dolci.network.Net;
import com.dolci.npc.Customer;
import com.dolci.registry.ModSounds;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import javax.annotation.Nullable;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.behavior.EntityTracker;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The sweets at work, on the server. Players get hidden potion effects where vanilla already does the job
 * (jump boost, speed, levitation, nausea); villagers and customers are moved here, tick by tick. Every
 * client gets the start and the end, and draws the rest (shapes, poses, particles, the face) by itself.
 */
public final class Effects {
    /** A sweet working on someone: which, since when (game time), for how long, who gave it. */
    public record Active(Sweet sweet, long start, int duration, @Nullable UUID cause) {
        public int age(long now) {
            return (int) (now - start);
        }
    }

    /** What a moved mob remembers during the effect. */
    private static final class Mood {
        double baseY;
        double originX;
        double originZ;
        float runYaw;
        long lastJump;
        long seed;
    }

    private static final Map<UUID, Active> ACTIVE = new HashMap<>();
    private static final Map<UUID, Mood> MOODS = new HashMap<>();
    /** Until when (game time) someone does not take fall damage. */
    private static final Map<UUID, Long> SAFE_FALL = new HashMap<>();

    /** The client's effects, set by the client side. */
    public static Function<Entity, Active> clientLookup = e -> null;

    private Effects() {
    }

    /** The sweet working on an entity right now, on either side, or null. */
    public static @Nullable Active get(Entity entity) {
        if (entity.level().isClientSide) {
            return clientLookup.apply(entity);
        }
        return ACTIVE.get(entity.getUUID());
    }

    public static boolean is(Entity entity, Sweet sweet) {
        Active a = get(entity);
        return a != null && a.sweet() == sweet;
    }

    public static boolean any() {
        return !ACTIVE.isEmpty();
    }

    public static void start(LivingEntity entity, Sweet sweet, @Nullable Player cause) {
        if (!(entity.level() instanceof ServerLevel level)) {
            return;
        }
        long now = level.getGameTime();
        Active old = ACTIVE.remove(entity.getUUID());
        if (old != null) {
            finish(entity, old);
        }
        Active active = new Active(sweet, now, Sweet.DURATION, cause == null ? null : cause.getUUID());
        ACTIVE.put(entity.getUUID(), active);
        Mood mood = new Mood();
        mood.baseY = entity.getY();
        mood.originX = entity.getX();
        mood.originZ = entity.getZ();
        mood.runYaw = entity.getYRot();
        mood.seed = entity.getRandom().nextLong();
        MOODS.put(entity.getUUID(), mood);
        SAFE_FALL.put(entity.getUUID(), now + Sweet.DURATION + 240);
        Net.toTrackingAndSelf(entity, new Net.EffectSync(entity.getId(), sweet.ordinal(), now, Sweet.DURATION));

        switch (sweet) {
            case JUMP -> {
                hidden(entity, MobEffects.JUMP, Sweet.DURATION, 7);
                sound(entity, ModSounds.BOING.get(), 1.0F, 1.0F);
            }
            case RUN -> {
                hidden(entity, MobEffects.MOVEMENT_SPEED, Sweet.DURATION, 9);
                sound(entity, ModSounds.ZOOM.get(), 1.0F, 1.0F);
            }
            case BALLOON -> sound(entity, ModSounds.INFLATE.get(), 1.0F, 1.0F);
            case TINY -> {
                entity.refreshDimensions();
                sound(entity, ModSounds.SHRINK.get(), 1.0F, 1.0F);
                level.sendParticles(ParticleTypes.POOF, entity.getX(), entity.getY() + 0.5, entity.getZ(), 14, 0.3, 0.4, 0.3, 0.02);
            }
            case DANCE -> stopWalking(entity);
            case EXPIRED -> {
                if (entity instanceof Player) {
                    hidden(entity, MobEffects.CONFUSION, Sweet.DURATION + 40, 0);
                }
                sound(entity, ModSounds.STOMACH.get(), 1.0F, 1.0F);
            }
            case LOVE -> sound(entity, ModSounds.LOVE.get(), 1.0F, 1.0F);
            default -> {
            }
        }
        if (entity instanceof Customer customer) {
            customer.onEffectStart(sweet);
        }
    }

    /** Every tick, for every living entity on the server. */
    public static void tick(LivingEntity entity) {
        Active active = ACTIVE.get(entity.getUUID());
        if (active == null || !(entity.level() instanceof ServerLevel level)) {
            return;
        }
        long now = level.getGameTime();
        int age = active.age(now);
        if (age >= active.duration() || age < 0 || !entity.isAlive()) {
            end(entity);
            return;
        }
        Mood mood = MOODS.computeIfAbsent(entity.getUUID(), k -> new Mood());
        boolean player = entity instanceof Player;
        switch (active.sweet()) {
            case JUMP -> {
                if (!player) {
                    mobJump(entity, mood, now);
                }
            }
            case RUN -> {
                if (!player) {
                    mobRun(entity, mood, age);
                }
            }
            case BALLOON -> balloon(entity, mood, age, player);
            case FIRE -> {
                if (Sweet.fireBurst(age) && !Sweet.fireBurst(age - 1)) {
                    sound(entity, ModSounds.FIRE_BREATH.get(), 1.0F, 0.9F + entity.getRandom().nextFloat() * 0.2F);
                }
                if (!player && Sweet.fireBurst(age)) {
                    stopWalking(entity);
                }
            }
            case DANCE -> {
                if (!player) {
                    stopWalking(entity);
                    holdStill(entity);
                }
            }
            case EXPIRED -> {
                if (!player) {
                    stopWalking(entity);
                    holdStill(entity);
                }
                if (age == 60 || age == 140) {
                    sound(entity, ModSounds.BLEAH.get(), 1.0F, 1.0F);
                }
            }
            case LOVE -> {
                if (!player) {
                    follow(entity, active, level, age);
                }
            }
            default -> {
            }
        }
    }

    /** Ends the effect now (also used when the entity dies or goes away). */
    public static void end(LivingEntity entity) {
        Active active = ACTIVE.remove(entity.getUUID());
        MOODS.remove(entity.getUUID());
        if (active == null) {
            return;
        }
        finish(entity, active);
        Net.toTrackingAndSelf(entity, new Net.EffectSync(entity.getId(), -1, 0, 0));
        if (entity instanceof Customer customer) {
            customer.onEffectEnd(active.sweet());
        }
    }

    /** Tells a player who just started seeing an entity about the sweet working on it. */
    public static void syncTo(net.minecraft.server.level.ServerPlayer player, Entity entity) {
        Active a = ACTIVE.get(entity.getUUID());
        if (a != null) {
            Net.toPlayer(player, new Net.EffectSync(entity.getId(), a.sweet().ordinal(), a.start(), a.duration()));
        }
    }

    public static void clear() {
        ACTIVE.clear();
        MOODS.clear();
        SAFE_FALL.clear();
    }

    public static void forget(Entity entity) {
        ACTIVE.remove(entity.getUUID());
        MOODS.remove(entity.getUUID());
        SAFE_FALL.remove(entity.getUUID());
    }

    /** True while someone should not take fall damage (they flew, jumped or zipped around). */
    public static boolean safeFall(Entity entity) {
        Long until = SAFE_FALL.get(entity.getUUID());
        if (until == null) {
            return false;
        }
        if (entity.level().getGameTime() > until) {
            SAFE_FALL.remove(entity.getUUID());
            return false;
        }
        return true;
    }

    /** Cleans up what the effect changed: size, gravity, potions. */
    private static void finish(LivingEntity entity, Active active) {
        switch (active.sweet()) {
            case JUMP -> entity.removeEffect(MobEffects.JUMP);
            case RUN -> entity.removeEffect(MobEffects.MOVEMENT_SPEED);
            case BALLOON -> {
                entity.removeEffect(MobEffects.LEVITATION);
                entity.setNoGravity(false);
                hidden(entity, MobEffects.SLOW_FALLING, 160, 0);
            }
            case TINY -> {
                entity.refreshDimensions();
                sound(entity, ModSounds.GROW.get(), 1.0F, 1.0F);
                if (entity.level() instanceof ServerLevel level) {
                    level.sendParticles(ParticleTypes.POOF, entity.getX(), entity.getY() + 0.8, entity.getZ(), 14, 0.3, 0.5, 0.3, 0.02);
                }
                unstick(entity);
            }
            default -> {
            }
        }
    }

    /** A player who grows back inside a low gap is moved up to where they fit. */
    private static void unstick(LivingEntity entity) {
        if (!(entity instanceof Player)) {
            return;
        }
        AABB box = entity.getBoundingBox();
        if (entity.level().noCollision(entity, box)) {
            return;
        }
        for (int dy = 1; dy <= 3; dy++) {
            if (entity.level().noCollision(entity, box.move(0, dy, 0))) {
                entity.teleportTo(entity.getX(), Math.floor(entity.getY()) + dy, entity.getZ());
                return;
            }
        }
    }

    private static void mobJump(LivingEntity entity, Mood mood, long now) {
        stopWalking(entity);
        if (entity.onGround() && now - mood.lastJump > 6) {
            RandomSource random = entity.getRandom();
            Vec3 v = entity.getDeltaMovement();
            entity.setDeltaMovement(v.x * 0.2 + (random.nextDouble() - 0.5) * 0.2, 1.05, v.z * 0.2 + (random.nextDouble() - 0.5) * 0.2);
            entity.hasImpulse = true;
            mood.lastJump = now;
            sound(entity, ModSounds.BOING.get(), 0.9F, 0.9F + random.nextFloat() * 0.3F);
        }
    }

    private static void mobRun(LivingEntity entity, Mood mood, int age) {
        stopWalking(entity);
        RandomSource random = entity.getRandom();
        if (age % 14 == 0 || entity.horizontalCollision) {
            double dx = mood.originX - entity.getX();
            double dz = mood.originZ - entity.getZ();
            if (dx * dx + dz * dz > 100) {
                // too far from where it started: run back that way
                mood.runYaw = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0F + (random.nextFloat() - 0.5F) * 60.0F;
            } else if (entity.horizontalCollision) {
                mood.runYaw += 120.0F + random.nextFloat() * 120.0F;
            } else {
                mood.runYaw += (random.nextFloat() - 0.5F) * 200.0F;
            }
        }
        float rad = mood.runYaw * Mth.DEG_TO_RAD;
        double speed = 0.36;
        Vec3 v = entity.getDeltaMovement();
        double vy = v.y;
        if (entity.horizontalCollision && entity.onGround()) {
            vy = 0.42;
        }
        entity.setDeltaMovement(-Mth.sin(rad) * speed, vy, Mth.cos(rad) * speed);
        entity.setYRot(mood.runYaw);
        entity.yBodyRot = mood.runYaw;
        entity.yHeadRot = mood.runYaw;
    }

    private static void balloon(LivingEntity entity, Mood mood, int age, boolean player) {
        if (age < Sweet.BALLOON_UP) {
            if (!player) {
                stopWalking(entity);
            }
            return;
        }
        if (age < Sweet.BALLOON_ZIP) {
            if (player) {
                if (age == Sweet.BALLOON_UP) {
                    hidden(entity, MobEffects.LEVITATION, Sweet.BALLOON_ZIP - Sweet.BALLOON_UP, 0);
                }
                return;
            }
            stopWalking(entity);
            entity.setNoGravity(true);
            double target = mood.baseY + 6.5;
            double vy = entity.getY() < target ? 0.07 : 0.02 * Math.sin(age * 0.15);
            double phase = (mood.seed & 0xFF) / 40.0;
            entity.setDeltaMovement(0.02 * Math.sin(age * 0.05 + phase), vy, 0.02 * Math.cos(age * 0.043 + phase));
            entity.hasImpulse = true;
            return;
        }
        // the air goes out: it zips around
        if (age == Sweet.BALLOON_ZIP) {
            entity.removeEffect(MobEffects.LEVITATION);
            sound(entity, ModSounds.DEFLATE.get(), 1.2F, 1.0F);
        }
        if (!player) {
            entity.setNoGravity(true);
        }
        if ((age - Sweet.BALLOON_ZIP) % 4 == 0) {
            RandomSource random = entity.getRandom();
            float yaw = random.nextFloat() * Mth.TWO_PI;
            double up = 0.05 + random.nextDouble() * 0.3;
            entity.setDeltaMovement(Mth.sin(yaw) * 0.65, up, Mth.cos(yaw) * 0.65);
            entity.hasImpulse = true;
            entity.hurtMarked = true;
        }
    }

    private static void follow(LivingEntity entity, Active active, ServerLevel level, int age) {
        if (active.cause() == null || age % 10 != 0) {
            return;
        }
        Player beloved = level.getPlayerByUUID(active.cause());
        if (beloved == null || beloved.distanceToSqr(entity) > 32 * 32) {
            return;
        }
        if (entity instanceof Villager villager) {
            villager.getBrain().setMemory(MemoryModuleType.WALK_TARGET, new WalkTarget(beloved, 0.6F, 2));
            villager.getBrain().setMemory(MemoryModuleType.LOOK_TARGET, new EntityTracker(beloved, true));
        } else if (entity instanceof Mob mob) {
            if (mob.distanceToSqr(beloved) > 2.2 * 2.2) {
                mob.getNavigation().moveTo(beloved, 0.65);
            } else {
                mob.getNavigation().stop();
            }
            mob.getLookControl().setLookAt(beloved, 30.0F, 30.0F);
        }
    }

    /** Stops whatever walking the mob (or its brain) wanted to do. */
    public static void stopWalking(LivingEntity entity) {
        if (entity instanceof Villager villager) {
            villager.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
        }
        if (entity instanceof Mob mob) {
            mob.getNavigation().stop();
        }
    }

    private static void holdStill(LivingEntity entity) {
        Vec3 v = entity.getDeltaMovement();
        entity.setDeltaMovement(v.x * 0.3, v.y, v.z * 0.3);
    }

    /** A potion effect with no particles and no icon: the sweet is the show. */
    public static void hidden(LivingEntity entity, MobEffect effect, int ticks, int amplifier) {
        entity.addEffect(new MobEffectInstance(effect, ticks, amplifier, false, false, false));
    }

    public static void sound(Entity entity, SoundEvent sound, float volume, float pitch) {
        entity.level().playSound(null, entity.getX(), entity.getY(), entity.getZ(), sound, SoundSource.NEUTRAL, volume, pitch);
    }
}
