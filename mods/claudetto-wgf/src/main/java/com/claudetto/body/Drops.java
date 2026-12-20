package com.claudetto.body;

import com.claudetto.Claudetto;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Remembers where things he broke or killed were and walks over what fell there, like a player does after chopping
 * a tree: logs fall from up high and land a few blocks away, and they can only be picked up after half a second.
 */
final class Drops {
    /** How far from a spot a drop may land (logs falling off a tree, a mob pushed by the last hit). */
    private static final double SPREAD = 5.0;

    private final List<Vec3> spots = new ArrayList<>();
    private final Set<UUID> skipped = new HashSet<>();
    private @Nullable ItemEntity target;
    private int onTarget;

    void mark(Vec3 where) {
        spots.add(where);
        if (spots.size() > 24) spots.remove(0);
    }

    /** One tick of walking over the drops near the marked spots; false when there is nothing (left) to pick up. */
    boolean tick(Body b, ServerPlayer p) {
        if (target == null || !target.isAlive()) {
            target = nearest(p);
            onTarget = 0;
            if (target == null) return false;
            if (Claudetto.DEBUG) Claudetto.LOG.info("[drops] going for {} at {} (he is at {})", target.getItem(), target.blockPosition(), p.blockPosition());
        }
        ItemEntity t = target;
        if (++onTarget > 20 * 6) {
            if (Claudetto.DEBUG) Claudetto.LOG.info("[drops] gave up on {} at {}", t.getItem(), t.blockPosition());
            skipped.add(t.getUUID());
            target = null;
            return true;
        }
        Task.Status s = b.walker.walk(b, p, t.blockPosition(), 0);
        if (s == Task.Status.FAILED) {
            if (Claudetto.DEBUG) Claudetto.LOG.info("[drops] no way to {} at {}", t.getItem(), t.blockPosition());
            skipped.add(t.getUUID());
            target = null;
        } else if (s == Task.Status.DONE) {
            // Standing next to it: one more small step onto the exact spot
            b.look(p, t.position(), 20f);
            b.forward = p.position().distanceTo(t.position()) > 0.6 ? 0.35f : 0f;
        }
        return true;
    }

    private @Nullable ItemEntity nearest(ServerPlayer p) {
        if (spots.isEmpty()) return null;
        AABB box = p.getBoundingBox().inflate(16, 10, 16);
        List<ItemEntity> items = p.level().getEntitiesOfClass(ItemEntity.class, box, e -> e.isAlive() && !skipped.contains(e.getUUID()) && nearSpot(e));
        return items.stream().min(Comparator.comparingDouble(e -> e.distanceToSqr(p))).orElse(null);
    }

    private boolean nearSpot(ItemEntity e) {
        for (Vec3 s : spots) {
            double dx = e.getX() - s.x, dz = e.getZ() - s.z;
            if (dx * dx + dz * dz <= SPREAD * SPREAD && e.getY() <= s.y + 1.5 && e.getY() >= s.y - 14) return true;
        }
        return false;
    }
}
