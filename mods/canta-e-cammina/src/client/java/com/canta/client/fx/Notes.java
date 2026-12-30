package com.canta.client.fx;

import com.canta.ModParticles;
import com.canta.client.ClientShow;
import com.canta.client.particle.TomatoParticle;
import java.util.List;
import java.util.Random;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** The music that can be seen: notes from the singer's mouth, a few round everybody who may walk, petals for the applause, tomatoes for the boos. */
public final class Notes {
    private Notes() {
    }

    /** Notes nearer than this to the eyes would fill the screen. */
    private static final double NEAR = 1.6;
    private static final Random RANDOM = new Random();

    private static @Nullable UUID petals;
    private static int petalsLeft;
    /** Tomatoes in one round of boos, one every so many ticks, the first after so many. */
    private static final int TOMATOES = 11;
    private static final int EVERY = 2;
    private static final int FIRST = 9;
    /** How long she stays dirty (ticks), and how long before the end the stains begin to go. */
    private static final int DIRTY = 200;
    private static final int GOING = 40;
    private static @Nullable UUID target;
    private static int booed = Integer.MAX_VALUE;

    public static void petals(UUID who) {
        petals = who;
        petalsLeft = 50;
    }

    /** The audience boos: here come the tomatoes. */
    public static void tomatoes(UUID who) {
        target = who;
        booed = 0;
    }

    /** How dirty of tomato she is, 0-1. */
    public static float stains(UUID who, float partial) {
        float t = booed + partial - FIRST - TomatoParticle.FLIGHT;
        return !who.equals(target) || t < 0.0F ? 0.0F : Mth.clamp((DIRTY - t) / GOING, 0.0F, 1.0F);
    }

    public static void reset() {
        target = petals = null;
        petalsLeft = 0;
        booed = Integer.MAX_VALUE;
    }

    /** One tomato: half of them from the hands of those who are waiting, the others from an audience that nobody sees. */
    private static void tomato(Minecraft mc, ClientLevel level, Player singer) {
        float s = singer.getScale();
        Vec3 to = singer.position().add((RANDOM.nextDouble() - 0.5) * 0.5 * s, (0.7 + RANDOM.nextDouble() * 0.95) * s, (RANDOM.nextDouble() - 0.5) * 0.5 * s);
        Vec3 from = null;
        List<? extends Player> near = level.players().stream().filter(p -> p != singer && !p.isSpectator() && !p.isInvisible() && p.distanceToSqr(singer) < 18.0 * 18.0).toList();
        if (!near.isEmpty() && RANDOM.nextBoolean()) {
            Player p = near.get(RANDOM.nextInt(near.size()));
            from = p.getEyePosition().add(0.0, -0.25, 0.0);
            Vec3 way = to.subtract(from);
            if (way.lengthSqr() > 4.0) {
                from = from.add(way.normalize().scale(p == mc.player ? 1.2 : 0.6));
            }
        }
        if (from == null) {
            float yaw = (singer.getYHeadRot() + (RANDOM.nextFloat() - 0.5F) * 200.0F) * Mth.DEG_TO_RAD;
            double far = 5.0 + RANDOM.nextDouble() * 2.0;
            from = singer.position().add(-Mth.sin(yaw) * far, 0.8 + RANDOM.nextDouble() * 1.6, Mth.cos(yaw) * far);
        }
        level.addParticle(ModParticles.TOMATO, from.x, from.y, from.z, to.x - from.x, to.y - from.y, to.z - from.z);
    }

    private static void note(ClientLevel level, Vec3 eye, double x, double y, double z, double xd, double yd, double zd) {
        if (eye.distanceToSqr(x, y, z) > NEAR * NEAR) {
            level.addParticle(ModParticles.NOTE, x, y, z, xd, yd, zd);
        }
    }

    public static void tick(Minecraft mc) {
        ClientLevel level = mc.level;
        if (level == null) {
            return;
        }
        Vec3 eye = mc.gameRenderer.mainCamera().position();
        long time = level.getGameTime();
        if (ClientShow.counts() && ClientShow.green()) {
            for (Player p : level.players()) {
                if (p.isSpectator() || p.isInvisible() || p.distanceToSqr(eye) > 64.0 * 64.0) {
                    continue;
                }
                float s = p.getScale();
                if (ClientShow.isSinger(p.getUUID())) {
                    if (time % 2 == 0) {
                        // from the microphone, forwards and up
                        float yaw = (p.getYHeadRot() + (RANDOM.nextFloat() - 0.5F) * 70.0F) * Mth.DEG_TO_RAD;
                        double fx = -Mth.sin(yaw);
                        double fz = Mth.cos(yaw);
                        note(level, eye, p.getX() + fx * 0.5 * s, p.getY() + 1.3 * s, p.getZ() + fz * 0.5 * s, fx * 0.09, 0.045 + RANDOM.nextDouble() * 0.03, fz * 0.09);
                    }
                } else if ((time + p.getId() * 3L) % 9 == 0) {
                    double a = RANDOM.nextDouble() * Math.PI * 2.0;
                    note(level, eye, p.getX() + Math.cos(a) * 0.6 * s, p.getY() + 0.3 + RANDOM.nextDouble() * 0.9 * s, p.getZ() + Math.sin(a) * 0.6 * s, 0.0, 0.05, 0.0);
                }
            }
        }
        if (petalsLeft > 0 && petals != null) {
            petalsLeft--;
            Player p = level.getPlayerByUUID(petals);
            if (p != null) {
                for (int i = 0; i < 2; i++) {
                    level.addParticle(ParticleTypes.CHERRY_LEAVES, p.getX() + (RANDOM.nextDouble() - 0.5) * 4.0, p.getY() + 3.2 + RANDOM.nextDouble(), p.getZ() + (RANDOM.nextDouble() - 0.5) * 4.0, 0.0, 0.0, 0.0);
                }
            }
        }
        if (booed < Integer.MAX_VALUE && target != null) {
            int t = booed++ - FIRST;
            Player p = level.getPlayerByUUID(target);
            if (p != null && p != mc.player && t >= 0 && t % EVERY == 0 && t / EVERY < TOMATOES) {
                tomato(mc, level, p);
            }
            if (t > TomatoParticle.FLIGHT + DIRTY) {
                booed = Integer.MAX_VALUE;
            }
        }
    }
}
