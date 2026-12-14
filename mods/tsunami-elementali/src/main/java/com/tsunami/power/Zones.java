package com.tsunami.power;

import com.tsunami.ModDamage;
import com.tsunami.ModSounds;
import com.tsunami.element.Element;
import com.tsunami.entity.ElementBolt;
import com.tsunami.entity.Elemental;
import com.tsunami.entity.Turret;
import com.tsunami.util.Fx;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Areas that act for a while: ice spikes and roots that come out of the ground after a warning, rings of
 * fire that grow, shockwaves, poison clouds, black holes, eruptions. The bosses use them against the
 * players and the players' powers against the monsters. The server hurts; the clients draw them from the
 * {@link Fx} sent when the zone starts (same point, radius, delay and duration).
 */
public final class Zones {
    private Zones() {
    }

    public enum Kind {
        /** Ice spikes: one hit when they come out (after {@code delay}). */
        SPIKES,
        /** Roots: one hit, then the targets are held in place for the duration. */
        ROOTS,
        /** A ring of fire growing from the centre to the radius in the duration. */
        FIRE_RING,
        /** A shockwave on the ground, at once. */
        QUAKE,
        /** A cloud of poison for the duration. */
        CLOUD,
        /** A black hole pulling everything in for the duration. */
        BLACK_HOLE,
        /** An eruption: fire all round the centre for the duration. */
        ERUPTION,
        /** A tree pops up: it throws everything up and heals the friends near. */
        TREE
    }

    private static final class Zone {
        final Kind kind;
        final ServerLevel level;
        final Vec3 at;
        final float radius;
        final int delay;
        final int duration;
        final float damage;
        final Element element;
        final Entity owner;
        final boolean byPlayer;
        final Set<Integer> hit = new HashSet<>();
        int age;

        Zone(Kind kind, ServerLevel level, Vec3 at, float radius, int delay, int duration, float damage, Element element, Entity owner,
                boolean byPlayer) {
            this.kind = kind;
            this.level = level;
            this.at = at;
            this.radius = radius;
            this.delay = delay;
            this.duration = duration;
            this.damage = damage;
            this.element = element;
            this.owner = owner;
            this.byPlayer = byPlayer;
        }
    }

    private static final List<Zone> ZONES = new ArrayList<>();

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(Zones::tick);
    }

    /** Starts a zone and tells the clients near what to draw. */
    public static void add(Kind kind, ServerLevel level, Entity owner, Element e, Vec3 at, float radius, int delay, int duration, float damage) {
        boolean byPlayer = owner instanceof Player || owner instanceof Turret;
        ZONES.add(new Zone(kind, level, at, radius, delay, duration, damage, e, owner, byPlayer));
        int fx = switch (kind) {
            case SPIKES -> Fx.SPIKES;
            case ROOTS -> Fx.ROOTS;
            case FIRE_RING, QUAKE -> Fx.SHOCKWAVE;
            case CLOUD -> Fx.CLOUD;
            case BLACK_HOLE -> Fx.BLACK_HOLE;
            case ERUPTION -> Fx.ERUPTION;
            case TREE -> Fx.TREE;
        };
        Fx.show(level, fx, owner, e, at.x, at.y, at.z, radius, delay, duration, kind == Kind.FIRE_RING ? 1.0F : 0.0F);
    }

    /** A ring of fire around a point (meteors, the magma demon's slam, the fire bomb). */
    public static void fireRing(ServerLevel level, Entity owner, Vec3 at, float radius, float damage, boolean byPlayer) {
        add(Kind.FIRE_RING, level, owner, Element.LAVA, at, radius, 0, 16, damage);
    }

    public static void clear() {
        ZONES.clear();
    }

    private static void tick(MinecraftServer server) {
        Iterator<Zone> it = ZONES.iterator();
        while (it.hasNext()) {
            Zone z = it.next();
            if (z.level.getServer() != server) {
                it.remove();
                continue;
            }
            z.age++;
            try {
                step(z);
            } catch (RuntimeException ex) {
                com.tsunami.Tsunami.LOG.error("Zone {} failed", z.kind, ex);
                it.remove();
                continue;
            }
            if (z.age > z.delay + z.duration) {
                it.remove();
            }
        }
    }

    private static void step(Zone z) {
        ServerLevel level = z.level;
        int t = z.age - z.delay;
        if (t < 0) {
            return;
        }
        switch (z.kind) {
            case SPIKES -> {
                if (t == 0) {
                    sound(z, ModSounds.POWER_ICE, 2.0F, 0.8F);
                    for (LivingEntity l : targets(z, z.radius, 3.0)) {
                        hurt(z, l, z.damage);
                        l.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 1));
                        l.setTicksFrozen(Math.min(l.getTicksRequiredToFreeze() + 40, l.getTicksFrozen() + 100));
                        l.push(0.0, 0.55, 0.0);
                        l.needsSync = true;
                    }
                }
            }
            case ROOTS -> {
                if (t == 0) {
                    sound(z, ModSounds.POWER_ROOTS, 2.0F, 0.8F);
                    for (LivingEntity l : targets(z, z.radius, 3.0)) {
                        hurt(z, l, z.damage);
                        z.hit.add(l.getId());
                    }
                }
                // the roots hold who they caught
                for (int id : z.hit) {
                    Entity ent = level.getEntity(id);
                    if (ent instanceof LivingEntity l && l.isAlive()) {
                        l.setDeltaMovement(0.0, Math.min(0.0, l.getDeltaMovement().y), 0.0);
                        l.needsSync = true;
                        if (t % 10 == 0) {
                            l.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 15, 4));
                            l.addEffect(new MobEffectInstance(MobEffects.MINING_FATIGUE, 15, 2));
                        }
                    }
                }
            }
            case FIRE_RING -> {
                float r = z.radius * Math.min(1.0F, (t + 1) / (float) Math.max(1, z.duration));
                for (LivingEntity l : targets(z, r + 0.4F, 2.5)) {
                    double d = Math.sqrt(horizontal(l, z.at));
                    if (d >= r - 1.6 && !z.hit.contains(l.getId())) {
                        z.hit.add(l.getId());
                        hurt(z, l, z.damage);
                        l.igniteForSeconds(5.0F);
                    }
                }
                if (t % 2 == 0) {
                    for (int i = 0; i < 12; i++) {
                        double a = level.getRandom().nextDouble() * Math.PI * 2;
                        level.sendParticles(ParticleTypes.FLAME, z.at.x + Math.cos(a) * r, z.at.y + 0.2, z.at.z + Math.sin(a) * r, 1, 0.1, 0.1, 0.1, 0.02);
                    }
                }
            }
            case QUAKE -> {
                if (t == 0) {
                    sound(z, ModSounds.BOSS_SLAM, 3.0F, 0.9F);
                    for (LivingEntity l : targets(z, z.radius, 2.5)) {
                        double d = Math.sqrt(horizontal(l, z.at));
                        float k = 1.0F - 0.5F * (float) (d / z.radius);
                        if (hurt(z, l, z.damage * k)) {
                            Vec3 out = l.position().subtract(z.at);
                            out = new Vec3(out.x, 0.0, out.z);
                            out = out.lengthSqr() < 1.0E-4 ? Vec3.ZERO : out.normalize().scale(0.8 * k);
                            l.push(out.x, 0.55 * k + 0.2, out.z);
                            l.needsSync = true;
                        }
                    }
                }
            }
            case CLOUD -> {
                if (t % 10 == 0) {
                    for (LivingEntity l : targets(z, z.radius, 3.0)) {
                        hurt(z, l, z.damage);
                        l.addEffect(new MobEffectInstance(MobEffects.POISON, 40, 1));
                    }
                    int colour = z.element == null ? 0x7CFF2A : z.element.colour;
                    level.sendParticles(new DustParticleOptions(colour, 3.0F), z.at.x, z.at.y + 1.0, z.at.z, 20, z.radius * 0.5, 0.6, z.radius * 0.5, 0.0);
                }
            }
            case BLACK_HOLE -> {
                if (t == 0) {
                    sound(z, ModSounds.POWER_BLACK_HOLE, 2.5F, 1.0F);
                }
                Vec3 centre = z.at.add(0.0, 1.2, 0.0);
                for (LivingEntity l : targets(z, z.radius, z.radius)) {
                    Vec3 in = centre.subtract(l.position().add(0.0, l.getBbHeight() * 0.5, 0.0));
                    double d = in.length();
                    if (d > 0.3) {
                        double pull = 0.06 + 0.18 * (1.0 - Math.min(1.0, d / z.radius));
                        Vec3 v = l.getDeltaMovement().scale(0.8).add(in.normalize().scale(pull * 1.6));
                        l.setDeltaMovement(v);
                        l.needsSync = true;
                        l.fallDistance = 0.0F;
                    }
                    if (d < 2.2 && t % 10 == 0) {
                        hurt(z, l, z.damage);
                    }
                }
                if (t % 3 == 0) {
                    level.sendParticles(ParticleTypes.REVERSE_PORTAL, centre.x, centre.y, centre.z, 12, z.radius * 0.4, z.radius * 0.3, z.radius * 0.4, 0.4);
                }
            }
            case ERUPTION -> {
                if (t == 0) {
                    sound(z, ModSounds.POWER_VOLCANO, 3.0F, 0.9F);
                }
                if (t % 10 == 0) {
                    for (LivingEntity l : targets(z, z.radius, 3.0)) {
                        hurt(z, l, z.damage);
                        l.igniteForSeconds(4.0F);
                        l.push(0.0, 0.35, 0.0);
                        l.needsSync = true;
                    }
                }
                if (t % 2 == 0) {
                    level.sendParticles(ParticleTypes.LAVA, z.at.x, z.at.y + 0.5, z.at.z, 4, z.radius * 0.4, 0.2, z.radius * 0.4, 0.3);
                    level.sendParticles(ParticleTypes.FLAME, z.at.x, z.at.y + 0.3, z.at.z, 8, z.radius * 0.5, 0.2, z.radius * 0.5, 0.06);
                }
            }
            case TREE -> {
                if (t == 0) {
                    sound(z, ModSounds.POWER_TREE, 2.5F, 1.0F);
                    for (LivingEntity l : targets(z, z.radius, 4.0)) {
                        if (hurt(z, l, z.damage)) {
                            l.push(0.0, 1.15, 0.0);
                            l.needsSync = true;
                        }
                    }
                    // the friends near are healed by the tree's sap
                    for (LivingEntity l : level.getEntitiesOfClass(LivingEntity.class, new AABB(z.at, z.at).inflate(z.radius + 2.0))) {
                        if (friendOf(z, l)) {
                            l.heal(6.0F);
                            l.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 60, 0));
                        }
                    }
                }
            }
        }
    }

    private static double horizontal(Entity e, Vec3 at) {
        double dx = e.getX() - at.x;
        double dz = e.getZ() - at.z;
        return dx * dx + dz * dz;
    }

    /** Who the zone hurts: the players for a monster's zone, the monsters for a player's. */
    private static List<LivingEntity> targets(Zone z, float radius, double height) {
        AABB box = new AABB(z.at.x - radius, z.at.y - 1.5, z.at.z - radius, z.at.x + radius, z.at.y + height, z.at.z + radius);
        List<LivingEntity> out = new ArrayList<>();
        for (LivingEntity l : z.level.getEntitiesOfClass(LivingEntity.class, box)) {
            if (l.isAlive() && horizontal(l, z.at) <= radius * radius && ElementBolt.canHurt(z.owner, l, z.byPlayer, z.owner instanceof Turret)) {
                out.add(l);
            }
        }
        return out;
    }

    private static boolean friendOf(Zone z, LivingEntity l) {
        return z.byPlayer ? l instanceof Player p && !p.isSpectator() : l instanceof Elemental;
    }

    private static boolean hurt(Zone z, LivingEntity l, float amount) {
        DamageSource source;
        float k = 1.0F;
        if (z.byPlayer) {
            source = z.owner == null ? z.level.damageSources().source(ModDamage.FURY) : z.level.damageSources().source(ModDamage.POWER, z.owner);
            Element target = Elemental.of(l);
            if (target != null) {
                k = target.hitBy(z.element);
            }
        } else {
            source = z.owner == null ? z.level.damageSources().source(ModDamage.FURY) : z.level.damageSources().source(ModDamage.ELEMENTAL, z.owner);
        }
        return l.hurtServer(z.level, source, amount * k);
    }

    private static void sound(Zone z, SoundEvent sound, float volume, float pitch) {
        z.level.playSound(null, z.at.x, z.at.y, z.at.z, sound, SoundSource.HOSTILE, volume, pitch);
    }
}
