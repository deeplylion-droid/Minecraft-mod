package com.prigioni.client.fx;

import com.mojang.blaze3d.vertex.PoseStack;
import com.prigioni.Prigioni;
import com.prigioni.client.hud.ScreenFx;
import com.prigioni.client.render.Beams;
import com.prigioni.defense.Turret;
import com.prigioni.net.Net;
import com.prigioni.util.Fx;
import com.prigioni.vehicle.Ladder;
import com.prigioni.vehicle.Vehicle;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Draws what the server says happened (util.Fx): the shots' tracers, the fire truck's water and the extinguisher's
 * foam, the camera's flash, the ring of light of a new level, and the bomb (flash, shock wave, mushroom cloud).
 */
public final class FxClient {
    private FxClient() {
    }

    public static final Identifier BEAM = Prigioni.id("textures/entity/beam.png");
    public static final Identifier WATER = Prigioni.id("textures/entity/water_jet.png");
    public static final Identifier RING = Prigioni.id("textures/entity/ring.png");
    private static final RandomSource RANDOM = RandomSource.create();

    public static final int TRACER_TICKS = 3;
    public static final int JET_TICKS = 6;
    public static final int UPGRADE_TICKS = 40;
    public static final int WAVE_TICKS = 34;
    public static final float WAVE_RADIUS = 60.0F;
    public static final int CLOUD_TICKS = 140;

    private record Tracer(int from, Vec3 start, Vec3 end, int kind, long time) {
    }

    private static final class Jet {
        final int from;
        final boolean foam;
        Vec3 end;
        long time;

        Jet(int from, boolean foam, Vec3 end, long time) {
            this.from = from;
            this.foam = foam;
            this.end = end;
            this.time = time;
        }
    }

    private record Ring(Vec3 at, float radius, long time, int ticks, int colour, boolean wave) {
    }

    private record Cloud(Vec3 at, float size, long time) {
    }

    private static final List<Tracer> TRACERS = new ArrayList<>();
    private static final List<Jet> JETS = new ArrayList<>();
    private static final List<Ring> RINGS = new ArrayList<>();
    private static final List<Cloud> CLOUDS = new ArrayList<>();

    public static void receive(Net.Fx p) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null) {
            return;
        }
        Entity e = p.entity() >= 0 ? level.getEntity(p.entity()) : null;
        Vec3 at = new Vec3(p.x(), p.y(), p.z());
        long now = level.getGameTime();
        switch (p.kind()) {
            case Fx.TRACER -> {
                int kind = Math.round(p.value());
                Vec3 start = e != null ? muzzle(e, kind, 1.0F) : at;
                TRACERS.add(new Tracer(p.entity(), start, at, kind, now));
                burst(level, ParticleTypes.CRIT, at, 6, 0.15, 0.25);
                burst(level, ParticleTypes.SMOKE, at, 3, 0.1, 0.02);
                if (e != null) {
                    burst(level, ParticleTypes.SMOKE, start, 2, 0.05, 0.02);
                }
            }
            case Fx.WATER, Fx.FOAM -> {
                boolean foam = p.kind() == Fx.FOAM;
                for (Jet j : JETS) {
                    if (j.from == p.entity() && j.foam == foam) {
                        j.end = at;
                        j.time = now;
                        return;
                    }
                }
                JETS.add(new Jet(p.entity(), foam, at, now));
            }
            case Fx.SHAKE -> Shake.add(p.value());
            case Fx.HURT -> ScreenFx.hurt(p.value());
            case Fx.FLASH -> {
                burst(level, ParticleTypes.END_ROD, at, 10, 0.2, 0.15);
                if (mc.player != null) {
                    double d = mc.player.getEyePosition().distanceTo(at);
                    if (d < 12.0) {
                        ScreenFx.flash((float) (1.0 - d / 12.0) * 0.8F, 0.7F);
                    }
                }
            }
            case Fx.UPGRADE -> {
                float r = Math.max(4.0F, p.value());
                RINGS.add(new Ring(at, r, now, UPGRADE_TICKS, 0x60D0FF, false));
                RINGS.add(new Ring(at, r * 0.6F, now + 6, UPGRADE_TICKS, 0xFFD84A, false));
                for (int i = 0; i < 70; i++) {
                    double a = RANDOM.nextDouble() * Math.PI * 2.0;
                    double rr = Math.sqrt(RANDOM.nextDouble()) * r;
                    level.addParticle(ParticleTypes.FIREWORK, at.x + Math.cos(a) * rr, at.y + 1.0 + RANDOM.nextDouble() * 6.0, at.z + Math.sin(a) * rr,
                            RANDOM.nextGaussian() * 0.05, 0.1 + RANDOM.nextDouble() * 0.15, RANDOM.nextGaussian() * 0.05);
                }
                for (int i = 0; i < 30; i++) {
                    level.addParticle(ParticleTypes.END_ROD, at.x, at.y + 1.0 + i * 0.5, at.z, RANDOM.nextGaussian() * 0.02, 0.2, RANDOM.nextGaussian() * 0.02);
                }
            }
            case Fx.NUKE -> {
                float size = Math.max(0.5F, p.value());
                RINGS.add(new Ring(at, WAVE_RADIUS * size, now, WAVE_TICKS, 0xFFE0A0, true));
                CLOUDS.add(new Cloud(at, size, now));
                for (int i = 0; i < 12; i++) {
                    level.addParticle(ParticleTypes.EXPLOSION_EMITTER, at.x + RANDOM.nextGaussian() * 4.0, at.y + RANDOM.nextDouble() * 3.0,
                            at.z + RANDOM.nextGaussian() * 4.0, 0.0, 0.0, 0.0);
                }
                if (mc.player != null) {
                    double d = mc.player.getEyePosition().distanceTo(at);
                    ScreenFx.flash((float) Mth.clamp(1.2 - d / 300.0, 0.25, 1.0), 0.95F);
                }
            }
            default -> {
            }
        }
    }

    /** Where a shooter's gun is: the turret's muzzle, a rifle at the right shoulder. */
    private static Vec3 muzzle(Entity e, int kind, float partial) {
        if (e instanceof Turret t) {
            return t.getPosition(partial).add(0.0, Turret.MUZZLE_Y, 0.0)
                    .add(Vec3.directionFromRotation(t.headPitch, t.headYaw).scale(Turret.MUZZLE_FORWARD));
        }
        float yaw = (e instanceof LivingEntity l ? l.yHeadRot : e.getYRot()) * Mth.DEG_TO_RAD;
        Vec3 look = e.getViewVector(partial);
        Vec3 right = new Vec3(-Mth.cos(yaw), 0.0, -Mth.sin(yaw));
        Minecraft mc = Minecraft.getInstance();
        if (e == mc.player && mc.options.getCameraType().isFirstPerson()) {
            return e.getEyePosition(partial).add(look.scale(0.9)).add(right.scale(0.28)).add(0.0, -0.22, 0.0);
        }
        return e.getEyePosition(partial).add(look.scale(0.8)).add(right.scale(0.34)).add(0.0, -0.3, 0.0);
    }

    /** Where the water leaves the fire truck: the nozzle on top of the ladder. */
    private static Vec3 nozzle(Entity e, float partial) {
        if (e instanceof Vehicle v) {
            double[] m = Ladder.mouth(Mth.rotLerp(partial, v.turntableO, v.turntable), Mth.lerp(partial, v.ladderO, v.ladder));
            float yaw = v.getYRot(partial) * Mth.DEG_TO_RAD;
            double fx = -Mth.sin(yaw);
            double fz = Mth.cos(yaw);
            return v.getPosition(partial).add(-fz * m[0] + fx * m[2], m[1], fx * m[0] + fz * m[2]);
        }
        return e.getPosition(partial).add(0.0, 2.0, 0.0);
    }

    private static Vec3 hand(Entity e, float partial) {
        float yaw = (e instanceof LivingEntity l ? l.yBodyRot : e.getYRot()) * Mth.DEG_TO_RAD;
        Vec3 look = e.getViewVector(partial);
        Vec3 right = new Vec3(-Mth.cos(yaw), 0.0, -Mth.sin(yaw));
        Minecraft mc = Minecraft.getInstance();
        if (e == mc.player && mc.options.getCameraType().isFirstPerson()) {
            return e.getEyePosition(partial).add(look.scale(0.8)).add(right.scale(0.3)).add(0.0, -0.3, 0.0);
        }
        return e.getEyePosition(partial).add(look.scale(0.5)).add(right.scale(0.38)).add(0.0, -0.5, 0.0);
    }

    private static void burst(ClientLevel level, ParticleOptions type, Vec3 c, int n, double spread, double speed) {
        for (int i = 0; i < n; i++) {
            level.addParticle(type, c.x + RANDOM.nextGaussian() * spread * 0.5, c.y + RANDOM.nextGaussian() * spread * 0.5,
                    c.z + RANDOM.nextGaussian() * spread * 0.5, RANDOM.nextGaussian() * speed, RANDOM.nextGaussian() * speed + speed * 0.5,
                    RANDOM.nextGaussian() * speed);
        }
    }

    public static void tick(Minecraft mc) {
        ClientLevel level = mc.level;
        if (level == null) {
            reset();
            return;
        }
        long now = level.getGameTime();
        TRACERS.removeIf(t -> now - t.time > TRACER_TICKS || now < t.time);
        for (Iterator<Jet> it = JETS.iterator(); it.hasNext(); ) {
            Jet j = it.next();
            if (now - j.time > JET_TICKS || now < j.time) {
                it.remove();
                continue;
            }
            // where it lands: splashes, or a white cloud of foam
            if (j.foam) {
                burst(level, ParticleTypes.CLOUD, j.end, 3, 0.5, 0.04);
                burst(level, ParticleTypes.POOF, j.end, 1, 0.4, 0.02);
            } else {
                burst(level, ParticleTypes.SPLASH, j.end, 8, 1.0, 0.2);
                burst(level, ParticleTypes.CLOUD, j.end.add(0.0, 0.5, 0.0), 1, 0.8, 0.03);
            }
        }
        for (Iterator<Ring> it = RINGS.iterator(); it.hasNext(); ) {
            Ring r = it.next();
            if (now - r.time > r.ticks) {
                it.remove();
            }
        }
        for (Iterator<Cloud> it = CLOUDS.iterator(); it.hasNext(); ) {
            Cloud c = it.next();
            long age = now - c.time;
            if (age > CLOUD_TICKS || age < 0) {
                it.remove();
                continue;
            }
            mushroom(level, c, age);
        }
    }

    /** The mushroom cloud: a column of smoke that rises, a ball of fire that turns to a wide grey cap. */
    private static void mushroom(ClientLevel level, Cloud c, long age) {
        float k = Math.min(1.0F, age / 60.0F);
        double top = 8.0 + 34.0 * k * c.size;
        double capR = (5.0 + 12.0 * k) * c.size;
        boolean hot = age < 50;
        int n = age < 80 ? 14 : 6;
        for (int i = 0; i < n; i++) {
            // the stem
            double h = RANDOM.nextDouble() * top;
            double sr = (1.5 + 1.5 * (1.0 - h / top)) * c.size;
            double a = RANDOM.nextDouble() * Math.PI * 2.0;
            level.addParticle(hot && RANDOM.nextInt(3) == 0 ? ParticleTypes.FLAME : ParticleTypes.CAMPFIRE_SIGNAL_SMOKE,
                    true, true, c.at.x + Math.cos(a) * sr * RANDOM.nextDouble(), c.at.y + h, c.at.z + Math.sin(a) * sr * RANDOM.nextDouble(), 0.0,
                    0.02, 0.0);
            // the cap, a flattened ball rolling outwards
            double ca = RANDOM.nextDouble() * Math.PI * 2.0;
            double cr = Math.sqrt(RANDOM.nextDouble()) * capR;
            double cy = top + (RANDOM.nextDouble() - 0.3) * capR * 0.45;
            ParticleOptions p = hot ? (RANDOM.nextBoolean() ? ParticleTypes.LAVA : ParticleTypes.LARGE_SMOKE) : ParticleTypes.CAMPFIRE_SIGNAL_SMOKE;
            level.addParticle(p, true, true, c.at.x + Math.cos(ca) * cr, c.at.y + cy, c.at.z + Math.sin(ca) * cr, Math.cos(ca) * 0.05, 0.01,
                    Math.sin(ca) * 0.05);
        }
        if (age < 30) {
            DustParticleOptions fire = new DustParticleOptions(0xFF8020, 4.0F);
            for (int i = 0; i < 10; i++) {
                double a = RANDOM.nextDouble() * Math.PI * 2.0;
                double r = RANDOM.nextDouble() * capR;
                level.addParticle(fire, true, true, c.at.x + Math.cos(a) * r, c.at.y + top * RANDOM.nextDouble(), c.at.z + Math.sin(a) * r, 0, 0, 0);
            }
        }
    }

    public static void submit(LevelRenderContext context) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || TRACERS.isEmpty() && JETS.isEmpty() && RINGS.isEmpty()) {
            return;
        }
        float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        Vec3 cam = context.levelState().cameraRenderState.pos;
        PoseStack poseStack = context.poseStack();
        long now = level.getGameTime();
        float t = (now % 24000L) + partial;
        poseStack.pushPose();
        poseStack.translate(-cam.x, -cam.y, -cam.z);
        for (Tracer tr : TRACERS) {
            float age = now - tr.time + partial;
            float k = 1.0F - Mth.clamp(age / TRACER_TICKS, 0.0F, 1.0F);
            if (k <= 0.0F) {
                continue;
            }
            Entity from = tr.from >= 0 ? level.getEntity(tr.from) : null;
            Vec3 a = from != null ? muzzle(from, tr.kind, partial) : tr.start;
            int colour = tr.kind == 1 ? 0xFF6040 : tr.kind == 2 ? 0xFFC060 : 0xFFF0A0;
            // the bullet's streak travels: the back end follows the front
            Vec3 b = tr.end;
            Vec3 tail = a.lerp(b, Mth.clamp(1.0F - k * 1.2F, 0.0F, 0.9F));
            Beams.ribbon(poseStack, context.submitNodeCollector(), BEAM, tail, b, cam, 0.07F + 0.06F * k, scale(colour, k), 0.0F);
        }
        for (Jet j : JETS) {
            Entity from = j.from >= 0 ? level.getEntity(j.from) : null;
            if (from == null) {
                continue;
            }
            Vec3 a = j.foam ? hand(from, partial) : nozzle(from, partial);
            Vec3 b = j.end;
            // an arc: falls a little in the middle
            int seg = 8;
            Vec3 prev = a;
            double drop = a.distanceTo(b) * (j.foam ? 0.05 : 0.12);
            for (int i = 1; i <= seg; i++) {
                double s = i / (double) seg;
                Vec3 q = a.lerp(b, s).add(0.0, -drop * 4.0 * s * (1.0 - s), 0.0);
                float w = (j.foam ? 0.25F : 0.4F) + (float) s * (j.foam ? 0.5F : 0.6F);
                Beams.ribbon(poseStack, context.submitNodeCollector(), WATER, prev, q, cam, w, j.foam ? 0xF0F4FF : 0xA0D0FF, t * 0.25F);
                prev = q;
            }
        }
        for (Ring r : RINGS) {
            float age = now - r.time + partial;
            if (age < 0.0F) {
                continue;
            }
            float k = Mth.clamp(age / r.ticks, 0.0F, 1.0F);
            float radius = r.radius * (r.wave ? (float) Math.sqrt(k) : k);
            float width = r.wave ? 3.0F + 4.0F * (1.0F - k) : 1.2F;
            int alpha = (int) (255 * (1.0F - k));
            poseStack.pushPose();
            poseStack.translate(r.at.x, ground(level, r.at) + 0.15, r.at.z);
            Beams.ring(poseStack, context.submitNodeCollector(), RING, Math.max(0.0F, radius - width), radius, (alpha << 24) | r.colour, t * 0.02F, 64);
            if (r.wave) {
                // the dome of the blast, a wall of light rising with the ring
                Beams.column(poseStack, context.submitNodeCollector(), BEAM, 0.0F, 6.0F * (1.0F - k), radius, ((alpha / 2) << 24) | r.colour, 0.0F,
                        48);
            }
            poseStack.popPose();
        }
        poseStack.popPose();
    }

    private static int scale(int rgb, float k) {
        int r = (int) (((rgb >> 16) & 255) * k);
        int g = (int) (((rgb >> 8) & 255) * k);
        int b = (int) ((rgb & 255) * k);
        return (r << 16) | (g << 8) | b;
    }

    private static double ground(ClientLevel level, Vec3 at) {
        BlockPos.MutableBlockPos p = BlockPos.containing(at).mutable().move(0, 3, 0);
        for (int i = 0; i < 12; i++) {
            if (!level.getBlockState(p.below()).getCollisionShape(level, p.below()).isEmpty() && level.getBlockState(p).getCollisionShape(level, p).isEmpty()) {
                return p.getY();
            }
            p.move(0, -1, 0);
        }
        return at.y;
    }

    public static void reset() {
        TRACERS.clear();
        JETS.clear();
        RINGS.clear();
        CLOUDS.clear();
    }
}
