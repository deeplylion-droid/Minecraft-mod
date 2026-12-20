package com.claudetto.body;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Picks up the items lying around him (walking over them, like a player). */
public final class CollectTask implements Task {
    private final double radius;
    private final Set<UUID> skipped = new HashSet<>();
    private @Nullable ItemEntity target;
    private int picked, ticks, onTarget;
    private int before = -1;

    public CollectTask(double radius) {
        this.radius = radius;
    }

    @Override
    public Status tick(Body b, ServerPlayer p) {
        if (before < 0) before = Body.count(p, s -> true);
        if (++ticks > 20 * 60) return Status.DONE;
        if (target == null || !target.isAlive()) {
            if (target != null && !target.isAlive()) picked++;
            target = nearest(p);
            onTarget = 0;
            if (target == null) return Status.DONE;
        }
        if (++onTarget > 20 * 12) {
            skipped.add(target.getUUID());
            target = null;
            return Status.RUNNING;
        }
        Status s = b.walker.walk(b, p, target.blockPosition(), 0);
        if (s == Status.FAILED) {
            skipped.add(target.getUUID());
            target = null;
        } else if (s == Status.DONE) {
            // Standing on it but not picked up yet (pickup delay): step on the exact spot
            b.look(p, target.position(), 20f);
            b.forward = 0.3f;
        }
        return Status.RUNNING;
    }

    private @Nullable ItemEntity nearest(ServerPlayer p) {
        AABB box = p.getBoundingBox().inflate(radius, 4, radius);
        List<ItemEntity> items = p.level().getEntitiesOfClass(ItemEntity.class, box,
                e -> e.isAlive() && !skipped.contains(e.getUUID()) && !e.hasPickUpDelay() || e.isAlive() && !skipped.contains(e.getUUID()) && e.getAge() > 10);
        return items.stream().min(Comparator.comparingDouble(e -> e.distanceToSqr(p))).orElse(null);
    }

    @Override
    public @Nullable String outcome() {
        return picked > 0 ? "Ho raccolto quello che c'era per terra." : "Non c'era niente da raccogliere qui vicino.";
    }

    @Override
    public String describe() {
        return "sto raccogliendo gli oggetti per terra";
    }
}
