package com.natale.entity;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.enderdragon.EnderDragonPart;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Blasts without broken blocks: damage that fades with distance and a push away from the centre. */
public final class Blast {
    private Blast() {
    }

    /**
     * Hurts every living thing within {@code radius} of {@code at}: full damage up to 40% of the radius,
     * then down to 40% at the edge. Players take {@code playerShare} of it. The Giant Reindeer is always hit
     * on the head (its body would only take a quarter).
     */
    public static void blast(ServerLevel level, Vec3 at, double radius, float damage, double push, float playerShare, DamageSource source,
                             @Nullable Entity spare) {
        AABB box = new AABB(at, at).inflate(radius);
        for (Entity e : level.getEntities((Entity) null, box, e -> e.isAlive() && (e instanceof LivingEntity || e instanceof EnderDragonPart))) {
            if (e == spare) {
                continue;
            }
            Vec3 c = e.getBoundingBox().getCenter();
            double d = Math.max(0.0, c.distanceTo(at) - e.getBbWidth() * 0.5);
            if (d > radius) {
                continue;
            }
            double k = d < radius * 0.4 ? 1.0 : 1.0 - 0.6 * (d - radius * 0.4) / (radius * 0.6);
            float dmg = (float) (damage * k);
            if (e instanceof EnderDragonPart part) {
                EnderDragon dragon = part.parentMob;
                dragon.hurt(level, dragon.head, source, dmg);
                continue;
            }
            if (e instanceof EnderDragon) {
                continue;
            }
            if (e instanceof Player p) {
                if (p.isCreative() || p.isSpectator()) {
                    continue;
                }
                dmg *= playerShare;
            }
            if (e.hurtServer(level, source, dmg) && push > 0.0) {
                Vec3 dir = c.subtract(at);
                dir = dir.lengthSqr() < 1.0E-4 ? new Vec3(0.0, 1.0, 0.0) : dir.normalize();
                double p = push * k;
                e.push(dir.x * p, 0.25 * p + 0.1, dir.z * p);
                e.syncVelocity = true;
            }
        }
    }
}
