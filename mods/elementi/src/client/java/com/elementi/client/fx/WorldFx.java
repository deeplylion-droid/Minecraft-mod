package com.elementi.client.fx;

import com.elementi.Elementi;
import com.elementi.ModParticles;
import com.elementi.element.Element;
import com.elementi.net.Fx;
import com.elementi.net.Net;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** The effects of the powers in the world: arcs of lightning, whirls and rings of wind, bursts, showers. */
public final class WorldFx {
    private WorldFx() {
    }

    private static final RenderType ARC = RenderTypes.eyes(Elementi.id("textures/entity/arco.png"));
    private static final RenderType WIND = RenderTypes.entityTranslucent(Elementi.id("textures/entity/raffica.png"));

    private static final int ARC_TICKS = 7;
    private static final int GUST_TICKS = 15;
    private static final int RING_TICKS = 11;

    private static final class One {
        int kind;
        Vec3 from;
        Vec3 to;
        float size;
        long at;
        int seed;
        int life;
    }

    /** Something that goes on falling on somebody for a while. */
    private static final class Shower {
        int who;
        int left;
    }

    private static final List<One> ALL = new ArrayList<>();
    private static final List<Shower> SHOWERS = new ArrayList<>();

    public static void reset() {
        ALL.clear();
        SHOWERS.clear();
    }

    private static @Nullable Entity entity(ClientLevel level, int id) {
        return id < 0 ? null : level.getEntity(id);
    }

    /** Particles are not created in front of one's own eyes. */
    private static void add(ClientLevel level, ParticleOptions what, double x, double y, double z, double vx, double vy, double vz) {
        if (Minecraft.getInstance().gameRenderer.mainCamera().position().distanceToSqr(x, y, z) > 1.4) {
            level.addParticle(what, x, y, z, vx, vy, vz);
        }
    }

    public static void show(Net.Show s) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null) {
            return;
        }
        RandomSource r = level.getRandom();
        Vec3 from = new Vec3(s.x(), s.y(), s.z());
        Vec3 to = new Vec3(s.tx(), s.ty(), s.tz());
        Entity who = entity(level, s.who());
        boolean me = who == mc.player && who != null;
        Vec3 eye = mc.gameRenderer.mainCamera().position();
        switch (s.kind()) {
            case Fx.ARC -> {
                one(level, s, from, to, ARC_TICKS);
                for (int i = 0; i < 6; i++) {
                    add(level, ModParticles.SPARK, to.x + spread(r, 0.4), to.y + spread(r, 0.5), to.z + spread(r, 0.4), spread(r, 0.15), spread(r, 0.15), spread(r, 0.15));
                }
                if (s.size() >= 1.0F && eye.distanceToSqr(from) < 400.0) {
                    Shake.start(me ? 0.35F : 0.15F, 5);
                }
            }
            case Fx.GUST -> {
                one(level, s, from, to, GUST_TICKS);
                Vec3 d = to.subtract(from);
                for (int i = 0; i < 16; i++) {
                    double t = r.nextDouble();
                    add(level, ModParticles.PUFF, from.x + d.x * t + spread(r, 0.6), from.y + d.y * t + spread(r, 0.6), from.z + d.z * t + spread(r, 0.6), d.x * 0.03, 0.12, d.z * 0.03);
                }
                ground(level, to.y - from.y > 1.0 && Math.abs(d.x) + Math.abs(d.z) < 0.5 ? from : to, 14, 0.35);
            }
            case Fx.RING -> {
                one(level, s, from.add(0, 0.9, 0), to, RING_TICKS);
                for (int i = 0; i < 40; i++) {
                    double a = r.nextDouble() * Mth.TWO_PI;
                    add(level, ModParticles.PUFF, from.x + Math.cos(a) * 0.8, from.y + 0.3 + r.nextDouble() * 1.2, from.z + Math.sin(a) * 0.8, Math.cos(a) * 0.55, spread(r, 0.05), Math.sin(a) * 0.55);
                }
                if (eye.distanceToSqr(from) < 200.0) {
                    Shake.start(0.4F, 6);
                }
            }
            case Fx.AIR_JUMP -> {
                for (int i = 0; i < 14; i++) {
                    double a = i / 14.0 * Mth.TWO_PI;
                    add(level, ModParticles.PUFF, from.x + Math.cos(a) * 0.35, from.y + 0.05, from.z + Math.sin(a) * 0.35, Math.cos(a) * 0.16, -0.05, Math.sin(a) * 0.16);
                }
            }
            case Fx.COOKED -> {
                Vec3 c = me && mc.options.getCameraType().isFirstPerson() ? eye.add(mc.player.getLookAngle().scale(1.6)).add(0, -0.4, 0) : who != null && from.distanceToSqr(who.position()) < 0.1
                        ? who.position().add(Vec3.directionFromRotation(0, who.getYRot()).scale(0.5)).add(0, 1.0, 0) : from.add(0, 0.25, 0);
                for (int i = 0; i < 18; i++) {
                    add(level, i % 3 == 0 ? ParticleTypes.FLAME : i % 3 == 1 ? ModParticles.EMBER : ParticleTypes.SMOKE, c.x + spread(r, 0.25), c.y + spread(r, 0.15), c.z + spread(r, 0.25),
                            spread(r, 0.02), 0.03 + r.nextDouble() * 0.04, spread(r, 0.02));
                }
            }
            case Fx.DASH -> {
                for (int i = 0; i < 3; i++) {
                    One o = one(level, s, from.add(spread(r, 0.3), spread(r, 0.6), spread(r, 0.3)), to.add(spread(r, 0.3), spread(r, 0.6), spread(r, 0.3)), ARC_TICKS + 4);
                    o.kind = Fx.ARC;
                    o.seed += i * 77;
                }
                Vec3 d = to.subtract(from);
                for (int i = 0; i < 30; i++) {
                    double t = r.nextDouble();
                    add(level, ModParticles.SPARK, from.x + d.x * t + spread(r, 0.4), from.y + d.y * t + spread(r, 0.8), from.z + d.z * t + spread(r, 0.4), spread(r, 0.05), spread(r, 0.05), spread(r, 0.05));
                }
                if (me) {
                    Shake.start(0.6F, 6);
                }
            }
            case Fx.SHOWER -> {
                Shower w = new Shower();
                w.who = s.who();
                w.left = 34;
                SHOWERS.add(w);
            }
            case Fx.SHOCK -> {
                double high = who == null ? 1.6 : who.getBbHeight();
                for (int i = 0; i < 14 * s.size(); i++) {
                    add(level, ModParticles.SPARK, from.x + spread(r, 0.5), from.y + r.nextDouble() * high, from.z + spread(r, 0.5), spread(r, 0.12), spread(r, 0.12), spread(r, 0.12));
                }
                if (me) {
                    Shake.start(0.9F * s.size(), 8);
                    com.elementi.client.hud.ScreenFx.flash(Element.FULMINE);
                }
            }
            case Fx.FIRE_BURST -> {
                add(level, ParticleTypes.EXPLOSION, from.x, from.y, from.z, 0, 0, 0);
                for (int i = 0; i < 34; i++) {
                    double a = r.nextDouble() * Mth.TWO_PI;
                    double v = 0.05 + r.nextDouble() * 0.22;
                    add(level, i % 4 == 0 ? ParticleTypes.LARGE_SMOKE : i % 2 == 0 ? ModParticles.EMBER : ParticleTypes.FLAME, from.x + spread(r, 0.2), from.y + spread(r, 0.2), from.z + spread(r, 0.2),
                            Math.cos(a) * v, 0.02 + r.nextDouble() * 0.16, Math.sin(a) * v);
                }
                if (eye.distanceToSqr(from) < 80.0) {
                    Shake.start(0.4F, 6);
                }
            }
            case Fx.GAS_BOOM -> {
                add(level, ParticleTypes.EXPLOSION_EMITTER, from.x, from.y, from.z, 0, 0, 0);
                for (int i = 0; i < 70; i++) {
                    double a = r.nextDouble() * Mth.TWO_PI;
                    double v = 0.1 + r.nextDouble() * 0.35;
                    add(level, i % 3 == 0 ? ModParticles.GAS : i % 3 == 1 ? ParticleTypes.FLAME : ParticleTypes.LARGE_SMOKE, from.x + spread(r, 1.0), from.y + spread(r, 0.6), from.z + spread(r, 1.0),
                            Math.cos(a) * v, r.nextDouble() * 0.22, Math.sin(a) * v);
                }
                double far = Math.sqrt(eye.distanceToSqr(from));
                if (far < 26.0) {
                    Shake.start((float) (2.0 * (1.0 - far / 30.0)), 16);
                }
            }
            case Fx.FART -> {
                Vec3 back = who == null ? Vec3.ZERO : Vec3.directionFromRotation(0.0F, who instanceof net.minecraft.world.entity.LivingEntity l ? l.yBodyRot : who.getYRot()).scale(-1.0);
                for (int i = 0; i < 26 * s.size(); i++) {
                    double v = 0.05 + r.nextDouble() * 0.2;
                    add(level, ModParticles.GAS, from.x + back.x * 0.35 + spread(r, 0.12), from.y + 0.75 + spread(r, 0.1), from.z + back.z * 0.35 + spread(r, 0.12),
                            back.x * v + spread(r, 0.05), (s.size() > 1.2F ? -0.12 : 0.0) + spread(r, 0.05), back.z * v + spread(r, 0.05));
                }
                if (s.size() > 1.2F) {
                    ground(level, from, 12, 0.5);
                }
                if (me) {
                    Shake.start(0.7F * s.size(), 9);
                }
            }
            case Fx.EARTH -> {
                ground(level, from, 26, s.size());
                if (eye.distanceToSqr(from) < 260.0) {
                    Shake.start(me ? 0.8F : 0.5F, 12);
                }
            }
            default -> {
            }
        }
    }

    private static double spread(RandomSource r, double wide) {
        return (r.nextDouble() - 0.5) * 2.0 * wide;
    }

    /** Bits of the ground that jump up. */
    private static void ground(ClientLevel level, Vec3 at, int n, double wide) {
        BlockPos below = BlockPos.containing(at.x, at.y - 0.4, at.z);
        BlockState s = level.getBlockState(below);
        if (s.isAir()) {
            return;
        }
        ParticleOptions bits = new BlockParticleOption(ParticleTypes.BLOCK, s.getFluidState().isEmpty() ? s : Blocks.PACKED_ICE.defaultBlockState());
        RandomSource r = level.getRandom();
        for (int i = 0; i < n; i++) {
            add(level, bits, at.x + spread(r, wide), at.y + 0.1, at.z + spread(r, wide), spread(r, 0.1), 0.15 + r.nextDouble() * 0.15, spread(r, 0.1));
        }
    }

    private static One one(ClientLevel level, Net.Show s, Vec3 from, Vec3 to, int life) {
        One o = new One();
        o.kind = s.kind();
        o.from = from;
        o.to = to;
        o.size = s.size();
        o.at = level.getGameTime();
        o.seed = level.getRandom().nextInt(100000);
        o.life = life;
        ALL.add(o);
        return o;
    }

    public static void tick(Minecraft mc) {
        ClientLevel level = mc.level;
        long now = level.getGameTime();
        ALL.removeIf(o -> now - o.at > o.life || now < o.at);
        RandomSource r = level.getRandom();
        for (Iterator<Shower> it = SHOWERS.iterator(); it.hasNext(); ) {
            Shower w = it.next();
            Entity e = entity(level, w.who);
            if (e == null || --w.left <= 0) {
                it.remove();
                continue;
            }
            boolean own = e == mc.player && mc.options.getCameraType().isFirstPerson();
            for (int i = 0; i < 7; i++) {
                double a = r.nextDouble() * Mth.TWO_PI;
                double q = own ? 0.7 + r.nextDouble() * 0.5 : r.nextDouble() * 0.45;
                level.addParticle(ModParticles.DROP, e.getX() + Math.cos(a) * q, e.getY() + e.getBbHeight() + 0.7 + r.nextDouble() * 0.3, e.getZ() + Math.sin(a) * q, 0.0, -0.25, 0.0);
            }
            if (w.left % 3 == 0) {
                level.addParticle(ParticleTypes.SPLASH, e.getX() + spread(r, 0.5), e.getY() + 0.1, e.getZ() + spread(r, 0.5), 0.0, 0.0, 0.0);
                add(level, ParticleTypes.CLOUD, e.getX() + spread(r, 0.4), e.getY() + e.getBbHeight() + 1.05, e.getZ() + spread(r, 0.4), 0.0, 0.0, 0.0);
            }
        }
    }

    // ------------------------------------------------------------------ drawing

    public static void submit(LevelRenderContext context) {
        Minecraft mc = Minecraft.getInstance();
        if (ALL.isEmpty() || mc.level == null) {
            return;
        }
        Vec3 cam = context.levelState().cameraRenderState.pos;
        float now = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        long time = mc.level.getGameTime();
        for (One o : List.copyOf(ALL)) {
            float age = time - o.at + now;
            if (o.kind == Fx.ARC) {
                context.submitNodeCollector().submitCustomGeometry(context.poseStack(), ARC, (pose, buffer) -> arc(pose, buffer, o, cam, age));
            } else if (o.kind == Fx.GUST) {
                context.submitNodeCollector().submitCustomGeometry(context.poseStack(), WIND, (pose, buffer) -> gust(pose, buffer, o, cam, age));
            } else if (o.kind == Fx.RING) {
                context.submitNodeCollector().submitCustomGeometry(context.poseStack(), WIND, (pose, buffer) -> ring(pose, buffer, o, cam, age));
            }
        }
    }

    private static float hash(int i) {
        int h = i * 374761393;
        h = (h ^ h >>> 13) * 1274126177;
        return ((h ^ h >>> 16) & 0xFFFF) / 65536.0F;
    }

    /** A jagged line that changes its path every two ticks, always turned towards the eyes. */
    private static void arc(PoseStack.Pose pose, VertexConsumer buffer, One o, Vec3 cam, float age) {
        float fade = Mth.clamp(1.0F - age / o.life, 0.0F, 1.0F);
        if (fade <= 0.0F) {
            return;
        }
        Vec3 d = o.to.subtract(o.from);
        double length = d.length();
        if (length < 0.05) {
            return;
        }
        Vec3 dir = d.scale(1.0 / length);
        Vec3 side = Math.abs(dir.y) > 0.95 ? new Vec3(1, 0, 0) : dir.cross(new Vec3(0, 1, 0)).normalize();
        Vec3 up = side.cross(dir);
        int step = o.seed + (int) (age / 2.0F) * 131;
        int parts = Mth.clamp((int) (length * 1.6), 4, 44);
        for (int strand = 0; strand < 2; strand++) {
            float wide = (strand == 0 ? 0.16F : 0.075F) * (0.5F + 0.5F * o.size) * (0.6F + 0.4F * fade);
            double jag = (strand == 0 ? 0.34 : 0.62) * Math.min(1.0, length / 6.0) * (0.5 + 0.5 * o.size);
            Vec3 last = null;
            Vec3 lastEdge = null;
            for (int i = 0; i <= parts; i++) {
                float t = (float) i / parts;
                double k = Math.sin(t * Math.PI) * 0.4 + (i == 0 || i == parts ? 0.0 : 0.6);
                Vec3 p = o.from.add(d.scale(t)).add(side.scale((hash(step + strand * 991 + i * 7) - 0.5) * 2.0 * jag * k)).add(up.scale((hash(step + strand * 577 + i * 13 + 3) - 0.5) * 2.0 * jag * k));
                Vec3 view = p.subtract(cam);
                Vec3 edge = view.cross(dir).normalize().scale(wide);
                if (last != null) {
                    float u0 = (float) ((t - 1.0F / parts) * length) * 0.8F;
                    float u1 = (float) (t * length) * 0.8F;
                    int a = (int) (255 * Math.min(1.0F, fade * 1.6F));
                    quad(pose, buffer, last.subtract(lastEdge).subtract(cam), last.add(lastEdge).subtract(cam), p.add(edge).subtract(cam), p.subtract(edge).subtract(cam), u0, u1, a,
                            LightCoordsUtil.FULL_BRIGHT);
                }
                last = p;
                lastEdge = edge;
            }
        }
    }

    /** Two ribbons of wind that turn around the way from one to the other, wider and wider. */
    private static void gust(PoseStack.Pose pose, VertexConsumer buffer, One o, Vec3 cam, float age) {
        float t0 = Mth.clamp(age / o.life, 0.0F, 1.0F);
        Vec3 d = o.to.subtract(o.from);
        double length = Math.max(1.5, d.length());
        Vec3 dir = d.lengthSqr() < 1.0E-4 ? new Vec3(0, 1, 0) : d.normalize();
        Vec3 side = Math.abs(dir.y) > 0.95 ? new Vec3(1, 0, 0) : dir.cross(new Vec3(0, 1, 0)).normalize();
        Vec3 up = side.cross(dir);
        int parts = 26;
        float reach = Mth.clamp(t0 * 2.2F, 0.0F, 1.0F);
        float tail = Mth.clamp((t0 - 0.35F) * 1.6F, 0.0F, 1.0F);
        for (int s = 0; s < 3; s++) {
            Vec3 lastIn = null;
            Vec3 lastOut = null;
            for (int i = 0; i <= parts; i++) {
                float f = tail + (reach - tail) * i / parts;
                double angle = f * 9.0 + s * Math.PI * 2.0 / 3.0 + age * 0.5;
                double radius = 0.25 + f * 0.75;
                Vec3 mid = o.from.add(dir.scale(length * f));
                Vec3 out = side.scale(Math.cos(angle) * radius).add(up.scale(Math.sin(angle) * radius));
                Vec3 in = mid.add(out).subtract(dir.scale(0.17));
                Vec3 edge = mid.add(out).add(dir.scale(0.17));
                if (lastIn != null) {
                    int a = (int) (220 * (1.0F - t0) * Math.min(1.0F, Math.min(i, parts - i) / 4.0F + 0.15F));
                    float u0 = (i - 1) * 0.12F;
                    quad(pose, buffer, lastIn.subtract(cam), lastOut.subtract(cam), edge.subtract(cam), in.subtract(cam), u0, u0 + 0.12F, a, LightCoordsUtil.pack(15, 15));
                }
                lastIn = in;
                lastOut = edge;
            }
        }
    }

    private static void ring(PoseStack.Pose pose, VertexConsumer buffer, One o, Vec3 cam, float age) {
        float t = Mth.clamp(age / o.life, 0.0F, 1.0F);
        float ease = 1.0F - (1.0F - t) * (1.0F - t);
        int parts = 40;
        for (int band = 0; band < 3; band++) {
            float r = 0.5F + (o.size - 0.5F) * ease * (1.0F - band * 0.16F);
            float low = -0.55F + band * 0.42F;
            float high = low + 0.55F * (1.0F - 0.4F * t);
            int a = (int) (230 * (1.0F - t) * (1.0F - band * 0.2F));
            for (int i = 0; i < parts; i++) {
                double a0 = (i / (double) parts + t * 0.25 * (band % 2 == 0 ? 1 : -1)) * Mth.TWO_PI;
                double a1 = a0 + Mth.TWO_PI / parts;
                Vec3 c = o.from.subtract(cam);
                Vec3 p0 = c.add(Math.cos(a0) * r, low, Math.sin(a0) * r);
                Vec3 p1 = c.add(Math.cos(a1) * r, low, Math.sin(a1) * r);
                quad(pose, buffer, p0, p0.add(0, high - low, 0), p1.add(0, high - low, 0), p1, i * 0.3F, (i + 1) * 0.3F, a, LightCoordsUtil.pack(15, 15));
            }
        }
    }

    /** Seen from both sides. {@code a}-{@code b} is one edge, {@code d}-{@code c} the other. */
    private static void quad(PoseStack.Pose pose, VertexConsumer buffer, Vec3 a, Vec3 b, Vec3 c, Vec3 d, float u0, float u1, int alpha, int light) {
        vertex(pose, buffer, a, u0, 1.0F, alpha, light);
        vertex(pose, buffer, b, u0, 0.0F, alpha, light);
        vertex(pose, buffer, c, u1, 0.0F, alpha, light);
        vertex(pose, buffer, d, u1, 1.0F, alpha, light);
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, Vec3 p, float u, float v, int alpha, int light) {
        buffer.addVertex(pose, (float) p.x, (float) p.y, (float) p.z).setColor(255, 255, 255, alpha).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
                .setNormal(pose, 0.0F, 1.0F, 0.0F);
    }
}
