package com.tsunami.power;

import com.tsunami.ModSounds;
import com.tsunami.element.Element;
import com.tsunami.entity.ElementBolt;
import com.tsunami.util.Fx;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The lightning of the storm: real bolts out of the sky (vanilla's lightning, only drawn: no fire, the damage
 * is ours), and arcs that jump from a creature to the next. Used by the storm's creatures, the power
 * "Ira del cielo" and the storm spear.
 */
public final class Storm {
    private Storm() {
    }

    /** A bolt from the sky at {@code at}: who is within {@code radius} is hurt and shaken. */
    public static void strike(ServerLevel level, Vec3 at, Entity owner, boolean byPlayer, float damage, float radius) {
        strike(level, at, owner, byPlayer, damage, radius, null);
    }

    /** The same with the damage type of a weapon (the storm spear), or null for a power's or a creature's. */
    public static void strike(ServerLevel level, Vec3 at, Entity owner, boolean byPlayer, float damage, float radius,
            net.minecraft.resources.ResourceKey<net.minecraft.world.damagesource.DamageType> type) {
        LightningBolt bolt = EntityTypes.LIGHTNING_BOLT.create(level, EntitySpawnReason.TRIGGERED);
        if (bolt != null) {
            bolt.setVisualOnly(true);
            bolt.snapTo(at.x, at.y, at.z);
            level.addFreshEntity(bolt);
        }
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y + 0.4, at.z, 40, radius * 0.4, 0.4, radius * 0.4, 0.4);
        level.sendParticles(net.minecraft.core.particles.ColorParticleOption.create(ParticleTypes.FLASH, 0xFFE8FBFF), at.x, at.y + 1.0, at.z, 1, 0, 0, 0, 0);
        for (LivingEntity l : targets(level, at, radius, owner, byPlayer)) {
            if (Zones.damage(level, owner, byPlayer, Element.TEMPESTA, l, damage, type)) {
                shock(l, 1.0F);
                Vec3 out = l.position().subtract(at);
                out = new Vec3(out.x, 0.0, out.z);
                out = out.lengthSqr() < 1.0E-4 ? Vec3.ZERO : out.normalize().scale(0.5);
                l.push(out.x, 0.45, out.z);
                l.needsSync = true;
            }
        }
    }

    /** The shock of a lightning on a creature: it stiffens for a moment. */
    public static void shock(LivingEntity l, float k) {
        l.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, Math.round(30 * k), 2));
        l.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, Math.round(40 * k), 0));
    }

    /**
     * Chain lightning: from {@code from} to {@code first}, then to the nearest creature not hit yet within
     * {@code range}, {@code jumps} times; every jump hurts a bit less.
     */
    public static void chain(ServerLevel level, Entity owner, boolean byPlayer, Vec3 from, LivingEntity first, int jumps, float range, float damage) {
        chain(level, owner, byPlayer, from, first, jumps, range, damage, null);
    }

    /** The same with the damage type of a weapon (the storm spear), or null. */
    public static void chain(ServerLevel level, Entity owner, boolean byPlayer, Vec3 from, LivingEntity first, int jumps, float range, float damage,
            net.minecraft.resources.ResourceKey<net.minecraft.world.damagesource.DamageType> type) {
        Set<Integer> hit = new HashSet<>();
        Vec3 at = from;
        LivingEntity next = first;
        float dmg = damage;
        for (int i = 0; i <= jumps && next != null; i++) {
            Vec3 to = next.position().add(0.0, next.getBbHeight() * 0.55, 0.0);
            Fx.arc(level, at.x, at.y, at.z, to.x, to.y, to.z);
            if (Zones.damage(level, owner, byPlayer, Element.TEMPESTA, next, dmg, type)) {
                shock(next, 0.7F);
            }
            hit.add(next.getId());
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, to.x, to.y, to.z, 12, 0.3, 0.4, 0.3, 0.3);
            at = to;
            dmg *= 0.8F;
            LivingEntity best = null;
            double bestD = range * range;
            for (LivingEntity l : targets(level, to, range, owner, byPlayer)) {
                if (!hit.contains(l.getId())) {
                    double d = l.distanceToSqr(to);
                    if (d < bestD) {
                        bestD = d;
                        best = l;
                    }
                }
            }
            next = best;
        }
        level.playSound(null, from.x, from.y, from.z, ModSounds.ARC, SoundSource.PLAYERS, 1.4F, 0.9F + level.getRandom().nextFloat() * 0.3F);
    }

    /** Who a lightning of this owner may hurt near a point. */
    public static List<LivingEntity> targets(ServerLevel level, Vec3 at, float radius, Entity owner, boolean byPlayer) {
        List<LivingEntity> out = new ArrayList<>();
        for (LivingEntity l : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(radius, radius + 1.0, radius))) {
            if (l.isAlive() && l.distanceToSqr(at) <= (radius + 0.5) * (radius + 0.5) && ElementBolt.canHurt(owner, l, byPlayer, false)) {
                out.add(l);
            }
        }
        return out;
    }
}
