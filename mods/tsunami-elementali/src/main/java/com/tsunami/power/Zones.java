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
        TREE,
        // version 1.1
        /** A lightning out of the sky after a pulsing warning ring. */
        STRIKE,
        /** A tornado that travels along {@code dir}: it lifts, spins and throws who it catches. */
        TORNADO,
        /** Quicksand: holds who is in it and pulls them down. */
        QUICKSAND,
        /** A pool of molten gold: who stands in it is gilded (five times = a statue). */
        GOLD_POOL,
        /** A cube of glitch that flickers, then deletes what is inside. */
        DELETE,
        /** The sandworm bursts out of the ground: everything is thrown up, then held in the quicksand. */
        WORM
    }

    /** At most so many zones of a kind for each player at once: the oldest goes when a new one comes (no cooldown any more). */
    private static int cap(Kind k) {
        return switch (k) {
            case BLACK_HOLE -> 2;
            case ERUPTION, CLOUD, TREE, TORNADO, QUICKSAND, GOLD_POOL, DELETE, WORM -> 3;
            case ROOTS -> 4;
            case SPIKES, STRIKE -> 60;
            case FIRE_RING, QUAKE -> 12;
        };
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
        /** Where a travelling zone goes each tick (the tornado). */
        Vec3 dir = Vec3.ZERO;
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
    /** A player's black hole ends with a collapse of this many times its damage. */
    public static final float COLLAPSE = 5.0F;

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(Zones::tick);
    }

    /** Starts a zone and tells the clients near what to draw. */
    public static void add(Kind kind, ServerLevel level, Entity owner, Element e, Vec3 at, float radius, int delay, int duration, float damage) {
        add(kind, level, owner, e, at, radius, delay, duration, damage, Vec3.ZERO);
    }

    /** A zone; {@code dir} is how far a travelling zone (the tornado) moves each tick. */
    public static void add(Kind kind, ServerLevel level, Entity owner, Element e, Vec3 at, float radius, int delay, int duration, float damage, Vec3 dir) {
        boolean byPlayer = owner instanceof Player || owner instanceof Turret;
        if (owner instanceof Player) {
            // the arcane amplifier of floor 4 widens the gauntlet's areas
            radius *= com.tsunami.bunker.Boosts.powerRadius(level.getServer());
            // no cooldown any more: a player keeps a few of each kind, the oldest goes
            int mine = 0;
            Zone oldest = null;
            for (Zone z : ZONES) {
                if (z.kind == kind && z.owner == owner) {
                    mine++;
                    if (oldest == null || z.age > oldest.age) {
                        oldest = z;
                    }
                }
            }
            if (mine >= cap(kind) && oldest != null) {
                ZONES.remove(oldest);
            }
        }
        Zone zone = new Zone(kind, level, at, radius, delay, duration, damage, e, owner, byPlayer);
        zone.dir = dir;
        ZONES.add(zone);
        int fx = switch (kind) {
            case SPIKES -> Fx.SPIKES;
            case ROOTS -> Fx.ROOTS;
            case FIRE_RING, QUAKE -> Fx.SHOCKWAVE;
            case CLOUD -> Fx.CLOUD;
            case BLACK_HOLE -> Fx.BLACK_HOLE;
            case ERUPTION -> Fx.ERUPTION;
            case TREE -> Fx.TREE;
            case STRIKE -> Fx.STRIKE;
            case TORNADO -> Fx.TORNADO;
            case QUICKSAND -> Fx.QUICKSAND;
            case GOLD_POOL -> Fx.GOLD_POOL;
            case DELETE -> Fx.DELETE;
            case WORM -> Fx.WORM;
        };
        float value = switch (kind) {
            case FIRE_RING -> 1.0F;
            // a player's black hole collapses at the end
            case BLACK_HOLE -> byPlayer ? 1.0F : 0.0F;
            default -> 0.0F;
        };
        if (kind == Kind.TORNADO) {
            // the client moves it the same way: from the start to the end in the duration (other = ticks, value = radius)
            Vec3 end = at.add(dir.scale(duration));
            Fx.near(level, at.x, at.y, at.z, 160, Fx.fx(fx, owner == null ? -1 : owner.getId(), duration, at.x, at.y, at.z, end.x, end.y, end.z, radius));
            return;
        }
        Fx.show(level, fx, owner, e, at.x, at.y, at.z, radius, delay, duration, value);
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
                if (t == z.duration && z.byPlayer) {
                    // a player's black hole collapses: one big blow to everything it pulled in
                    sound(z, ModSounds.POWER_BLACK_HOLE, 3.0F, 0.6F);
                    for (LivingEntity l : targets(z, z.radius * 0.6F, z.radius)) {
                        if (hurt(z, l, z.damage * COLLAPSE)) {
                            Vec3 out = l.position().subtract(centre);
                            out = out.lengthSqr() < 1.0E-4 ? new Vec3(0, 1, 0) : out.normalize();
                            l.setDeltaMovement(out.x * 1.2, 0.7, out.z * 1.2);
                            l.needsSync = true;
                        }
                    }
                    Fx.show(level, Fx.COLLAPSE, z.owner, Element.VUOTO, centre.x, centre.y, centre.z, z.radius, 0, 0, 1.0F);
                    level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, centre.x, centre.y, centre.z, 1, 0, 0, 0, 0);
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
                            l.heal(z.byPlayer ? 10.0F : 6.0F);
                            l.addEffect(new MobEffectInstance(MobEffects.REGENERATION, z.byPlayer ? 100 : 60, z.byPlayer ? 1 : 0));
                        }
                    }
                }
            }
            case STRIKE -> {
                if (t == 0) {
                    Storm.strike(level, z.at, z.owner, z.byPlayer, z.damage, z.radius);
                }
            }
            case TORNADO -> {
                Vec3 c = z.at.add(z.dir.scale(t));
                if (t % 20 == 0) {
                    level.playSound(null, c.x, c.y, c.z, ModSounds.TORNADO, SoundSource.HOSTILE, 2.0F, 0.8F + level.getRandom().nextFloat() * 0.3F);
                }
                for (LivingEntity l : targetsAt(z, c, z.radius, 6.0)) {
                    Vec3 rel = l.position().subtract(c);
                    double d = Math.max(0.3, Math.sqrt(rel.x * rel.x + rel.z * rel.z));
                    // round and round, pulled in and lifted up
                    double tx = -rel.z / d;
                    double tz = rel.x / d;
                    Vec3 v = new Vec3(tx * 0.45 - rel.x / d * 0.12 + z.dir.x, Math.min(0.42, l.getDeltaMovement().y + 0.14), tz * 0.45 - rel.z / d * 0.12 + z.dir.z);
                    l.setDeltaMovement(v);
                    l.needsSync = true;
                    l.fallDistance = 0.0F;
                    if (t % 10 == 0) {
                        hurt(z, l, z.damage);
                    }
                    z.hit.add(l.getId());
                }
                if (t == z.duration) {
                    // it dies out and throws away who it carried
                    for (int id : z.hit) {
                        if (level.getEntity(id) instanceof LivingEntity l && l.isAlive() && l.distanceToSqr(c) < (z.radius + 4) * (z.radius + 4)) {
                            Vec3 out = l.position().subtract(c);
                            out = new Vec3(out.x, 0, out.z);
                            out = out.lengthSqr() < 1.0E-4 ? z.dir.normalize() : out.normalize();
                            l.setDeltaMovement(out.x * 1.3, 0.6, out.z * 1.3);
                            l.needsSync = true;
                            l.fallDistance = 0.0F;
                        }
                    }
                }
            }
            case QUICKSAND, WORM -> {
                if (t == 0) {
                    sound(z, z.kind == Kind.WORM ? ModSounds.WORM_EMERGE : ModSounds.QUICKSAND, 2.5F, 0.9F);
                    for (LivingEntity l : targets(z, z.radius, 3.0)) {
                        if (z.kind == Kind.WORM) {
                            if (hurt(z, l, z.damage)) {
                                l.setDeltaMovement(l.getDeltaMovement().x * 0.3, 1.25, l.getDeltaMovement().z * 0.3);
                                l.needsSync = true;
                            }
                        }
                        z.hit.add(l.getId());
                    }
                }
                if (z.kind == Kind.WORM && t < 14) {
                    // they are still up in the air: the sand catches them when they fall
                    break;
                }
                if (t % 5 == 0) {
                    for (LivingEntity l : targets(z, z.radius, 3.0)) {
                        z.hit.add(l.getId());
                    }
                }
                for (int id : z.hit) {
                    if (level.getEntity(id) instanceof LivingEntity l && l.isAlive() && horizontal(l, z.at) < (z.radius + 0.6) * (z.radius + 0.6)) {
                        l.setDeltaMovement(l.getDeltaMovement().x * 0.2, Math.min(-0.04, l.getDeltaMovement().y), l.getDeltaMovement().z * 0.2);
                        l.needsSync = true;
                        if (t % 10 == 0) {
                            l.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 15, 4));
                        }
                        if (t % 20 == 0) {
                            hurt(z, l, z.kind == Kind.WORM ? z.damage * 0.2F : z.damage);
                        }
                    }
                }
                if (t % 3 == 0) {
                    level.sendParticles(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.FALLING_DUST,
                            net.minecraft.world.level.block.Blocks.SAND.defaultBlockState()), z.at.x, z.at.y + 0.3, z.at.z, 6, z.radius * 0.5, 0.1, z.radius * 0.5, 0.0);
                }
            }
            case GOLD_POOL -> {
                if (t == 0) {
                    sound(z, ModSounds.POWER_MIDAS, 2.0F, 0.7F);
                }
                if (t % 20 == 0) {
                    for (LivingEntity l : targets(z, z.radius, 2.0)) {
                        if (hurt(z, l, z.damage)) {
                            l.igniteForSeconds(2.0F);
                        }
                        Gild.add(level, l, z.owner, 1, z.byPlayer ? 100 : 60, z.byPlayer ? z.damage * 4.0F : 0.0F);
                        l.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 25, 1));
                    }
                }
                if (t % 4 == 0) {
                    level.sendParticles(ParticleTypes.WAX_ON, z.at.x, z.at.y + 0.2, z.at.z, 6, z.radius * 0.5, 0.05, z.radius * 0.5, 0.0);
                }
            }
            case DELETE -> {
                if (t == 0) {
                    sound(z, ModSounds.POWER_DELETE, 3.0F, 1.0F);
                    double r = z.radius;
                    AABB cube = new AABB(z.at.x - r, z.at.y - 0.5, z.at.z - r, z.at.x + r, z.at.y + r * 2.0 - 0.5, z.at.z + r);
                    for (LivingEntity l : z.level.getEntitiesOfClass(LivingEntity.class, cube)) {
                        if (l.isAlive() && ElementBolt.canHurt(z.owner, l, z.byPlayer, z.owner instanceof Turret)) {
                            // deleted: the small monsters are gone at once, the rest takes the blow
                            float amount = z.byPlayer && l instanceof com.tsunami.entity.ElementalMob ? Math.max(z.damage, l.getMaxHealth() * 1.1F) : z.damage;
                            l.setInvulnerableTime(0);
                            if (hurt(z, l, amount)) {
                                l.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 100, 0));
                                l.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 30, 0));
                            }
                        }
                    }
                    level.sendParticles(new net.minecraft.core.particles.DustColorTransitionOptions(0xFF2BD6, 0x000000, 2.0F), z.at.x, z.at.y + r, z.at.z,
                            90, r * 0.6, r * 0.6, r * 0.6, 0.0);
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

    /** Like {@link #targets} round another centre (a zone that travels). */
    private static List<LivingEntity> targetsAt(Zone z, Vec3 c, float radius, double height) {
        AABB box = new AABB(c.x - radius, c.y - 1.5, c.z - radius, c.x + radius, c.y + height, c.z + radius);
        List<LivingEntity> out = new ArrayList<>();
        for (LivingEntity l : z.level.getEntitiesOfClass(LivingEntity.class, box)) {
            double dx = l.getX() - c.x;
            double dz = l.getZ() - c.z;
            if (l.isAlive() && dx * dx + dz * dz <= radius * radius && ElementBolt.canHurt(z.owner, l, z.byPlayer, z.owner instanceof Turret)) {
                out.add(l);
            }
        }
        return out;
    }

    private static boolean friendOf(Zone z, LivingEntity l) {
        return z.byPlayer ? l instanceof Player p && !p.isSpectator() : l instanceof Elemental;
    }

    /** The blow of a power or of a creature's attack outside the zones (the lightning, the cannon...), with the same rules. */
    public static boolean damage(ServerLevel level, Entity owner, boolean byPlayer, Element e, LivingEntity l, float amount) {
        return damage(level, owner, byPlayer, e, l, amount, null);
    }

    /** The same with a damage type of its own for a player's blow (a weapon: the storm spear), or null for a power's. */
    public static boolean damage(ServerLevel level, Entity owner, boolean byPlayer, Element e, LivingEntity l, float amount,
            net.minecraft.resources.ResourceKey<net.minecraft.world.damagesource.DamageType> type) {
        if (type != null && byPlayer && owner != null) {
            float k = 1.0F;
            Element target = Elemental.of(l);
            if (target != null) {
                k = target.hitBy(e);
            }
            return l.hurtServer(level, level.damageSources().source(type, owner), amount * k);
        }
        Zone z = new Zone(Kind.QUAKE, level, l.position(), 0.0F, 0, 0, amount, e, owner, byPlayer);
        return hurt(z, l, amount);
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
            if (!(z.owner instanceof Turret)) {
                // the arcane amplifier of floor 4
                k *= com.tsunami.bunker.Boosts.powerDamage(z.level.getServer());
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
