package com.tsunami.client.fx;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.tsunami.client.fx.FxClient.Effect;
import com.tsunami.client.hud.ScreenFx;
import com.tsunami.client.render.AnimModel;
import com.tsunami.client.render.AnimState;
import com.tsunami.client.render.Beams;
import com.tsunami.client.wave.TitanView;
import com.tsunami.element.Element;
import com.tsunami.net.Net;
import com.tsunami.util.Fx;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/**
 * The effects of the four elements of version 1.1 (see {@link Fx}): lightning arcs and strikes, the tornado,
 * the quicksand, the sandworm bursting out of the ground, the pool of molten gold and the Midas touch, the
 * cube of glitch that deletes what is in it, the black hole collapsing, the glitch's puffs of pixels; the flash
 * and the lag go to the screen.
 */
final class ElementFx {
    private ElementFx() {
    }

    private static final int STORM = 0x7FDBFF;
    private static final int SAND = 0xE2B866;
    private static final int GOLD = 0xFFC93A;
    private static final int MAGENTA = 0xFF2BD6;
    private static final int CYAN = 0x16F2FF;

    private static final AnimState WORM = new AnimState();

    // ------------------------------------------------------------------ receiving

    static void receive(Minecraft mc, ClientLevel level, Net.Fx fx, long now) {
        switch (fx.kind()) {
            case Fx.ARC -> {
                FxClient.ACTIVE.add(new Effect(fx, now, 7));
                RandomSource r = level.getRandom();
                for (int i = 0; i < 6; i++) {
                    level.addParticle(ParticleTypes.ELECTRIC_SPARK, fx.x2(), fx.y2(), fx.z2(), (r.nextDouble() - 0.5) * 0.6, r.nextDouble() * 0.4,
                            (r.nextDouble() - 0.5) * 0.6);
                }
            }
            case Fx.STRIKE, Fx.QUICKSAND, Fx.GOLD_POOL, Fx.DELETE, Fx.WORM ->
                    FxClient.ACTIVE.add(new Effect(fx, now, (int) fx.y2() + (int) fx.z2() + 14));
            // other = the ticks it travels
            case Fx.TORNADO -> FxClient.ACTIVE.add(new Effect(fx, now, Math.max(1, fx.other()) + 14));
            case Fx.MIDAS -> FxClient.ACTIVE.add(new Effect(fx, now, fx.value() >= 10.0F ? 12 : 6));
            case Fx.COLLAPSE -> FxClient.ACTIVE.add(new Effect(fx, now, 26));
            case Fx.GLITCH_PUFF -> {
                FxClient.ACTIVE.add(new Effect(fx, now, 10));
                RandomSource r = level.getRandom();
                double w = Math.max(0.6, fx.x2());
                double h = Math.max(1.0, fx.y2());
                for (int i = 0; i < 36; i++) {
                    level.addParticle(FxClient.GLITCH, fx.x() + (r.nextDouble() - 0.5) * w, fx.y() + r.nextDouble() * h, fx.z() + (r.nextDouble() - 0.5) * w,
                            0, 0, 0);
                }
                for (int i = 0; i < 4; i++) {
                    level.addParticle(ParticleTypes.ELECTRIC_SPARK, fx.x() + (r.nextDouble() - 0.5) * w, fx.y() + r.nextDouble() * h,
                            fx.z() + (r.nextDouble() - 0.5) * w, 0, 0, 0);
                }
            }
            case Fx.LAG -> {
                if (mc.player != null && fx.entity() == mc.player.getId()) {
                    ScreenFx.lag(Math.max(1, fx.other()));
                }
            }
            case Fx.FLASH -> {
                // only who can see where it comes from (or is told to) is blinded
                ScreenFx.flash(Mth.clamp(fx.value(), 0.0F, 1.0F));
            }
            default -> {
            }
        }
    }

    // ------------------------------------------------------------------ particles

    static void tick(ClientLevel level, Effect f, int age) {
        RandomSource r = level.getRandom();
        switch (f.kind) {
            case Fx.STRIKE -> {
                int t = age - f.delay();
                float rad = f.radius();
                if (t < 0 && age % 2 == 0) {
                    double a = r.nextDouble() * Math.PI * 2;
                    level.addParticle(ParticleTypes.ELECTRIC_SPARK, f.a.x + Math.cos(a) * rad, f.a.y + 0.15, f.a.z + Math.sin(a) * rad, 0, 0.08, 0);
                }
                if (t == 0) {
                    for (int i = 0; i < 24; i++) {
                        double a = r.nextDouble() * Math.PI * 2;
                        double d = r.nextDouble() * rad;
                        level.addParticle(ParticleTypes.ELECTRIC_SPARK, f.a.x + Math.cos(a) * d, f.a.y + 0.2, f.a.z + Math.sin(a) * d,
                                Math.cos(a) * 0.3, 0.3 + r.nextDouble() * 0.3, Math.sin(a) * 0.3);
                    }
                    level.addParticle(net.minecraft.core.particles.ColorParticleOption.create(ParticleTypes.FLASH, 0xFFE8FBFF), f.a.x, f.a.y + 1.0, f.a.z, 0, 0, 0);
                }
            }
            case Fx.TORNADO -> {
                int dur = f.life - 14;
                if (age > dur) {
                    return;
                }
                Vec3 c = tornadoAt(f, age, dur);
                float rad = f.value;
                for (int i = 0; i < 5; i++) {
                    double hgt = r.nextDouble() * 9.0;
                    double rr = rad * (0.3 + 0.7 * hgt / 9.0);
                    double a = r.nextDouble() * Math.PI * 2;
                    double px = c.x + Math.cos(a) * rr;
                    double pz = c.z + Math.sin(a) * rr;
                    // round and up: the wind of the funnel
                    level.addParticle(i % 2 == 0 ? ParticleTypes.CLOUD : ParticleTypes.POOF, px, c.y + hgt, pz, -Math.sin(a) * 0.35, 0.12,
                            Math.cos(a) * 0.35);
                }
                // the ground it tears up
                BlockPos below = BlockPos.containing(c.x, c.y - 0.5, c.z);
                var ground = level.getBlockState(below);
                if (!ground.isAir()) {
                    for (int i = 0; i < 3; i++) {
                        double a = r.nextDouble() * Math.PI * 2;
                        level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, ground), c.x + Math.cos(a) * rad * 0.6, c.y + 0.2,
                                c.z + Math.sin(a) * rad * 0.6, -Math.sin(a) * 0.4, 0.4, Math.cos(a) * 0.4);
                    }
                }
                if (age % 9 == 0) {
                    level.addParticle(ParticleTypes.ELECTRIC_SPARK, c.x, c.y + 6.0 + r.nextDouble() * 3.0, c.z, 0, 0, 0);
                }
            }
            case Fx.QUICKSAND -> {
                int t = age - f.delay();
                if (t < 0 || t > f.duration()) {
                    return;
                }
                float rad = f.radius();
                for (int i = 0; i < 4; i++) {
                    double a = r.nextDouble() * Math.PI * 2;
                    double d = rad * (0.3 + 0.7 * r.nextDouble());
                    double px = f.a.x + Math.cos(a) * d;
                    double pz = f.a.z + Math.sin(a) * d;
                    // inwards and round
                    level.addParticle(FxClient.SAND, px, f.a.y + 0.15, pz, 0, 0, 0);
                    level.addParticle(ParticleTypes.POOF, px, f.a.y + 0.05, pz, (f.a.x - px) * 0.04 - Math.sin(a) * 0.06, 0.0,
                            (f.a.z - pz) * 0.04 + Math.cos(a) * 0.06);
                }
            }
            case Fx.WORM -> {
                int t = age - f.delay();
                float rad = f.radius();
                if (t < 0) {
                    // the ground shakes and cracks before it comes out
                    for (int i = 0; i < 3; i++) {
                        double a = r.nextDouble() * Math.PI * 2;
                        double d = Math.sqrt(r.nextDouble()) * rad;
                        level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SAND.defaultBlockState()), f.a.x + Math.cos(a) * d,
                                f.a.y + 0.1, f.a.z + Math.sin(a) * d, 0, 0.2, 0);
                    }
                } else if (t == 0) {
                    for (int i = 0; i < 60; i++) {
                        double a = r.nextDouble() * Math.PI * 2;
                        double d = r.nextDouble() * rad;
                        level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SAND.defaultBlockState()), f.a.x + Math.cos(a) * d,
                                f.a.y + 0.3, f.a.z + Math.sin(a) * d, Math.cos(a) * 0.5, 0.6 + r.nextDouble() * 0.6, Math.sin(a) * 0.5);
                    }
                    for (int i = 0; i < 16; i++) {
                        double a = r.nextDouble() * Math.PI * 2;
                        level.addParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE, f.a.x + Math.cos(a) * rad, f.a.y + 0.5, f.a.z + Math.sin(a) * rad,
                                Math.cos(a) * 0.05, 0.08, Math.sin(a) * 0.05);
                    }
                } else if (t < f.duration() && age % 2 == 0) {
                    // sand pouring off its body
                    double a = r.nextDouble() * Math.PI * 2;
                    level.addParticle(FxClient.SAND, f.a.x + Math.cos(a) * 1.5, f.a.y + 2.0 + r.nextDouble() * 4.0, f.a.z + Math.sin(a) * 1.5, 0, 0, 0);
                }
            }
            case Fx.GOLD_POOL -> {
                int t = age - f.delay();
                if (t < 0 || t > f.duration()) {
                    return;
                }
                float rad = f.radius();
                double a = r.nextDouble() * Math.PI * 2;
                double d = Math.sqrt(r.nextDouble()) * rad;
                level.addParticle(ParticleTypes.WAX_ON, f.a.x + Math.cos(a) * d, f.a.y + 0.2, f.a.z + Math.sin(a) * d, 0, 0.05, 0);
                if (age % 3 == 0) {
                    a = r.nextDouble() * Math.PI * 2;
                    d = Math.sqrt(r.nextDouble()) * rad;
                    level.addParticle(ParticleTypes.LAVA, f.a.x + Math.cos(a) * d, f.a.y + 0.2, f.a.z + Math.sin(a) * d, 0, 0, 0);
                }
            }
            case Fx.DELETE -> {
                int t = age - f.delay();
                float h = f.radius();
                double cy = f.a.y - 0.5 + h;
                if (t < 0 && age % 2 == 0) {
                    // pixels gather on the edges of the cube
                    double x = f.a.x + (r.nextBoolean() ? h : -h);
                    double z = f.a.z + (r.nextDouble() - 0.5) * 2.0 * h;
                    if (r.nextBoolean()) {
                        double s = x;
                        x = f.a.x + (z - f.a.z);
                        z = f.a.z + (s - f.a.x);
                    }
                    level.addParticle(FxClient.GLITCH, x, cy + (r.nextDouble() - 0.5) * 2.0 * h, z, 0, 0, 0);
                }
                if (t == 0) {
                    for (int i = 0; i < 80; i++) {
                        level.addParticle(FxClient.GLITCH, f.a.x + (r.nextDouble() - 0.5) * 2.0 * h, cy + (r.nextDouble() - 0.5) * 2.0 * h,
                                f.a.z + (r.nextDouble() - 0.5) * 2.0 * h, 0, 0, 0);
                    }
                }
            }
            case Fx.COLLAPSE -> {
                if (age == 0) {
                    for (int i = 0; i < 50; i++) {
                        double a = r.nextDouble() * Math.PI * 2;
                        double b = r.nextDouble() * Math.PI - Math.PI / 2;
                        double sp = 0.4 + r.nextDouble() * 0.8;
                        level.addParticle(ParticleTypes.REVERSE_PORTAL, f.a.x, f.a.y + 1.2, f.a.z, Math.cos(a) * Math.cos(b) * sp, Math.sin(b) * sp,
                                Math.sin(a) * Math.cos(b) * sp);
                    }
                    level.addParticle(ParticleTypes.EXPLOSION_EMITTER, f.a.x, f.a.y + 1.2, f.a.z, 0, 0, 0);
                }
            }
            default -> {
            }
        }
    }

    private static Vec3 tornadoAt(Effect f, float age, int dur) {
        return f.a.lerp(f.b, Mth.clamp(age / Math.max(1.0F, dur), 0.0F, 1.0F));
    }

    // ------------------------------------------------------------------ drawing

    static void draw(ClientLevel level, Effect f, float age, PoseStack ps, SubmitNodeCollector c, CameraRenderState camera, Vec3 cam) {
        switch (f.kind) {
            case Fx.ARC -> drawArc(f, age, ps, c, cam);
            case Fx.STRIKE -> drawStrike(f, age, ps, c, camera);
            case Fx.TORNADO -> drawTornado(f, age, ps, c);
            case Fx.QUICKSAND -> drawQuicksand(f, age, ps, c);
            case Fx.GOLD_POOL -> drawGoldPool(f, age, ps, c, camera);
            case Fx.DELETE -> drawDelete(f, age, ps, c, cam);
            case Fx.WORM -> drawWorm(level, f, age, ps, c);
            case Fx.MIDAS -> drawMidas(f, age, ps, c, cam);
            case Fx.COLLAPSE -> drawCollapse(f, age, ps, c, camera);
            case Fx.GLITCH_PUFF -> drawGlitchPuff(f, age, ps, c, camera);
            default -> {
            }
        }
    }

    /** A jagged bolt from a to b (in the pose's space, which starts at a): it flickers to a new shape every two ticks. */
    private static void drawArc(Effect f, float age, PoseStack ps, SubmitNodeCollector c, Vec3 cam) {
        float k = 1.0F - age / f.life;
        if (k <= 0.0F) {
            return;
        }
        Vec3 to = f.b.subtract(f.a);
        Vec3 eye = cam.subtract(f.a);
        double len = to.length();
        int n = Mth.clamp((int) (len / 1.2), 4, 18);
        RandomSource r = RandomSource.create(f.seed + (long) (age / 2.0F) * 977L);
        Vec3 side1 = to.cross(new Vec3(0, 1, 0));
        if (side1.lengthSqr() < 1.0E-6) {
            side1 = new Vec3(1, 0, 0);
        }
        side1 = side1.normalize();
        Vec3 side2 = to.normalize().cross(side1);
        double jag = Math.min(1.4, len * 0.12);
        Vec3 prev = Vec3.ZERO;
        int glow = ((int) (120 * k) << 24) | STORM;
        int core = ((int) (255 * k) << 24) | 0xF4FBFF;
        for (int i = 1; i <= n; i++) {
            double s = (double) i / n;
            Vec3 p = to.scale(s);
            if (i < n) {
                p = p.add(side1.scale((r.nextDouble() - 0.5) * 2.0 * jag)).add(side2.scale((r.nextDouble() - 0.5) * 2.0 * jag));
            }
            Beams.ribbonA(ps, c, FxClient.BEAM, prev, p, eye, 0.9F, glow, age * 0.3F);
            Beams.ribbonA(ps, c, FxClient.BEAM, prev, p, eye, 0.22F, core, age * 0.3F);
            // a small fork now and then
            if (i < n && r.nextInt(3) == 0) {
                Vec3 fork = p.add(side1.scale((r.nextDouble() - 0.5) * 3.0 * jag)).add(to.scale(0.08)).add(0, -0.4, 0);
                Beams.ribbonA(ps, c, FxClient.BEAM, p, fork, eye, 0.12F, core, age * 0.3F);
            }
            prev = p;
        }
    }

    /** Where a lightning will fall: a pale ring that pulses faster and faster; then a flash on the ground. */
    private static void drawStrike(Effect f, float age, PoseStack ps, SubmitNodeCollector c, CameraRenderState camera) {
        float t = age - f.delay();
        float rad = f.radius();
        if (t < 0.0F) {
            float urgency = 1.0F - (-t) / Math.max(1.0F, f.delay());
            float pulse = 0.5F + 0.5F * Mth.sin(age * (0.6F + urgency * 1.4F));
            ps.pushPose();
            ps.translate(0.0, 0.07, 0.0);
            Beams.ring(ps, c, FxClient.RING, rad * 0.15F, rad, ((int) (80 + 120 * pulse) << 24) | 0xBFE9FF, age * 0.05F, 36);
            Beams.ring(ps, c, FxClient.RING, rad * (0.9F - 0.6F * urgency), rad * (1.0F - 0.6F * urgency) + 0.15F,
                    ((int) (200 * pulse) << 24) | 0xFFFFFF, -age * 0.08F, 36);
            ps.popPose();
            // a thin thread of light from the clouds
            Beams.column(ps, c, FxClient.BEAM, 0.0F, 40.0F, 0.06F + 0.1F * urgency, ((int) (90 * urgency) << 24) | 0xDDF6FF, age * 0.2F, 6);
            return;
        }
        if (t < 8.0F) {
            float k = 1.0F - t / 8.0F;
            ps.pushPose();
            ps.translate(0.0, 0.5, 0.0);
            Beams.billboard(ps, c, FxClient.GLOW, camera.orientation, rad * (1.2F + 0.6F * (1.0F - k)), ((int) (230 * k) << 24) | 0xE8FBFF, 0.0F, true);
            ps.popPose();
            ps.pushPose();
            ps.translate(0.0, 0.08, 0.0);
            Beams.ring(ps, c, FxClient.RING, 0.0F, rad * (1.0F + (1.0F - k)), ((int) (180 * k) << 24) | STORM, 0.0F, 36);
            ps.popPose();
        }
    }

    /** The funnel: rings that spin faster lower down, leaning as it moves, and a column of wind. */
    private static void drawTornado(Effect f, float age, PoseStack ps, SubmitNodeCollector c) {
        int dur = f.life - 14;
        float fadeIn = Mth.clamp(age / 8.0F, 0.0F, 1.0F);
        float fadeOut = Mth.clamp((dur + 10 - age) / 10.0F, 0.0F, 1.0F);
        float k = fadeIn * fadeOut;
        if (k <= 0.01F) {
            return;
        }
        Vec3 p = tornadoAt(f, age, dur).subtract(f.a);
        float rad = f.value;
        float height = 10.0F * (0.4F + 0.6F * FxClient.ease(fadeIn));
        ps.pushPose();
        ps.translate(p.x, p.y, p.z);
        // it leans a little the way it goes
        Vec3 dir = f.b.subtract(f.a);
        if (dir.horizontalDistanceSqr() > 1.0E-4) {
            float yaw = (float) Math.toDegrees(Math.atan2(dir.z, dir.x));
            ps.rotateDegrees(Axis.YP, -yaw);
            ps.rotateDegrees(Axis.ZP, -8.0F);
            ps.rotateDegrees(Axis.YP, yaw);
        }
        int layers = 9;
        for (int i = 0; i < layers; i++) {
            float y0 = height * i / layers;
            float y1 = height * (i + 1) / layers;
            float r0 = rad * (0.18F + 0.82F * (float) Math.pow((double) i / layers, 1.4));
            float r1 = rad * (0.18F + 0.82F * (float) Math.pow((double) (i + 1) / layers, 1.4));
            // a wobble that climbs it
            float wob = 0.35F * Mth.sin(age * 0.35F + i * 0.9F);
            ps.pushPose();
            ps.translate(wob, 0.0, 0.25F * Mth.cos(age * 0.3F + i * 0.7F));
            int a = (int) ((150 - i * 6) * k);
            int col = f.element == Element.SABBIA ? SAND : 0xB9C6D6;
            Beams.frustum(ps, c, FxClient.BEAM, y0, y1 + 0.1F, r0, r1, (a << 24) | col, age * (0.28F - i * 0.02F), 16);
            ps.popPose();
        }
        // the debris ring at its foot
        ps.translate(0.0, 0.1, 0.0);
        Beams.ring(ps, c, FxClient.RING, rad * 0.5F, rad * 1.35F, ((int) (130 * k) << 24) | 0x8A7A66, age * 0.25F, 32);
        ps.popPose();
    }

    /** The quicksand: rings of sand turning into a dark eye. */
    private static void drawQuicksand(Effect f, float age, PoseStack ps, SubmitNodeCollector c) {
        float t = age - f.delay();
        if (t < 0.0F) {
            return;
        }
        float dur = f.duration();
        float k = Mth.clamp(t / 6.0F, 0.0F, 1.0F) * Mth.clamp((dur + 8 - t) / 8.0F, 0.0F, 1.0F);
        if (k <= 0.01F) {
            return;
        }
        float rad = f.radius() * FxClient.ease(Mth.clamp(t / 6.0F, 0.0F, 1.0F));
        ps.translate(0.0, 0.06, 0.0);
        Beams.ring(ps, c, FxClient.RING, 0.0F, rad, ((int) (170 * k) << 24) | 0xC8A060, age * 0.12F, 40);
        Beams.ring(ps, c, FxClient.RING, rad * 0.3F, rad * 0.8F, ((int) (210 * k) << 24) | 0xE8C98A, -age * 0.2F, 40);
        ps.translate(0.0, 0.01, 0.0);
        Beams.ring(ps, c, FxClient.RING, 0.0F, rad * 0.35F, ((int) (230 * k) << 24) | 0x5A3F1E, age * 0.3F, 24);
    }

    /** A pool of molten gold, with a bright rim and bubbles of light. */
    private static void drawGoldPool(Effect f, float age, PoseStack ps, SubmitNodeCollector c, CameraRenderState camera) {
        float t = age - f.delay();
        if (t < 0.0F) {
            return;
        }
        float dur = f.duration();
        float grow = FxClient.ease(Mth.clamp(t / 10.0F, 0.0F, 1.0F));
        float k = Mth.clamp((dur + 10 - t) / 10.0F, 0.0F, 1.0F);
        if (k <= 0.01F) {
            return;
        }
        float rad = f.radius() * grow;
        ps.pushPose();
        ps.translate(0.0, 0.06, 0.0);
        Beams.ring(ps, c, FxClient.RING, 0.0F, rad, ((int) (215 * k) << 24) | 0xFFA81E, age * 0.03F, 44);
        Beams.ring(ps, c, FxClient.RING, rad * 0.82F, rad * 1.04F, ((int) (240 * k) << 24) | 0xFFF2A8, -age * 0.05F, 44);
        ps.popPose();
        RandomSource r = RandomSource.create(f.seed);
        for (int i = 0; i < 7; i++) {
            double a = r.nextDouble() * Math.PI * 2;
            double d = Math.sqrt(r.nextDouble()) * rad * 0.85;
            float phase = r.nextFloat() * 6.28F;
            float b = Math.max(0.0F, Mth.sin(age * 0.25F + phase));
            ps.pushPose();
            ps.translate(Math.cos(a) * d, 0.15 + b * 0.3, Math.sin(a) * d);
            Beams.billboard(ps, c, FxClient.GLOW, camera.orientation, 0.2F + 0.35F * b, ((int) (200 * b * k) << 24) | 0xFFF0A0, 0.0F, true);
            ps.popPose();
        }
    }

    /** The cube of glitch: its edges flicker magenta and cyan while it closes; then it fills, flashes and is gone. */
    private static void drawDelete(Effect f, float age, PoseStack ps, SubmitNodeCollector c, Vec3 cam) {
        float t = age - f.delay();
        float h = f.radius();
        if (t > 10.0F) {
            return;
        }
        ps.pushPose();
        ps.translate(0.0, h - 0.5, 0.0);
        Vec3 eye = cam.subtract(f.a.add(0.0, h - 0.5, 0.0));
        if (t < 0.0F) {
            float urgency = 1.0F - (-t) / Math.max(1.0F, f.delay());
            // jumps by a pixel now and then
            int frame = (int) (age / 2.0F);
            if ((frame * 7) % 5 == 0) {
                ps.translate(((frame * 13) % 3 - 1) * 0.1F, 0.0, ((frame * 5) % 3 - 1) * 0.1F);
            }
            int col = frame % 3 == 0 ? CYAN : MAGENTA;
            int a = (int) (140 + 110 * urgency);
            edges(ps, c, eye, h, 0.12F + 0.1F * urgency, (a << 24) | col, age);
            Beams.box(ps, c, FxClient.BEAM, h, ((int) (40 + 60 * urgency) << 24) | MAGENTA, age * 0.2F);
        } else {
            float k = 1.0F - t / 10.0F;
            float s = h * (1.0F + 0.15F * Mth.sin(t * 2.0F)) * (0.3F + 0.7F * k);
            Beams.box(ps, c, FxClient.BEAM, s, ((int) (230 * k) << 24) | ((int) t % 2 == 0 ? 0xFFFFFF : MAGENTA), t * 0.5F);
            Beams.box(ps, c, FxClient.CORE, s * 0.7F, ((int) (255 * k) << 24) | 0x0A0010, 0.0F);
            edges(ps, c, eye, s, 0.3F * k, ((int) (255 * k) << 24) | CYAN, age);
        }
        ps.popPose();
    }

    private static void edges(PoseStack ps, SubmitNodeCollector c, Vec3 eye, float h, float w, int argb, float age) {
        float[][] p = {{-h, -h, -h}, {h, -h, -h}, {h, h, -h}, {-h, h, -h}, {-h, -h, h}, {h, -h, h}, {h, h, h}, {-h, h, h}};
        int[][] e = {{0, 1}, {1, 2}, {2, 3}, {3, 0}, {4, 5}, {5, 6}, {6, 7}, {7, 4}, {0, 4}, {1, 5}, {2, 6}, {3, 7}};
        for (int[] edge : e) {
            Vec3 a = new Vec3(p[edge[0]][0], p[edge[0]][1], p[edge[0]][2]);
            Vec3 b = new Vec3(p[edge[1]][0], p[edge[1]][1], p[edge[1]][2]);
            Beams.ribbonA(ps, c, FxClient.BEAM, a, b, eye, w, argb, age * 0.4F);
        }
    }

    /**
     * The sandworm of the power: the boss's own model, smaller, comes out of the ground with its mouth open at the
     * bite (the end of its "burrow"), stays up a moment, then plunges back (the start of its "burrow").
     */
    private static void drawWorm(ClientLevel level, Effect f, float age, PoseStack ps, SubmitNodeCollector c) {
        float t = age - f.delay();
        float dur = f.duration();
        if (t < -6.0F || t > dur) {
            return;
        }
        AnimModel[] m = TitanView.models(Element.SABBIA);
        float scale = 0.42F + f.radius() * 0.035F;
        if (m[0].empty) {
            // no model: a column of sand
            float k = Mth.clamp((t + 6.0F) / 6.0F, 0.0F, 1.0F) * Mth.clamp((dur - t) / 10.0F, 0.0F, 1.0F);
            Beams.column(ps, c, FxClient.BEAM, 0.0F, 7.0F * k, 1.6F, ((int) (220 * k) << 24) | SAND, age * 0.1F, 16);
            return;
        }
        // the burrow animation: 0-1 s plunges, 2.0-3.0 s comes out (bite at 2.3 s)
        float anim;
        float sink = 0.0F;
        if (t < 14.0F) {
            anim = 2.3F + t / 20.0F;
        } else if (t < dur - 20.0F) {
            anim = 3.0F;
        } else {
            anim = Mth.clamp((t - (dur - 20.0F)) / 20.0F, 0.0F, 1.0F);
            if (anim >= 0.98F) {
                sink = 1.0F;
            }
        }
        if (sink >= 1.0F) {
            return;
        }
        WORM.forced = "burrow";
        WORM.forcedTime = anim;
        WORM.ageInTicks = age;
        WORM.dying = -1.0F;
        WORM.action = 0;
        WORM.walkAnimationSpeed = 0.0F;
        WORM.scale = scale;
        WORM.yRot = 0.0F;
        WORM.xRot = 0.0F;
        WORM.element = Element.SABBIA;
        // it faces who called it
        Entity owner = level.getEntity(f.entity);
        float yaw = 0.0F;
        if (owner != null) {
            Vec3 d = owner.position().subtract(f.a);
            yaw = (float) Math.toDegrees(Math.atan2(d.z, d.x)) - 90.0F;
        }
        BlockPos at = BlockPos.containing(f.a.x, f.a.y + 1.0, f.a.z);
        int light = LightCoordsUtil.pack(Math.max(4, level.getBrightness(LightLayer.BLOCK, at)), level.getBrightness(LightLayer.SKY, at));
        ps.pushPose();
        ps.rotateDegrees(Axis.YP, 180.0F - yaw);
        ps.scale(scale, scale, scale);
        ps.scale(-1.0F, -1.0F, 1.0F);
        ps.translate(0.0F, -1.501F, 0.0F);
        c.submitModel(m[0], WORM, ps, RenderTypes.entityCutout(TitanView.texture(Element.SABBIA)), light, OverlayTexture.NO_OVERLAY,
                EntityRenderState.NO_OUTLINE);
        if (m[1] != null) {
            c.order(1).submitModel(m[1], WORM, ps, RenderTypes.entityTranslucent(TitanView.texture(Element.SABBIA)), light,
                    OverlayTexture.NO_OVERLAY, EntityRenderState.NO_OUTLINE);
        }
        if (m[2] != null && TitanView.glow(Element.SABBIA) != null) {
            c.order(2).submitModel(m[2], WORM, ps, RenderTypes.eyes(TitanView.glow(Element.SABBIA)), light, OverlayTexture.NO_OVERLAY,
                    EntityRenderState.NO_OUTLINE);
        }
        ps.popPose();
    }

    /**
     * The Midas touch. A boss's beam (value = its width): a golden ribbon with a white core. A player's touch
     * (value = the half-angle in degrees): a cone of golden light that opens from the hand.
     */
    private static void drawMidas(Effect f, float age, PoseStack ps, SubmitNodeCollector c, Vec3 cam) {
        float k = 1.0F - age / f.life;
        if (k <= 0.0F) {
            return;
        }
        Vec3 to = f.b.subtract(f.a);
        if (f.value < 10.0F) {
            Vec3 eye = cam.subtract(f.a);
            float w = f.value * (0.85F + 0.15F * Mth.sin(age * 1.7F));
            Beams.ribbonA(ps, c, FxClient.BEAM, Vec3.ZERO, to, eye, w, ((int) (200 * k) << 24) | GOLD, age * 0.4F);
            Beams.ribbonA(ps, c, FxClient.BEAM, Vec3.ZERO, to, eye, w * 0.35F, ((int) (255 * k) << 24) | 0xFFFBE6, age * 0.6F);
            return;
        }
        double len = to.length();
        if (len < 0.1) {
            return;
        }
        Vec3 dir = to.scale(1.0 / len);
        float open = FxClient.ease(Mth.clamp(age / 4.0F, 0.0F, 1.0F));
        float r1 = (float) (len * Math.tan(Math.toRadians(f.value))) * open;
        ps.pushPose();
        ps.rotate(new Quaternionf().rotationTo(0.0F, 1.0F, 0.0F, (float) dir.x, (float) dir.y, (float) dir.z));
        float reach = (float) len * open;
        Beams.frustum(ps, c, FxClient.BEAM, 0.0F, reach, 0.15F, r1, ((int) (150 * k) << 24) | GOLD, age * 0.3F, 24);
        Beams.frustum(ps, c, FxClient.BEAM, 0.0F, reach * 0.9F, 0.08F, r1 * 0.45F, ((int) (210 * k) << 24) | 0xFFF6CC, age * 0.5F, 16);
        ps.translate(0.0F, reach, 0.0F);
        Beams.ring(ps, c, FxClient.RING, r1 * 0.6F, r1 * 1.1F, ((int) (200 * k) << 24) | 0xFFE07A, age * 0.2F, 32);
        ps.popPose();
    }

    /** A player's black hole collapsing: a flash that grows and a ring of violet that runs out. */
    private static void drawCollapse(Effect f, float age, PoseStack ps, SubmitNodeCollector c, CameraRenderState camera) {
        float k = age / f.life;
        float rad = Math.max(2.0F, f.radius());
        ps.pushPose();
        ps.translate(0.0, 1.2, 0.0);
        if (age < 3.0F) {
            // first it shrinks to a point
            float s = (1.0F - age / 3.0F) * 2.5F;
            Beams.billboard(ps, c, FxClient.CORE, camera.orientation, s, 0xFF000000, 0.0F, false);
        } else {
            float b = 1.0F - k;
            Beams.billboard(ps, c, FxClient.GLOW, camera.orientation, rad * (0.4F + 1.2F * k), ((int) (240 * b) << 24) | 0xF0E4FF, 0.0F, true);
        }
        ps.popPose();
        ps.translate(0.0, 0.1, 0.0);
        float rr = rad * 1.6F * FxClient.ease(k);
        Beams.ring(ps, c, FxClient.RING, Math.max(0.0F, rr - 1.4F), rr, ((int) (220 * (1.0F - k)) << 24) | 0xB57CFF, 0.0F, 48);
    }

    /** Little squares of magenta, cyan, black and white that flicker where something glitched. */
    private static void drawGlitchPuff(Effect f, float age, PoseStack ps, SubmitNodeCollector c, CameraRenderState camera) {
        float k = 1.0F - age / f.life;
        if (k <= 0.0F) {
            return;
        }
        double w = Math.max(0.6, f.b.x);
        double h = Math.max(1.0, f.b.y);
        RandomSource r = RandomSource.create(f.seed + (long) age * 31L);
        int n = 10 + (int) (w * 2);
        for (int i = 0; i < n; i++) {
            ps.pushPose();
            ps.translate((r.nextDouble() - 0.5) * w, r.nextDouble() * h, (r.nextDouble() - 0.5) * w);
            int col = switch (r.nextInt(4)) {
                case 0 -> MAGENTA;
                case 1 -> CYAN;
                case 2 -> 0x000000;
                default -> 0xFFFFFF;
            };
            float s = 0.08F + r.nextFloat() * 0.22F;
            Beams.billboard(ps, c, FxClient.CORE, camera.orientation, s, ((int) (230 * k) << 24) | col, 0.0F, false);
            ps.popPose();
        }
    }
}
