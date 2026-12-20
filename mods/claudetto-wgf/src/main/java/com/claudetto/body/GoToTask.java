package com.claudetto.body;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import org.jspecify.annotations.Nullable;

/** Walks to a place. */
public final class GoToTask implements Task {
    private final BlockPos target;
    private final int near;
    private final String what;
    private @Nullable String outcome;
    private int ticks;

    public GoToTask(BlockPos target, int near, String what) {
        this.target = target;
        this.near = near;
        this.what = what;
    }

    @Override
    public Status tick(Body b, ServerPlayer p) {
        if (++ticks > 20 * 120) {
            outcome = "Ci ho messo troppo ad arrivare a " + what + ": mi fermo qui.";
            return Status.FAILED;
        }
        Status s = b.walker.walk(b, p, target, near);
        if (s == Status.DONE) outcome = "Sono arrivato a " + what + ".";
        if (s == Status.FAILED) outcome = "Non trovo la strada per " + what + ".";
        return s;
    }

    @Override
    public @Nullable String outcome() {
        return outcome;
    }

    @Override
    public String describe() {
        return "sto andando a " + what;
    }
}
