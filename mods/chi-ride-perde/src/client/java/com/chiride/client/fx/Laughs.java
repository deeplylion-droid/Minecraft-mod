package com.chiride.client.fx;

import com.chiride.ModParticles;
import com.chiride.client.ClientMatch;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** What a laugh looks like on whoever laughs: he shakes, "HA HA" comes out of him, the new piece of the costume pops out with a honk. */
public final class Laughs {
    private Laughs() {
    }

    /** Ticks a laugh is seen. */
    private static final int LONG = 44;
    /** The new piece comes this many ticks after the laugh: when the buzzer and its horn are over. */
    private static final int POP_AT = 22;
    private static final int POP = 9;

    private record Job(long at, Runnable run) {
    }

    /** Until when (game time) each is laughing, and since when. */
    private static final Map<UUID, long[]> LAUGHING = new HashMap<>();
    /** How many pieces each had, and when the last one came. */
    private static final Map<UUID, long[]> PIECES = new HashMap<>();
    private static final List<Job> JOBS = new ArrayList<>();
    private static long partyTo = Long.MIN_VALUE;

    public static void reset() {
        LAUGHING.clear();
        PIECES.clear();
        JOBS.clear();
        partyTo = Long.MIN_VALUE;
    }

    private static long now() {
        Minecraft mc = Minecraft.getInstance();
        return mc.level == null ? 0L : mc.level.getGameTime();
    }

    public static void later(int ticks, Runnable run) {
        JOBS.add(new Job(now() + ticks, run));
    }

    public static void laugh(UUID who) {
        LAUGHING.put(who, new long[]{now(), now() + LONG});
    }

    /** The laugh of the day: as long as the recording. */
    public static void long_(UUID who, int ticks) {
        LAUGHING.put(who, new long[]{now(), now() + ticks});
    }

    /** 0-1. */
    public static float laughing(UUID who, float partial) {
        long[] l = LAUGHING.get(who);
        if (l == null) {
            return 0.0F;
        }
        float t = now() + partial;
        return Mth.clamp((t - l[0]) / 4.0F, 0.0F, 1.0F) * Mth.clamp((l[1] - t) / 8.0F, 0.0F, 1.0F);
    }

    /** The bow tie turns while he laughs. */
    public static float spin(UUID who, float partial) {
        long[] l = LAUGHING.get(who);
        if (l == null) {
            return 0.0F;
        }
        float t = now() + partial - l[0];
        float all = l[1] - l[0];
        if (t < 0.0F || t > all) {
            return 0.0F;
        }
        // it stops where it was: whole turns, slower and slower
        float k = t / all;
        return -Mth.TWO_PI * 5.0F * (1.0F - (1.0F - k) * (1.0F - k));
    }

    /** How big the last piece of the costume is now. */
    public static float pop(UUID who, float partial) {
        long[] p = PIECES.get(who);
        if (p == null) {
            return 1.0F;
        }
        float t = now() + partial - p[1];
        if (t < 0.0F) {
            return 0.0F;
        }
        if (t >= POP) {
            return 1.0F;
        }
        float k = t / POP;
        return 1.0F + 2.3F * (k - 1.0F) * (k - 1.0F) * (k - 1.0F) + 1.3F * (k - 1.0F) * (k - 1.0F);
    }

    public static void burst(UUID who) {
        Minecraft mc = Minecraft.getInstance();
        Player p = mc.level == null ? null : mc.level.getPlayerByUUID(who);
        if (p != null && p != mc.player) {
            confetti(mc.level, p.position().add(0.0, 1.2, 0.0), 80, 0.4);
        }
    }

    public static void party() {
        partyTo = now() + 200;
    }

    public static void tick(Minecraft mc) {
        ClientLevel level = mc.level;
        long now = now();
        for (Iterator<Job> it = JOBS.iterator(); it.hasNext(); ) {
            Job j = it.next();
            if (now >= j.at) {
                it.remove();
                j.run.run();
                break;
            }
        }
        LAUGHING.values().removeIf(l -> now > l[1] || now < l[0]);
        RandomSource r = level.getRandom();
        for (Player p : level.players()) {
            pieces(level, p, now);
            if (LAUGHING.containsKey(p.getUUID()) && !p.isInvisible() && (p != mc.player || !mc.options.getCameraType().isFirstPerson()) && now % 4 == 0) {
                Vec3 mouth = p.getEyePosition().add(p.getLookAngle().scale(0.45)).add(0.0, -0.1, 0.0);
                Vec3 look = p.getLookAngle();
                level.addParticle(ModParticles.HA, mouth.x, mouth.y, mouth.z, look.x * 0.05 + (r.nextDouble() - 0.5) * 0.06, 0.05 + r.nextDouble() * 0.04, look.z * 0.05 + (r.nextDouble() - 0.5) * 0.06);
            }
        }
        if (now < partyTo && mc.player != null && now % 2 == 0) {
            for (int i = 0; i < 3; i++) {
                double a = r.nextDouble() * Math.PI * 2.0;
                double d = 2.5 + r.nextDouble() * 6.0;
                level.addParticle(ModParticles.CONFETTI, mc.player.getX() + Math.cos(a) * d, mc.player.getY() + 5.0 + r.nextDouble() * 3.0, mc.player.getZ() + Math.sin(a) * d, 0.0, -0.05, 0.0);
            }
        }
    }

    /** Has he got one more piece since the last tick? */
    private static void pieces(ClientLevel level, Player p, long now) {
        int n = ClientMatch.pieces(p.getUUID());
        long[] had = PIECES.get(p.getUUID());
        if (had == null) {
            PIECES.put(p.getUUID(), new long[]{n, now - 100});
            return;
        }
        if (n != had[0]) {
            boolean more = n > had[0];
            had[0] = n;
            had[1] = more ? now + POP_AT : now - 100;
        }
        if (now == had[1]) {
            level.playLocalSound(p.getX(), p.getEyeY(), p.getZ(), com.chiride.ModSounds.HONK, SoundSource.PLAYERS, 1.0F, 0.95F + level.getRandom().nextFloat() * 0.15F, false);
            if (p != Minecraft.getInstance().player || !Minecraft.getInstance().options.getCameraType().isFirstPerson()) {
                confetti(level, p.position().add(0.0, 1.3, 0.0), 16, 0.22);
            }
        }
    }

    private static void confetti(ClientLevel level, Vec3 at, int n, double speed) {
        RandomSource r = level.getRandom();
        ParticleOptions c = ModParticles.CONFETTI;
        for (int i = 0; i < n; i++) {
            level.addParticle(c, at.x, at.y, at.z, (r.nextDouble() - 0.5) * 2.0 * speed, r.nextDouble() * speed * 1.4, (r.nextDouble() - 0.5) * 2.0 * speed);
        }
    }
}
