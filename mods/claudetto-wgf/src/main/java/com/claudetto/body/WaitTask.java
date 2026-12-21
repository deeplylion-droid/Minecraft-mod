package com.claudetto.body;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.jspecify.annotations.Nullable;

/** Waits a few seconds (the furnace cooks, the night ends, the others arrive), looking at whoever is near. */
public final class WaitTask implements Task {
    private final int total;
    private int ticks;

    public WaitTask(int seconds) {
        this.total = Math.max(1, Math.min(120, seconds)) * 20;
    }

    @Override
    public Status tick(Body b, ServerPlayer p) {
        Player near = p.level().getNearestPlayer(p.getX(), p.getY(), p.getZ(), 12, e -> e != p && !e.isSpectator());
        if (near != null) b.lookAt(p, near, 10f);
        return ++ticks >= total ? Status.DONE : Status.RUNNING;
    }

    @Override
    public @Nullable String outcome() {
        return "Ho aspettato " + (total / 20) + " secondi.";
    }

    @Override
    public String describe() {
        return "aspetto (" + Math.max(0, (total - ticks) / 20) + " secondi)";
    }
}
