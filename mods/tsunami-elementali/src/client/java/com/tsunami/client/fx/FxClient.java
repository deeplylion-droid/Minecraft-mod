package com.tsunami.client.fx;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.tsunami.ModParticles;
import com.tsunami.Tsunami;
import com.tsunami.block.ModBlocks;
import com.tsunami.client.hud.TsunamiHud;
import com.tsunami.client.particle.FoamParticle;
import com.tsunami.client.render.Beams;
import com.tsunami.element.Element;
import com.tsunami.net.Net;
import com.tsunami.util.Fx;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.MovingBlockRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Draws the effects the server asks for ({@link Fx}): the powers and the bosses' attacks as solid 3D
 * things (ice spikes, roots, a tree, a black hole, a ring of fire, an eruption, an acid cloud), rings
 * and portals, particles, the shaking screen, the essence picked up.
 */
public final class FxClient {
    /** Sand dust and glitch static, the particles of two elements of version 1.1. */
    static final ParticleOptions SAND = new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.FALLING_DUST,
            net.minecraft.world.level.block.Blocks.SAND.defaultBlockState());
    static final ParticleOptions GLITCH = new net.minecraft.core.particles.DustColorTransitionOptions(0xFF2BD6, 0x16F2FF, 1.2F);

    private FxClient() {
    }

    public static final Identifier GLOW = Tsunami.id("textures/entity/glow.png");
    public static final Identifier CORE = Tsunami.id("textures/entity/glow_core.png");
    public static final Identifier BEAM = Tsunami.id("textures/entity/beam.png");
    public static final Identifier RING = Tsunami.id("textures/entity/ring.png");

    /** Effects further than this from the camera are not drawn (the server sends them within 160 blocks). */
    private static final double DRAW_RANGE = 180.0;

    static final class Effect {
        final int kind;
        final int entity;
        final Element element;
        final Vec3 a;
        final Vec3 b;
        final float value;
        final long start;
        final int life;
        final long seed;

        Effect(Net.Fx fx, long start, int life) {
            this.kind = fx.kind();
            this.entity = fx.entity();
            this.element = Element.byIndex(fx.other());
            this.a = new Vec3(fx.x(), fx.y(), fx.z());
            this.b = new Vec3(fx.x2(), fx.y2(), fx.z2());
            this.value = fx.value();
            this.start = start;
            this.life = life;
            this.seed = Double.doubleToLongBits(fx.x() * 31.0 + fx.z() * 17.0 + fx.y()) ^ start * 0x9E3779B97F4A7C15L;
        }

        /** Zones: the radius, the ticks before it strikes, how long it lasts. */
        float radius() {
            return (float) this.b.x;
        }

        int delay() {
            return (int) this.b.y;
        }

        int duration() {
            return (int) this.b.z;
        }

        Element el(Element fallback) {
            return this.element == null ? fallback : this.element;
        }
    }

    static final List<Effect> ACTIVE = new ArrayList<>();

    public static void reset() {
        ACTIVE.clear();
    }

    // ------------------------------------------------------------------ receiving

    public static void receive(Net.Fx fx) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null) {
            return;
        }
        long now = level.getGameTime();
        Element e = Element.byIndex(fx.other());
        switch (fx.kind()) {
            case Fx.SHAKE -> Shake.start(fx.value(), fx.other());
            case Fx.SPLASH -> splash(level, e == null ? Element.ACQUA : e, fx.x(), fx.y(), fx.z(), fx.value());
            case Fx.ESSENCE -> {
                if (mc.player != null && fx.entity() == mc.player.getId() && e != null) {
                    TsunamiHud.essence(e, (int) fx.value());
                }
                Entity who = level.getEntity(fx.entity());
                if (who != null && e != null) {
                    for (int i = 0; i < 10; i++) {
                        double a = i * Math.PI * 2 / 10;
                        puff(level, e, who.getX() + Math.cos(a) * 0.6, who.getY() + 0.3 + i * 0.12, who.getZ() + Math.sin(a) * 0.6,
                                -Math.cos(a) * 0.02, 0.06, -Math.sin(a) * 0.02, 18, 0.25F, true);
                    }
                }
            }
            case Fx.RING -> ACTIVE.add(new Effect(fx, now, 20));
            case Fx.BLAST -> {
                ACTIVE.add(new Effect(fx, now, 14));
                splash(level, e == null ? Element.LAVA : e, fx.x(), fx.y(), fx.z(), 2.0F);
            }
            case Fx.BEAM -> ACTIVE.add(new Effect(fx, now, 10));
            case Fx.STEP -> {
                ACTIVE.add(new Effect(fx, now, 14));
                Vec3 from = new Vec3(fx.x(), fx.y(), fx.z());
                Vec3 to = new Vec3(fx.x2(), fx.y2(), fx.z2());
                for (int i = 0; i <= 24; i++) {
                    Vec3 p = from.lerp(to, i / 24.0);
                    level.addParticle(ParticleTypes.REVERSE_PORTAL, p.x, p.y, p.z, 0.0, 0.03, 0.0);
                }
                for (int i = 0; i < 6; i++) {
                    level.addParticle(ParticleTypes.SQUID_INK, from.x, from.y, from.z, (level.getRandom().nextDouble() - 0.5) * 0.2, 0.05,
                            (level.getRandom().nextDouble() - 0.5) * 0.2);
                }
            }
            case Fx.HEAL -> {
                ACTIVE.add(new Effect(fx, now, 22));
                Entity who = level.getEntity(fx.entity());
                if (who != null) {
                    for (int i = 0; i < 12; i++) {
                        level.addParticle(ParticleTypes.HAPPY_VILLAGER, who.getRandomX(0.8), who.getRandomY(), who.getRandomZ(0.8), 0, 0.05, 0);
                    }
                    level.addParticle(ParticleTypes.HEART, who.getX(), who.getY() + who.getBbHeight() + 0.3, who.getZ(), 0, 0.1, 0);
                }
            }
            case Fx.ARRIVAL -> ACTIVE.add(new Effect(fx, now, Math.max(10, (int) fx.z2()) + 8));
            case Fx.SPIKES, Fx.ROOTS, Fx.TREE, Fx.CLOUD, Fx.BLACK_HOLE, Fx.ERUPTION, Fx.SHOCKWAVE ->
                    ACTIVE.add(new Effect(fx, now, (int) fx.y2() + (int) fx.z2() + 12));
            default -> ElementFx.receive(mc, level, fx, now);
        }
    }

    // ------------------------------------------------------------------ ticking (particles)

    public static void tick(Minecraft mc) {
        ClientLevel level = mc.level;
        if (level == null) {
            ACTIVE.clear();
            return;
        }
        long now = level.getGameTime();
        Vec3 cam = mc.gameRenderer.mainCamera().position();
        Iterator<Effect> it = ACTIVE.iterator();
        while (it.hasNext()) {
            Effect f = it.next();
            int age = (int) (now - f.start);
            if (age > f.life || age < -40 || now - f.start > 1200) {
                it.remove();
                continue;
            }
            if (f.a.distanceToSqr(cam) > DRAW_RANGE * DRAW_RANGE) {
                continue;
            }
            tickParticles(level, f, age);
        }
    }

    private static void tickParticles(ClientLevel level, Effect f, int age) {
        RandomSource r = level.getRandom();
        switch (f.kind) {
            case Fx.SPIKES -> {
                int t = age - f.delay();
                if (t < 0 && age % 3 == 0) {
                    // frost spreading where they will come up
                    double a = r.nextDouble() * Math.PI * 2;
                    double d = Math.sqrt(r.nextDouble()) * f.radius();
                    level.addParticle(ParticleTypes.SNOWFLAKE, f.a.x + Math.cos(a) * d, f.a.y + 0.1, f.a.z + Math.sin(a) * d, 0, 0.02, 0);
                } else if (t == 0) {
                    BlockParticleOption ice = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.PACKED_ICE.defaultBlockState());
                    for (int i = 0; i < 30; i++) {
                        double a = r.nextDouble() * Math.PI * 2;
                        double d = Math.sqrt(r.nextDouble()) * f.radius();
                        level.addParticle(ice, f.a.x + Math.cos(a) * d, f.a.y + 0.2, f.a.z + Math.sin(a) * d, Math.cos(a) * 0.2, 0.4, Math.sin(a) * 0.2);
                        level.addParticle(ParticleTypes.SNOWFLAKE, f.a.x + Math.cos(a) * d, f.a.y + 0.5 + r.nextDouble(), f.a.z + Math.sin(a) * d, 0, 0.05,
                                0);
                    }
                } else if (t == f.duration()) {
                    BlockParticleOption ice = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.BLUE_ICE.defaultBlockState());
                    for (int i = 0; i < 40; i++) {
                        double a = r.nextDouble() * Math.PI * 2;
                        double d = Math.sqrt(r.nextDouble()) * f.radius();
                        level.addParticle(ice, f.a.x + Math.cos(a) * d, f.a.y + 0.3 + r.nextDouble() * 1.8, f.a.z + Math.sin(a) * d, 0, 0.1, 0);
                    }
                }
            }
            case Fx.ROOTS -> {
                int t = age - f.delay();
                BlockState ground = level.getBlockState(BlockPos.containing(f.a.x, f.a.y - 0.5, f.a.z));
                if (ground.isAir()) {
                    ground = Blocks.DIRT.defaultBlockState();
                }
                BlockParticleOption dirt = new BlockParticleOption(ParticleTypes.BLOCK, ground);
                if (t < 0) {
                    // the ground cracks and jumps where the roots will come out
                    for (int i = 0; i < 3; i++) {
                        double a = r.nextDouble() * Math.PI * 2;
                        double d = Math.sqrt(r.nextDouble()) * f.radius();
                        level.addParticle(dirt, f.a.x + Math.cos(a) * d, f.a.y + 0.1, f.a.z + Math.sin(a) * d, 0, 0.15, 0);
                    }
                } else if (t == 0 || t == f.duration() - 4) {
                    for (int i = 0; i < 40; i++) {
                        double a = r.nextDouble() * Math.PI * 2;
                        double d = Math.sqrt(r.nextDouble()) * f.radius() * 1.2;
                        level.addParticle(dirt, f.a.x + Math.cos(a) * d, f.a.y + 0.2, f.a.z + Math.sin(a) * d, Math.cos(a) * 0.15, 0.35, Math.sin(a) * 0.15);
                    }
                }
            }
            case Fx.TREE -> {
                int t = age - f.delay();
                if (t == 0) {
                    BlockParticleOption dirt = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.ROOTED_DIRT.defaultBlockState());
                    for (int i = 0; i < 40; i++) {
                        double a = r.nextDouble() * Math.PI * 2;
                        level.addParticle(dirt, f.a.x + Math.cos(a) * 1.2, f.a.y + 0.2, f.a.z + Math.sin(a) * 1.2, Math.cos(a) * 0.3, 0.5, Math.sin(a) * 0.3);
                    }
                }
                if (t > 4 && t % 2 == 0) {
                    level.addParticle(ParticleTypes.CHERRY_LEAVES, f.a.x + (r.nextDouble() - 0.5) * 5, f.a.y + 4.5 + r.nextDouble() * 2,
                            f.a.z + (r.nextDouble() - 0.5) * 5, 0, 0, 0);
                }
                if (t > f.duration() - 10 && t < f.duration()) {
                    for (int i = 0; i < 4; i++) {
                        level.addParticle(ParticleTypes.CHERRY_LEAVES, f.a.x + (r.nextDouble() - 0.5) * 5, f.a.y + 3.5 + r.nextDouble() * 3,
                                f.a.z + (r.nextDouble() - 0.5) * 5, 0, 0, 0);
                    }
                    level.addParticle(ParticleTypes.SPORE_BLOSSOM_AIR, f.a.x + (r.nextDouble() - 0.5) * 3, f.a.y + 1 + r.nextDouble() * 4,
                            f.a.z + (r.nextDouble() - 0.5) * 3, 0, 0, 0);
                }
            }
            case Fx.CLOUD -> {
                int t = age - f.delay();
                if (t >= 0 && t < f.duration()) {
                    for (int i = 0; i < 2; i++) {
                        double a = r.nextDouble() * Math.PI * 2;
                        double d = Math.sqrt(r.nextDouble()) * f.radius();
                        puff(level, f.el(Element.ACIDO), f.a.x + Math.cos(a) * d, f.a.y + 0.2 + r.nextDouble() * 2.0, f.a.z + Math.sin(a) * d, 0, 0.015, 0,
                                30, 0.8F, false);
                    }
                    if (t % 4 == 0) {
                        double a = r.nextDouble() * Math.PI * 2;
                        double d = Math.sqrt(r.nextDouble()) * f.radius();
                        level.addParticle(ParticleTypes.ITEM_SLIME, f.a.x + Math.cos(a) * d, f.a.y + 2.4, f.a.z + Math.sin(a) * d, 0, -0.1, 0);
                    }
                }
            }
            case Fx.BLACK_HOLE -> {
                int t = age - f.delay();
                if (t >= 0 && t < f.duration()) {
                    Vec3 c = f.a.add(0.0, 1.2, 0.0);
                    for (int i = 0; i < 3; i++) {
                        double a = r.nextDouble() * Math.PI * 2;
                        double d = f.radius() * (0.5 + r.nextDouble() * 0.6);
                        double y = (r.nextDouble() - 0.5) * 2.0;
                        double px = c.x + Math.cos(a) * d;
                        double pz = c.z + Math.sin(a) * d;
                        // inwards and round: a spiral
                        double vx = (c.x - px) * 0.08 - Math.sin(a) * 0.12;
                        double vz = (c.z - pz) * 0.08 + Math.cos(a) * 0.12;
                        gravity(puff(level, Element.VUOTO, px, c.y + y, pz, vx, -y * 0.05, vz, 24, 0.3F, true), 0.0F);
                    }
                }
                if (t == f.duration()) {
                    Vec3 c = f.a.add(0.0, 1.2, 0.0);
                    for (int i = 0; i < 30; i++) {
                        level.addParticle(ParticleTypes.REVERSE_PORTAL, c.x, c.y, c.z, (r.nextDouble() - 0.5) * 1.5, (r.nextDouble() - 0.5) * 1.5,
                                (r.nextDouble() - 0.5) * 1.5);
                    }
                }
            }
            case Fx.ERUPTION -> {
                int t = age - f.delay();
                if (t >= 0 && t < f.duration()) {
                    if (t % 3 == 0) {
                        double a = r.nextDouble() * Math.PI * 2;
                        double d = Math.sqrt(r.nextDouble()) * f.radius();
                        level.addParticle(ParticleTypes.LAVA, f.a.x + Math.cos(a) * d, f.a.y + 0.3, f.a.z + Math.sin(a) * d, 0, 0, 0);
                        level.addParticle(ParticleTypes.LARGE_SMOKE, f.a.x + Math.cos(a) * d, f.a.y + 0.5, f.a.z + Math.sin(a) * d, 0, 0.12, 0);
                    }
                    for (int j = 0; j < 5; j++) {
                        Vec3 jet = jet(f, j);
                        if (r.nextInt(3) == 0) {
                            gravity(puff(level, Element.LAVA, jet.x, f.a.y + 0.3, jet.z, (r.nextDouble() - 0.5) * 0.1, 0.5 + r.nextDouble() * 0.4,
                                    (r.nextDouble() - 0.5) * 0.1, 20, 0.35F, true), 0.06F);
                        }
                    }
                }
            }
            case Fx.SHOCKWAVE -> {
                int t = age - f.delay();
                if (t >= 0 && t <= f.duration()) {
                    float rad = shockRadius(f, t);
                    boolean fire = f.value > 0.5F;
                    BlockState ground = level.getBlockState(BlockPos.containing(f.a.x, f.a.y - 0.6, f.a.z));
                    if (ground.isAir()) {
                        ground = Blocks.DIRT.defaultBlockState();
                    }
                    BlockParticleOption dust = new BlockParticleOption(ParticleTypes.BLOCK, ground);
                    int n = (int) (rad * 1.6F) + 4;
                    for (int i = 0; i < n; i++) {
                        double a = r.nextDouble() * Math.PI * 2;
                        double x = f.a.x + Math.cos(a) * rad;
                        double z = f.a.z + Math.sin(a) * rad;
                        if (fire) {
                            level.addParticle(r.nextBoolean() ? ParticleTypes.FLAME : ParticleTypes.SMALL_FLAME, x, f.a.y + r.nextDouble() * 1.2, z, 0, 0.04, 0);
                        } else {
                            level.addParticle(dust, x, f.a.y + 0.1, z, Math.cos(a) * 0.1, 0.3, Math.sin(a) * 0.1);
                        }
                    }
                    if (!fire && t % 2 == 0) {
                        double a = r.nextDouble() * Math.PI * 2;
                        level.addParticle(ParticleTypes.POOF, f.a.x + Math.cos(a) * rad, f.a.y + 0.2, f.a.z + Math.sin(a) * rad, 0, 0.05, 0);
                    }
                }
            }
            case Fx.ARRIVAL -> {
                Element e = f.el(Element.ACQUA);
                float rr = arrivalRadius(f);
                int n = f.value > 0.5F ? 4 : 2;
                if (age < f.life - 8) {
                    for (int i = 0; i < n; i++) {
                        double a = r.nextDouble() * Math.PI * 2;
                        double d = Math.sqrt(r.nextDouble()) * rr;
                        elementParticle(level, e, f.a.x + Math.cos(a) * d, f.a.y + 0.1, f.a.z + Math.sin(a) * d, 0.12 + r.nextDouble() * 0.15);
                    }
                }
            }
            default -> ElementFx.tick(level, f, age);
        }
    }

    // ------------------------------------------------------------------ particles

    /** A puff of our foam particle, in the element's colour. */
    static FoamParticle puff(ClientLevel level, Element e, double x, double y, double z, double xd, double yd, double zd, int life, float size,
            boolean bright) {
        Particle p = Minecraft.getInstance().particleEngine.createParticle(ModParticles.FOAM, x, y, z, xd, yd, zd);
        if (p instanceof FoamParticle f) {
            int rgb = switch (e) {
                case ACQUA -> 0xEAF6FF;
                case LAVA -> 0xFFB040;
                case ACIDO -> 0xB6FF6A;
                case NATURA -> 0xC9F29B;
                case VUOTO -> 0xB57CFF;
                case TEMPESTA -> 0xBFD3E6;
                case SABBIA -> 0xE8C98A;
                case ORO -> 0xFFE07A;
                case GLITCH -> (level.getRandom().nextBoolean() ? 0xFF2BD6 : 0x16F2FF);
            };
            return f.look(rgb, bright || e == Element.LAVA || e == Element.VUOTO || e == Element.ORO || e == Element.GLITCH).shape(life, size);
        }
        return null;
    }

    private static void gravity(FoamParticle p, float g) {
        if (p != null) {
            p.gravity(g);
        }
    }

    /** One particle that says "this element" (rising). */
    static void elementParticle(ClientLevel level, Element e, double x, double y, double z, double up) {
        ParticleOptions p = switch (e) {
            case ACQUA -> ParticleTypes.SPLASH;
            case LAVA -> ParticleTypes.FLAME;
            case ACIDO -> ParticleTypes.ITEM_SLIME;
            case NATURA -> ParticleTypes.SPORE_BLOSSOM_AIR;
            case VUOTO -> ParticleTypes.REVERSE_PORTAL;
            case TEMPESTA -> ParticleTypes.ELECTRIC_SPARK;
            case SABBIA -> SAND;
            case ORO -> ParticleTypes.WAX_ON;
            case GLITCH -> GLITCH;
        };
        level.addParticle(p, x, y, z, 0.0, up, 0.0);
        if (e == Element.ACQUA) {
            level.addParticle(ParticleTypes.BUBBLE_POP, x, y + 0.2, z, 0.0, up * 0.5, 0.0);
        }
        if (e == Element.NATURA) {
            level.addParticle(ParticleTypes.CHERRY_LEAVES, x, y + 0.5, z, 0.0, 0.0, 0.0);
        }
    }

    /** A burst of the element at a point (someone in the flood, a blast). */
    public static void splash(ClientLevel level, Element e, double x, double y, double z, float strength) {
        RandomSource r = level.getRandom();
        int n = (int) (10 * Math.max(0.5F, strength));
        for (int i = 0; i < n; i++) {
            double vx = (r.nextDouble() - 0.5) * 0.4 * strength;
            double vy = 0.15 + r.nextDouble() * 0.35 * strength;
            double vz = (r.nextDouble() - 0.5) * 0.4 * strength;
            switch (e) {
                case ACQUA -> {
                    level.addParticle(ParticleTypes.SPLASH, x + vx, y, z + vz, vx, vy, vz);
                    level.addParticle(ParticleTypes.BUBBLE, x + vx, y - 0.3, z + vz, vx * 0.3, 0.05, vz * 0.3);
                }
                case LAVA -> {
                    level.addParticle(ParticleTypes.FLAME, x + vx, y, z + vz, vx * 0.3, vy * 0.3, vz * 0.3);
                    if (i % 3 == 0) {
                        level.addParticle(ParticleTypes.LAVA, x, y, z, 0, 0, 0);
                        level.addParticle(ParticleTypes.LARGE_SMOKE, x + vx, y + 0.3, z + vz, 0, 0.05, 0);
                    }
                }
                case ACIDO -> {
                    level.addParticle(ParticleTypes.ITEM_SLIME, x + vx, y, z + vz, vx, vy, vz);
                    if (i % 2 == 0) {
                        puff(level, e, x + vx, y, z + vz, vx * 0.2, 0.05, vz * 0.2, 25, 0.5F, false);
                    }
                }
                case NATURA -> {
                    level.addParticle(ParticleTypes.CHERRY_LEAVES, x + vx * 2, y + 0.5, z + vz * 2, 0, 0, 0);
                    level.addParticle(ParticleTypes.COMPOSTER, x + vx, y, z + vz, vx, vy, vz);
                }
                case VUOTO -> {
                    level.addParticle(ParticleTypes.PORTAL, x, y, z, vx * 3, vy * 2 - 0.3, vz * 3);
                    if (i % 3 == 0) {
                        level.addParticle(ParticleTypes.SQUID_INK, x + vx, y, z + vz, vx * 0.3, 0.05, vz * 0.3);
                    }
                }
                case TEMPESTA -> {
                    level.addParticle(ParticleTypes.ELECTRIC_SPARK, x + vx, y, z + vz, vx * 2, vy, vz * 2);
                    if (i % 3 == 0) {
                        level.addParticle(ParticleTypes.CLOUD, x + vx, y + 0.3, z + vz, vx * 0.2, 0.02, vz * 0.2);
                    }
                }
                case SABBIA -> {
                    level.addParticle(SAND, x + vx * 2, y + vy, z + vz * 2, 0, 0, 0);
                    level.addParticle(ParticleTypes.POOF, x + vx, y, z + vz, vx * 0.3, 0.04, vz * 0.3);
                }
                case ORO -> {
                    level.addParticle(ParticleTypes.WAX_ON, x + vx, y, z + vz, vx * 2, vy, vz * 2);
                    if (i % 3 == 0) {
                        level.addParticle(ParticleTypes.FLAME, x + vx, y, z + vz, vx * 0.3, vy * 0.3, vz * 0.3);
                    }
                }
                case GLITCH -> {
                    level.addParticle(GLITCH, x + vx * 2, y + vy, z + vz * 2, 0, 0, 0);
                    if (i % 4 == 0) {
                        level.addParticle(ParticleTypes.ELECTRIC_SPARK, x + vx, y, z + vz, vx, vy, vz);
                    }
                }
            }
        }
        if (e != Element.LAVA && e != Element.VUOTO && e != Element.TEMPESTA) {
            for (int i = 0; i < n / 2; i++) {
                puff(level, e, x + (r.nextDouble() - 0.5), y, z + (r.nextDouble() - 0.5), (r.nextDouble() - 0.5) * 0.1, 0.12, (r.nextDouble() - 0.5) * 0.1,
                        22, 0.45F, false);
            }
        }
    }

    // ------------------------------------------------------------------ drawing

    public static void submit(LevelRenderContext context) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || ACTIVE.isEmpty()) {
            return;
        }
        float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        CameraRenderState camera = context.levelState().cameraRenderState;
        Vec3 cam = camera.pos;
        PoseStack poseStack = context.poseStack();
        SubmitNodeCollector collector = context.submitNodeCollector();
        long now = level.getGameTime();
        for (Effect f : ACTIVE) {
            if (f.a.distanceToSqr(cam) > DRAW_RANGE * DRAW_RANGE) {
                continue;
            }
            float age = now - f.start + partial;
            if (age < 0.0F || age > f.life + 1) {
                continue;
            }
            poseStack.pushPose();
            poseStack.translate(f.a.x - cam.x, f.a.y - cam.y, f.a.z - cam.z);
            try {
                draw(level, f, age, poseStack, collector, camera, cam);
            } finally {
                poseStack.popPose();
            }
        }
    }

    private static void draw(ClientLevel level, Effect f, float age, PoseStack ps, SubmitNodeCollector c, CameraRenderState camera, Vec3 cam) {
        switch (f.kind) {
            case Fx.RING -> {
                float k = age / f.life;
                float rad = f.value * (0.25F + 0.75F * ease(k));
                int a = (int) (220 * (1.0F - k));
                Beams.ring(ps, c, RING, Math.max(0.0F, rad - 0.7F), rad, (a << 24) | 0x7FF8FF, age * 0.05F, 48);
            }
            case Fx.BLAST -> {
                float k = age / f.life;
                Element e = f.el(Element.LAVA);
                float rad = Math.max(1.0F, f.value) * (0.4F + 0.8F * ease(k));
                Beams.billboard(ps, c, GLOW, camera.orientation, rad, ((int) (255 * (1.0F - k)) << 24) | lighten(e.colour, 0.5F), 0.0F, true);
                ps.pushPose();
                ps.translate(0.0, 0.1 - f.a.y + Math.floor(f.a.y), 0.0);
                Beams.ring(ps, c, RING, rad * 0.6F, rad * 1.3F, ((int) (200 * (1.0F - k)) << 24) | e.colour, 0.0F, 40);
                ps.popPose();
            }
            case Fx.BEAM -> {
                float k = age / f.life;
                Element e = f.el(Element.VUOTO);
                Vec3 to = f.b.subtract(f.a);
                Vec3 eye = cam.subtract(f.a);
                Beams.ribbon(ps, c, BEAM, Vec3.ZERO, to, eye, Math.max(0.3F, f.value) * (1.0F - k), e.colour, age * 0.2F);
            }
            case Fx.STEP -> {
                float k = age / f.life;
                Vec3 to = f.b.subtract(f.a);
                Vec3 eye = cam.subtract(f.a);
                float w = 1.3F * (1.0F - k * k);
                Beams.ribbon(ps, c, BEAM, Vec3.ZERO, to, eye, w, 0x8A3CFF, age * 0.3F);
                Beams.ribbon(ps, c, BEAM, Vec3.ZERO, to, eye, w * 0.35F, 0xFFFFFF, age * 0.3F);
            }
            case Fx.HEAL -> {
                Entity who = level.getEntity(f.entity);
                if (who == null) {
                    return;
                }
                float partial = age - (int) age;
                Vec3 p = who.getPosition(partial).subtract(f.a);
                float k = age / f.life;
                ps.translate(p.x, p.y + 0.1 + k * who.getBbHeight(), p.z);
                float rad = who.getBbWidth() * 0.9F + 0.3F;
                Beams.ring(ps, c, RING, rad * 0.6F, rad, ((int) (230 * (1.0F - k)) << 24) | 0x6CFF7A, age * 0.1F, 32);
            }
            case Fx.ARRIVAL -> drawArrival(f, age, ps, c, camera);
            case Fx.SPIKES -> drawSpikes(level, f, age, ps, c);
            case Fx.ROOTS -> drawRoots(level, f, age, ps, c);
            case Fx.TREE -> drawTree(level, f, age, ps, c);
            case Fx.CLOUD -> drawCloud(f, age, ps, c, camera);
            case Fx.BLACK_HOLE -> drawBlackHole(f, age, ps, c, camera);
            case Fx.ERUPTION -> drawEruption(f, age, ps, c);
            case Fx.SHOCKWAVE -> drawShockwave(f, age, ps, c);
            default -> ElementFx.draw(level, f, age, ps, c, camera, cam);
        }
    }

    // ---- the monster's portal

    private static float arrivalRadius(Effect f) {
        float w = (float) f.b.x;
        return f.value > 0.5F ? w * 0.8F + 1.5F : w * 0.75F + 0.6F;
    }

    private static void drawArrival(Effect f, float age, PoseStack ps, SubmitNodeCollector c, CameraRenderState camera) {
        Element e = f.el(Element.ACQUA);
        float rr = arrivalRadius(f);
        float h = (float) f.b.y;
        float in = Mth.clamp(age / 6.0F, 0.0F, 1.0F);
        float out = Mth.clamp((f.life - age) / 8.0F, 0.0F, 1.0F);
        float k = ease(in) * out;
        int a = (int) (230 * k);
        ps.pushPose();
        ps.translate(0.0, 0.06, 0.0);
        Beams.ring(ps, c, RING, rr * 0.15F, rr * k, (a << 24) | e.colour, age * 0.12F, 40);
        Beams.ring(ps, c, RING, rr * 0.75F * k, rr * 1.15F * k, ((int) (a * 0.7F) << 24) | lighten(e.colour, 0.6F), -age * 0.08F, 40);
        if (f.value > 0.5F) {
            Beams.ring(ps, c, RING, rr * 1.2F * k, rr * 1.5F * k, ((int) (a * 0.5F) << 24) | e.colour, age * 0.05F, 48);
        }
        ps.popPose();
        // the column the creature comes up through
        Beams.column(ps, c, BEAM, 0.0F, h * 1.25F, rr * 0.55F, ((int) (a * 0.55F) << 24) | lighten(e.colour, 0.3F), age * 0.06F, 20);
        if (age > f.life - 10) {
            // a flash when it is out
            float fk = (age - (f.life - 10)) / 10.0F;
            ps.pushPose();
            ps.translate(0.0, h * 0.5, 0.0);
            Beams.billboard(ps, c, GLOW, camera.orientation, rr * (1.0F + fk), ((int) (200 * (1.0F - fk)) << 24) | lighten(e.colour, 0.5F), 0.0F, true);
            ps.popPose();
        }
    }

    // ---- ice spikes

    private static void drawSpikes(ClientLevel level, Effect f, float age, PoseStack ps, SubmitNodeCollector c) {
        float t = age - f.delay();
        if (t < 0.0F) {
            // where they will come up: a pale ring that pulses
            float pulse = 0.5F + 0.5F * Mth.sin(age * 0.9F);
            ps.pushPose();
            ps.translate(0.0, 0.06, 0.0);
            Beams.ring(ps, c, RING, f.radius() * 0.2F, f.radius(), ((int) (90 + 90 * pulse) << 24) | 0xBFE9FF, age * 0.05F, 36);
            ps.popPose();
            return;
        }
        float dur = f.duration();
        float rise = Mth.clamp(t / 3.0F, 0.0F, 1.0F);
        float sink = Mth.clamp((t - dur) / 5.0F, 0.0F, 1.0F);
        float grow = backOut(rise) * (1.0F - sink);
        if (grow <= 0.01F) {
            return;
        }
        RandomSource r = RandomSource.create(f.seed);
        int n = Math.max(3, Math.round(f.radius() * 3.2F));
        for (int i = 0; i < n; i++) {
            double a = r.nextDouble() * Math.PI * 2;
            double d = i == 0 ? 0.0 : Math.sqrt(r.nextDouble()) * f.radius();
            float h = (1.4F + r.nextFloat() * 1.4F) * (i == 0 ? 1.3F : 1.0F) * Math.min(1.6F, 0.6F + f.radius() * 0.3F);
            float w = 0.38F + r.nextFloat() * 0.3F;
            float tilt = (float) (d / Math.max(0.5F, f.radius())) * (14.0F + r.nextFloat() * 18.0F);
            float spin = r.nextFloat() * 90.0F;
            double x = Math.cos(a) * d;
            double z = Math.sin(a) * d;
            BlockState body = r.nextInt(3) == 0 ? Blocks.BLUE_ICE.defaultBlockState() : Blocks.PACKED_ICE.defaultBlockState();
            ps.pushPose();
            ps.translate(x, 0.0, z);
            // leaning outwards
            ps.rotateDegrees(Axis.YP, (float) Math.toDegrees(-a) + 90.0F);
            ps.rotateDegrees(Axis.XP, -tilt);
            ps.rotateDegrees(Axis.YP, spin);
            ps.translate(0.0, -h * (1.0F - grow) - 0.3F, 0.0);
            block(level, ps, c, body, w, h * 0.62F, f.a.add(x, 0.5, z), 0.0F);
            ps.translate(0.0, h * 0.6F, 0.0);
            ps.rotateDegrees(Axis.YP, 45.0F);
            block(level, ps, c, Blocks.PACKED_ICE.defaultBlockState(), w * 0.62F, h * 0.28F, f.a.add(x, 1.5, z), 0.0F);
            ps.translate(0.0, h * 0.26F, 0.0);
            block(level, ps, c, Blocks.BLUE_ICE.defaultBlockState(), w * 0.3F, h * 0.18F, f.a.add(x, 2.0, z), 0.0F);
            ps.popPose();
        }
    }

    // ---- roots

    private static void drawRoots(ClientLevel level, Effect f, float age, PoseStack ps, SubmitNodeCollector c) {
        float t = age - f.delay();
        if (t < 0.0F) {
            float pulse = 0.5F + 0.5F * Mth.sin(age * 0.8F);
            ps.pushPose();
            ps.translate(0.0, 0.06, 0.0);
            Beams.ring(ps, c, RING, f.radius() * 0.1F, f.radius(), ((int) (70 + 80 * pulse) << 24) | 0x6B4A22, -age * 0.04F, 36);
            ps.popPose();
            return;
        }
        float dur = f.duration();
        float grow = Mth.clamp(t / 7.0F, 0.0F, 1.0F);
        float shrink = Mth.clamp((t - (dur - 6.0F)) / 6.0F, 0.0F, 1.0F);
        float k = ease(grow) * (1.0F - shrink);
        if (k <= 0.01F) {
            return;
        }
        RandomSource r = RandomSource.create(f.seed);
        BlockState wood = ModBlocks.GIANT_ROOT.defaultBlockState().setValue(RotatedPillarBlock.AXIS, net.minecraft.core.Direction.Axis.Y);
        int n = Math.max(4, Math.round(f.radius() * 2.4F));
        for (int i = 0; i < n; i++) {
            double a = (i + r.nextDouble() * 0.6) * Math.PI * 2 / n;
            double d = f.radius() * (0.75 + r.nextDouble() * 0.35);
            double x = Math.cos(a) * d;
            double z = Math.sin(a) * d;
            float thick = 0.32F + r.nextFloat() * 0.22F;
            int segs = 4;
            float segLen = (float) (d * 0.55 + 0.6) * (0.85F + r.nextFloat() * 0.3F);
            float bend = 18.0F + r.nextFloat() * 14.0F;
            ps.pushPose();
            ps.translate(x, -0.4, z);
            // local +Z towards the middle
            ps.rotateDegrees(Axis.YP, (float) Math.toDegrees(Math.atan2(-x, -z)));
            ps.rotateDegrees(Axis.ZP, (r.nextFloat() - 0.5F) * 20.0F);
            for (int s = 0; s < segs; s++) {
                float local = Mth.clamp(k * segs - s, 0.0F, 1.0F);
                if (local <= 0.0F) {
                    break;
                }
                ps.rotateDegrees(Axis.XP, s == 0 ? bend * 0.3F : bend);
                float w = thick * (1.0F - s * 0.18F);
                block(level, ps, c, wood, w, segLen * local, f.a.add(x * (1 - s / 4.0), 0.5 + s, z * (1 - s / 4.0)), 0.0F);
                ps.translate(0.0, segLen * local * 0.94F, 0.0);
            }
            ps.popPose();
        }
    }

    // ---- the tree

    private static void drawTree(ClientLevel level, Effect f, float age, PoseStack ps, SubmitNodeCollector c) {
        float t = age - f.delay();
        if (t < 0.0F) {
            return;
        }
        float dur = f.duration();
        float trunk = backOut(Mth.clamp(t / 6.0F, 0.0F, 1.0F));
        float crown = backOut(Mth.clamp((t - 4.0F) / 5.0F, 0.0F, 1.0F));
        float wither = Mth.clamp((t - (dur - 8.0F)) / 8.0F, 0.0F, 1.0F);
        float size = Math.min(1.3F, 0.65F + f.radius() * 0.12F);
        BlockState log = Blocks.OAK_LOG.defaultBlockState();
        float height = 4.2F * size * trunk * (1.0F - wither * 0.6F);
        ps.pushPose();
        ps.translate(0.0, -0.3 - wither * 2.0F, 0.0);
        if (height > 0.05F) {
            block(level, ps, c, log, 0.95F * size, height, f.a.add(0, 1, 0), 0.0F);
        }
        // the roots at its foot
        BlockState root = ModBlocks.GIANT_ROOT.defaultBlockState().setValue(RotatedPillarBlock.AXIS, net.minecraft.core.Direction.Axis.Y);
        for (int i = 0; i < 4; i++) {
            ps.pushPose();
            ps.rotateDegrees(Axis.YP, i * 90.0F + 45.0F);
            ps.translate(0.0, 0.25, 0.35F * size);
            ps.rotateDegrees(Axis.XP, 62.0F);
            block(level, ps, c, root, 0.38F * size, 1.3F * size * trunk, f.a, 0.0F);
            ps.popPose();
        }
        float k = crown * (1.0F - wither);
        if (k > 0.01F) {
            ps.translate(0.0, height - 0.6F * size, 0.0);
            RandomSource r = RandomSource.create(f.seed);
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    for (int dy = 0; dy <= 2; dy++) {
                        boolean corner = dx != 0 && dz != 0;
                        if (corner && dy != 1 || dy == 2 && (dx != 0 || dz != 0) && r.nextInt(2) == 0) {
                            continue;
                        }
                        BlockState leaves = r.nextInt(3) == 0 ? Blocks.FLOWERING_AZALEA_LEAVES.defaultBlockState() : Blocks.AZALEA_LEAVES.defaultBlockState();
                        ps.pushPose();
                        float s = size * 1.05F;
                        ps.translate(dx * s * k, dy * s * k, dz * s * k);
                        block(level, ps, c, leaves, s * k, s * k, f.a.add(dx, 4 + dy, dz), 0.0F);
                        ps.popPose();
                    }
                }
            }
        }
        ps.popPose();
    }

    // ---- the acid cloud

    private static void drawCloud(Effect f, float age, PoseStack ps, SubmitNodeCollector c, CameraRenderState camera) {
        float t = age - f.delay();
        if (t < 0.0F) {
            return;
        }
        float dur = f.duration();
        float k = Mth.clamp(t / 10.0F, 0.0F, 1.0F) * Mth.clamp((dur - t) / 20.0F, 0.0F, 1.0F);
        if (k <= 0.0F) {
            return;
        }
        Element e = f.el(Element.ACIDO);
        RandomSource r = RandomSource.create(f.seed);
        int n = 7 + Math.round(f.radius() * 1.5F);
        for (int i = 0; i < n; i++) {
            double a = r.nextDouble() * Math.PI * 2;
            double d = Math.sqrt(r.nextDouble()) * f.radius() * 0.85;
            float y = 0.6F + r.nextFloat() * 1.8F + Mth.sin(age * 0.05F + i) * 0.25F;
            float size = (1.3F + r.nextFloat() * 1.1F) * (0.6F + 0.4F * k);
            ps.pushPose();
            ps.translate(Math.cos(a + age * 0.004) * d, y, Math.sin(a + age * 0.004) * d);
            Beams.billboard(ps, c, GLOW, camera.orientation, size, ((int) (120 * k) << 24) | e.colour, age * 0.01F + i, false);
            ps.popPose();
        }
        ps.pushPose();
        ps.translate(0.0, 0.07, 0.0);
        Beams.ring(ps, c, RING, 0.0F, f.radius(), ((int) (110 * k) << 24) | e.colour, age * 0.02F, 40);
        ps.popPose();
    }

    // ---- the black hole

    private static void drawBlackHole(Effect f, float age, PoseStack ps, SubmitNodeCollector c, CameraRenderState camera) {
        float t = age - f.delay();
        if (t < 0.0F) {
            return;
        }
        float dur = f.duration();
        float k = backOut(Mth.clamp(t / 10.0F, 0.0F, 1.0F)) * Mth.clamp((dur - t) / 8.0F, 0.0F, 1.0F);
        if (t > dur) {
            // the collapse: a white flash
            float fk = Mth.clamp((t - dur) / 8.0F, 0.0F, 1.0F);
            ps.translate(0.0, 1.2, 0.0);
            Beams.billboard(ps, c, GLOW, camera.orientation, 1.5F + fk * 4.0F, ((int) (220 * (1.0F - fk)) << 24) | 0xE8D8FF, 0.0F, true);
            return;
        }
        if (k <= 0.01F) {
            return;
        }
        float s = (0.55F + f.radius() * 0.08F) * k;
        ps.translate(0.0, 1.2, 0.0);
        Beams.billboard(ps, c, GLOW, camera.orientation, s * 3.2F, (150 << 24) | 0x8A3CFF, -age * 0.02F, true);
        // the disc that swirls round it
        ps.pushPose();
        ps.rotateDegrees(Axis.XP, 72.0F);
        ps.rotateDegrees(Axis.ZP, 18.0F);
        Beams.ring(ps, c, RING, s * 1.1F, s * 2.7F, (230 << 24) | 0xD8A8FF, age * 0.16F, 48);
        Beams.ring(ps, c, RING, s * 1.7F, s * 3.6F, (130 << 24) | 0x8A3CFF, -age * 0.09F, 48);
        ps.popPose();
        // the black middle, in front of everything else
        Beams.billboard(ps, c, CORE, camera.orientation, s, 0xFF000000, 0.0F, false);
    }

    // ---- the eruption

    private static Vec3 jet(Effect f, int j) {
        RandomSource r = RandomSource.create(f.seed + j * 7919L);
        double a = r.nextDouble() * Math.PI * 2;
        double d = (0.3 + 0.7 * Math.sqrt(r.nextDouble())) * f.radius() * 0.75;
        return new Vec3(f.a.x + Math.cos(a) * d, f.a.y, f.a.z + Math.sin(a) * d);
    }

    private static void drawEruption(Effect f, float age, PoseStack ps, SubmitNodeCollector c) {
        float t = age - f.delay();
        if (t < 0.0F) {
            return;
        }
        float dur = f.duration();
        float k = Mth.clamp(t / 5.0F, 0.0F, 1.0F) * Mth.clamp((dur - t) / 10.0F, 0.0F, 1.0F);
        if (k <= 0.0F) {
            return;
        }
        ps.pushPose();
        ps.translate(0.0, 0.07, 0.0);
        Beams.ring(ps, c, RING, 0.0F, f.radius() * k, ((int) (200 * k) << 24) | 0xFF5A10, age * 0.03F, 40);
        Beams.ring(ps, c, RING, f.radius() * 0.85F * k, f.radius() * 1.1F * k, ((int) (240 * k) << 24) | 0xFFC040, -age * 0.05F, 40);
        ps.popPose();
        for (int j = 0; j < 5; j++) {
            Vec3 p = jet(f, j).subtract(f.a);
            float h = (2.0F + 3.5F * Math.abs(Mth.sin(age * 0.18F + j * 1.7F))) * k;
            ps.pushPose();
            ps.translate(p.x, 0.0, p.z);
            Beams.column(ps, c, BEAM, 0.0F, h, 0.42F, ((int) (230 * k) << 24) | 0xFF8A20, age * 0.15F, 10);
            Beams.column(ps, c, BEAM, 0.0F, h * 0.8F, 0.2F, ((int) (255 * k) << 24) | 0xFFF0A0, age * 0.2F, 8);
            ps.popPose();
        }
    }

    // ---- the shock wave (quake) and the ring of fire

    private static float shockRadius(Effect f, float t) {
        return f.radius() * Mth.clamp((t + 1.0F) / Math.max(1.0F, f.duration()), 0.0F, 1.0F);
    }

    private static void drawShockwave(Effect f, float age, PoseStack ps, SubmitNodeCollector c) {
        float t = age - f.delay();
        if (t < 0.0F || t > f.duration() + 6) {
            return;
        }
        boolean fire = f.value > 0.5F;
        float rad = shockRadius(f, t);
        float fade = Mth.clamp((f.duration() + 6 - t) / 8.0F, 0.0F, 1.0F);
        if (fire) {
            Beams.column(ps, c, BEAM, 0.0F, (0.5F + 1.4F * fade), rad, ((int) (230 * fade) << 24) | 0xFF7A1A, -age * 0.12F, 40);
            Beams.column(ps, c, BEAM, 0.0F, (0.3F + 0.8F * fade), rad - 0.15F, ((int) (240 * fade) << 24) | 0xFFE070, -age * 0.16F, 40);
            ps.translate(0.0, 0.07, 0.0);
            Beams.ring(ps, c, RING, Math.max(0.0F, rad - 1.6F), rad + 0.2F, ((int) (200 * fade) << 24) | 0xFF5A10, 0.0F, 48);
        } else {
            ps.translate(0.0, 0.08, 0.0);
            Beams.ring(ps, c, RING, Math.max(0.0F, rad - 1.4F), rad + 0.3F, ((int) (200 * fade) << 24) | 0xC8B08A, 0.0F, 48);
            Beams.column(ps, c, BEAM, 0.0F, 0.8F * fade, rad, ((int) (120 * fade) << 24) | 0xD8C8A8, age * 0.1F, 40);
        }
    }

    // ------------------------------------------------------------------ helpers

    /**
     * Draws a block stretched to {@code w} x {@code h} x {@code w}, standing on the pose's origin; lit as the
     * world is at {@code lightAt}.
     */
    private static void block(ClientLevel level, PoseStack ps, SubmitNodeCollector c, BlockState state, float w, float h, Vec3 lightAt, float unused) {
        if (w <= 0.001F || h <= 0.001F) {
            return;
        }
        MovingBlockRenderState s = new MovingBlockRenderState();
        BlockPos pos = BlockPos.containing(lightAt);
        s.randomSeedPos = BlockPos.ZERO;
        s.blockPos = pos;
        s.blockState = state;
        s.biome = level.getBiome(pos);
        s.cardinalLighting = level.cardinalLighting();
        s.lightEngine = level.getLightEngine();
        ps.pushPose();
        ps.scale(w, h, w);
        ps.translate(-0.5F, 0.0F, -0.5F);
        c.submitMovingBlock(ps, s, 0);
        ps.popPose();
    }

    static float ease(float t) {
        t = Mth.clamp(t, 0.0F, 1.0F);
        return 1.0F - (1.0F - t) * (1.0F - t);
    }

    /** Overshoots a little and settles (things that burst out of the ground). */
    static float backOut(float t) {
        t = Mth.clamp(t, 0.0F, 1.0F);
        float s = 1.70158F;
        float u = t - 1.0F;
        return 1.0F + (s + 1.0F) * u * u * u + s * u * u;
    }

    static int lighten(int rgb, float k) {
        int r = (rgb >> 16) & 255;
        int g = (rgb >> 8) & 255;
        int b = rgb & 255;
        r = (int) (r + (255 - r) * k);
        g = (int) (g + (255 - g) * k);
        b = (int) (b + (255 - b) * k);
        return (r << 16) | (g << 8) | b;
    }

    static int dust(Element e) {
        return e.colour;
    }

    static DustParticleOptions dustOf(Element e, float size) {
        return new DustParticleOptions(e.colour, size);
    }
}
