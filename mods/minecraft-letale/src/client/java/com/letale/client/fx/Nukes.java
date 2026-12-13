package com.letale.client.fx;

import com.letale.ModSounds;
import com.letale.client.hud.Overlays;
import com.letale.client.particle.LetaleParticle;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The nuclear creeper on the client: the white flash, the fireball, the mushroom cloud that climbs
 * for seconds (seen from far away), the ring of dust along the ground, then the radioactive zone with
 * its green motes, the ash falling and the Geiger counter.
 */
public final class Nukes {
    private Nukes() {
    }

    public static @Nullable SpriteSet mushroom;
    public static @Nullable SpriteSet radiation;
    public static @Nullable SpriteSet fallout;

    private record Cloud(Vec3 at, float radius, long start) {
    }

    private record Zone(Vec3 at, float radius, long until) {
    }

    private static final List<Cloud> CLOUDS = new ArrayList<>();
    private static final List<Zone> ZONES = new ArrayList<>();
    private static int geigerWait;

    public static void reset() {
        CLOUDS.clear();
        ZONES.clear();
    }

    /** The blast at {@code at}, {@code radius} = radius of the explosion. */
    public static void explode(Vec3 at, float radius) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null) {
            return;
        }
        Camera cam = mc.gameRenderer.mainCamera();
        double d = cam.position().distanceTo(at);
        // the flash: blinding if you look at it or are close, still bright from far
        Vec3 look = Vec3.directionFromRotation(cam.xRot(), cam.yRot());
        double facing = d < 1.0E-3 ? 1.0 : look.dot(at.subtract(cam.position()).normalize());
        float near = (float) Mth.clamp(1.3 - d / (radius * 9.0), 0.0, 1.0);
        float strength = near * (float) Mth.clamp(0.45 + 0.55 * facing, 0.25, 1.0);
        if (strength > 0.02F) {
            Overlays.nuke(Math.min(1.0F, strength * 1.15F));
        }
        level.setSkyFlashTime(6);
        CLOUDS.add(new Cloud(at, radius, level.getGameTime()));
        // the fireball
        RandomSource r = level.getRandom();
        for (int i = 0; i < 46; i++) {
            Vec3 dir = new Vec3(r.nextGaussian(), Math.abs(r.nextGaussian()) * 0.7, r.nextGaussian()).normalize();
            double dist = r.nextDouble() * radius * 0.45;
            puff(level, at.add(dir.scale(dist)), dir.scale(0.08 + r.nextDouble() * 0.12), radius * (0.16F + r.nextFloat() * 0.1F), 1.003F,
                    140 + r.nextInt(80), 26, 1.0F, 0.95F, 0.7F);
        }
        for (int i = 0; i < 30; i++) {
            level.addParticle(ParticleTypes.EXPLOSION_EMITTER, true, true, at.x + r.nextGaussian() * radius * 0.4, at.y + r.nextDouble() * radius * 0.5,
                    at.z + r.nextGaussian() * radius * 0.4, 0, 0, 0);
        }
    }

    public static void zone(Vec3 at, float radius, float seconds) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        ZONES.add(new Zone(at, radius, mc.level.getGameTime() + (long) (seconds * 20.0F)));
    }

    private static void puff(ClientLevel level, Vec3 at, Vec3 v, float size, float growth, int life, int hot, float r, float g, float b) {
        if (mushroom == null) {
            return;
        }
        LetaleParticle p = new LetaleParticle(LetaleParticle.Kind.MUSHROOM, level, at.x, at.y, at.z, v.x, v.y, v.z, mushroom);
        p.shape(size, growth, life).hot(hot, r, g, b);
        Minecraft.getInstance().particleEngine.add(p);
    }

    public static void tick(Minecraft mc) {
        ClientLevel level = mc.level;
        if (level == null) {
            CLOUDS.clear();
            ZONES.clear();
            return;
        }
        long now = level.getGameTime();
        RandomSource r = level.getRandom();
        for (Iterator<Cloud> it = CLOUDS.iterator(); it.hasNext(); ) {
            Cloud c = it.next();
            long t = now - c.start;
            if (t > 110 || t < 0) {
                it.remove();
                continue;
            }
            float rad = c.radius;
            // the stem climbs
            if (t < 70) {
                for (int i = 0; i < 3; i++) {
                    double a = r.nextDouble() * Mth.TWO_PI;
                    double rr = rad * (0.15 + r.nextDouble() * 0.18);
                    double y = Math.min(t * 0.55, rad * 3.2) * r.nextDouble();
                    puff(level, c.at.add(Math.cos(a) * rr, y, Math.sin(a) * rr), new Vec3(0, 0.22 + r.nextDouble() * 0.12, 0),
                            rad * (0.13F + r.nextFloat() * 0.06F), 1.002F, 220 + r.nextInt(100), 18, 1.0F, 0.6F, 0.25F);
                }
            }
            // the cap: a ring that rolls out at the top
            if (t > 8 && t < 100) {
                double top = Math.min(t * 0.5, rad * 3.4) + rad * 0.6;
                double ring = rad * (0.5 + Math.min(t, 80) * 0.018);
                for (int i = 0; i < 4; i++) {
                    double a = r.nextDouble() * Mth.TWO_PI;
                    double minor = rad * 0.45 * r.nextDouble();
                    double b = r.nextDouble() * Mth.TWO_PI;
                    double rr = ring + Math.cos(b) * minor;
                    Vec3 at = c.at.add(Math.cos(a) * rr, top + Math.sin(b) * minor, Math.sin(a) * rr);
                    Vec3 out = new Vec3(Math.cos(a), 0.0, Math.sin(a)).scale(0.04);
                    puff(level, at, out.add(0, 0.03, 0), rad * (0.2F + r.nextFloat() * 0.1F), 1.002F, 260 + r.nextInt(120), 14,
                            1.0F, 0.55F, 0.22F);
                }
            }
            // the ring of dust that runs along the ground
            if (t < 26 && mushroom != null) {
                double ring = t * rad * 0.16 + rad * 0.3;
                for (int i = 0; i < 10; i++) {
                    double a = r.nextDouble() * Mth.TWO_PI;
                    Vec3 at = c.at.add(Math.cos(a) * ring, 0.3 + r.nextDouble() * 1.2, Math.sin(a) * ring);
                    Vec3 out = new Vec3(Math.cos(a), 0.0, Math.sin(a)).scale(0.12);
                    LetaleParticle p = new LetaleParticle(LetaleParticle.Kind.MUSHROOM, level, at.x, at.y, at.z, out.x, 0.01, out.z, mushroom);
                    p.shape(rad * 0.12F, 1.006F, 70 + r.nextInt(50)).hot(0, 0.55F, 0.48F, 0.4F);
                    p.toR = 0.45F;
                    p.toG = 0.42F;
                    p.toB = 0.38F;
                    mc.particleEngine.add(p);
                }
            }
        }
        // the zones: motes, ash, the Geiger counter
        if (mc.player == null) {
            return;
        }
        Vec3 me = mc.player.position();
        float closest = 0.0F;
        for (Iterator<Zone> it = ZONES.iterator(); it.hasNext(); ) {
            Zone z = it.next();
            if (now > z.until) {
                it.remove();
                continue;
            }
            double d = me.distanceTo(z.at);
            if (d > z.radius + 32.0) {
                continue;
            }
            closest = Math.max(closest, (float) Mth.clamp(1.0 - d / (z.radius + 8.0), 0.0, 1.0));
            for (int i = 0; i < 6; i++) {
                double a = r.nextDouble() * Mth.TWO_PI;
                double rr = Math.sqrt(r.nextDouble()) * z.radius;
                Vec3 at = z.at.add(Math.cos(a) * rr, 0.0, Math.sin(a) * rr);
                if (at.distanceToSqr(me) > 24 * 24) {
                    continue;
                }
                if (at.distanceToSqr(me) < 2.2 * 2.2) {
                    continue;
                }
                int top = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, (int) Math.floor(at.x), (int) Math.floor(at.z));
                if (radiation != null && i < 3) {
                    level.addParticle(com.letale.ModParticles.RADIATION, at.x, top + r.nextDouble() * 2.5, at.z, 0, 0.01, 0);
                } else if (fallout != null) {
                    level.addParticle(com.letale.ModParticles.FALLOUT, at.x, top + 8 + r.nextDouble() * 6, at.z, 0, -0.03, 0);
                }
            }
        }
        if (closest > 0.0F && --geigerWait <= 0) {
            geigerWait = (int) Mth.lerp(closest, 34.0F, 6.0F);
            mc.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(ModSounds.GEIGER, 0.25F + 0.6F * closest,
                    0.9F + r.nextFloat() * 0.2F));
        }
    }
}
