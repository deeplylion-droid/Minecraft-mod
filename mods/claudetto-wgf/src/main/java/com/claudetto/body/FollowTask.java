package com.claudetto.body;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.levelgen.Heightmap;
import org.jspecify.annotations.Nullable;

import java.util.UUID;

/** Stays close to a player until told otherwise. */
public final class FollowTask implements Task {
    private final UUID target;
    private final String name;
    private final double distance;
    private @Nullable String outcome;
    private int lost;

    public FollowTask(UUID target, String name, double distance) {
        this.target = target;
        this.name = name;
        this.distance = Math.max(1.5, distance);
    }

    @Override
    public Status tick(Body b, ServerPlayer p) {
        ServerPlayer t = p.level().getServer().getPlayerList().getPlayer(target);
        if (t == null || t.isRemoved()) {
            outcome = name + " non c'è più: smetto di seguirlo.";
            return Status.FAILED;
        }
        if (t.level() != p.level()) {
            outcome = name + " è andato in un'altra dimensione: da qui non posso seguirlo.";
            return Status.FAILED;
        }
        double d = p.distanceTo(t);
        if (d > 128) {
            outcome = name + " è troppo lontano (" + (int) d + " blocchi): mi fermo.";
            return Status.FAILED;
        }
        if (d <= distance) {
            b.lookAt(p, t, 14f);
            lost = 0;
            return Status.RUNNING;
        }
        // Walk to the ground under him (he may be jumping or flying)
        BlockPos goal = t.blockPosition();
        if (!t.onGround() && !t.isInWater()) {
            BlockPos ground = t.level().getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, goal);
            if (ground.getY() <= goal.getY()) goal = ground;
        }
        Status s = b.walker.walk(b, p, goal, (int) Math.max(1, distance - 1));
        if (s == Status.FAILED) {
            b.walker.clear();
            b.lookAt(p, t, 10f);
            if (++lost > 20 * 20) {
                outcome = "Non riesco a raggiungere " + name + ".";
                return Status.FAILED;
            }
        } else {
            lost = 0;
        }
        return Status.RUNNING;
    }

    @Override
    public @Nullable String outcome() {
        return outcome;
    }

    @Override
    public String describe() {
        return "sto seguendo " + name;
    }

    public UUID target() {
        return target;
    }
}
