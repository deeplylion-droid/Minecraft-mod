package com.claudetto.body;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.Locale;

/** Body language: jump, crouch, spin, wave, nod, shake the head, dance, look at someone. */
public final class EmoteTask implements Task {
    public enum Kind { SALTA, ACCOVACCIATI, GIRA, SALUTA, SI, NO, BALLA, GUARDA_SU, INCHINO }

    private final Kind kind;
    private final @Nullable Player at;
    private int t;

    public EmoteTask(Kind kind, @Nullable Player at) {
        this.kind = kind;
        this.at = at;
    }

    public static @Nullable Kind parse(String s) {
        try {
            return Kind.valueOf(s.trim().toUpperCase(Locale.ROOT).replace(' ', '_').replace("SÌ", "SI"));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    @Override
    public Status tick(Body b, ServerPlayer p) {
        t++;
        if (at != null && at.isAlive() && kind != Kind.GIRA && kind != Kind.GUARDA_SU && kind != Kind.SI && kind != Kind.NO) {
            b.lookAt(p, at, 20f);
        }
        switch (kind) {
            case SALTA -> {
                if (p.onGround() && t % 12 == 1) b.jump = true;
                return t >= 40 ? Status.DONE : Status.RUNNING;
            }
            case ACCOVACCIATI -> {
                b.sneak = (t / 3) % 2 == 0;
                return t >= 42 ? Status.DONE : Status.RUNNING;
            }
            case GIRA -> {
                p.setYRot(p.getYRot() + 30f);
                p.setYHeadRot(p.getYRot());
                return t >= 24 ? Status.DONE : Status.RUNNING;
            }
            case SALUTA -> {
                if (t % 7 == 1) Body.swing(p);
                return t >= 30 ? Status.DONE : Status.RUNNING;
            }
            case SI -> {
                float base = at != null ? 0f : 0f;
                if (at != null) b.lookAt(p, at, 30f);
                p.setXRot(base + (float) Math.sin(t * 0.7) * 25f);
                return t >= 26 ? Status.DONE : Status.RUNNING;
            }
            case NO -> {
                if (at != null && t == 1) b.lookAt(p, at, 180f);
                p.setYHeadRot(p.getYRot() + (float) Math.sin(t * 0.7) * 35f);
                return t >= 26 ? Status.DONE : Status.RUNNING;
            }
            case BALLA -> {
                b.sneak = (t / 4) % 2 == 0;
                if (t % 16 == 8 && p.onGround()) b.jump = true;
                if (t % 20 < 10) b.strafe = 0.5f; else b.strafe = -0.5f;
                if (t % 9 == 0) Body.swing(p);
                return t >= 100 ? Status.DONE : Status.RUNNING;
            }
            case GUARDA_SU -> {
                b.look(p, p.getEyePosition().add(new Vec3(0, 10, 0.01)), 10f);
                return t >= 40 ? Status.DONE : Status.RUNNING;
            }
            case INCHINO -> {
                b.sneak = t < 30;
                p.setXRot(Math.min(60f, t * 6f));
                return t >= 36 ? Status.DONE : Status.RUNNING;
            }
        }
        return Status.DONE;
    }

    @Override
    public @Nullable String outcome() {
        return null;
    }

    @Override
    public String describe() {
        return "faccio un gesto (" + kind.name().toLowerCase(Locale.ROOT) + ")";
    }
}
