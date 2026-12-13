package com.letale.util;

import java.util.function.Predicate;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragonPart;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** A bullet: a straight line from the muzzle, stopped by the first block or the first creature. */
public final class Shots {
    private Shots() {
    }

    /** What a bullet hit: where it stopped, and the creature (null = a block, or nothing). */
    public record Hit(Vec3 end, @Nullable Entity entity, boolean headshot) {
    }

    public static Hit fire(Level level, Entity shooter, Vec3 from, Vec3 dir, double range, Predicate<Entity> what) {
        Vec3 end = from.add(dir.normalize().scale(range));
        HitResult block = level.clip(new ClipContext(from, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, shooter));
        if (block.getType() != HitResult.Type.MISS) {
            end = block.getLocation();
        }
        AABB box = new AABB(from, end).inflate(1.0);
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(level, shooter, from, end, box,
                e -> e != shooter && !e.isSpectator() && e.isPickable() && what.test(e), 0.25F);
        if (hit == null) {
            return new Hit(end, null, false);
        }
        Entity e = hit.getEntity();
        Vec3 at = hit.getLocation();
        boolean head;
        if (e instanceof EnderDragonPart part) {
            head = part == part.parentMob.head;
        } else {
            head = e instanceof LivingEntity && at.y >= e.getEyeY() - 0.28;
        }
        return new Hit(at, e, head);
    }
}
