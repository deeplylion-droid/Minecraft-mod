package com.troll.client.fx;

import com.troll.ModParticles;
import com.troll.client.ClientState;
import com.troll.client.creature.CreatureClient;
import com.troll.client.hud.ScreenFx;
import com.troll.config.TrollConfig;
import com.troll.data.King;
import com.troll.data.ModData;
import com.troll.data.Status;
import com.troll.net.Net;
import com.troll.power.Power;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * What the glitch looks like in the world, on every client: bursts of corrupted pixels when a power
 * hits, the invisible king's footprints, pixels under a floating player, the antivirus' hexagons, and
 * for how long a player's model stays split in red and cyan.
 */
public final class GlitchFx {
    private GlitchFx() {
    }

    /** How long a model stays split after a hit. */
    public static final int SPLIT = 22;

    /** Entity id -> game time of its last glitch. */
    private static final Map<Integer, Long> GLITCHED = new HashMap<>();
    /** Entity id -> where its last footprint is, and which foot. */
    private static final Map<Integer, Vec3> LAST_STEP = new HashMap<>();
    private static final Map<Integer, Boolean> LEFT_FOOT = new HashMap<>();

    public static void reset() {
        GLITCHED.clear();
        LAST_STEP.clear();
        LEFT_FOOT.clear();
    }

    /** Ticks since this entity's last glitch, or -1. */
    public static float age(int entityId, float partial) {
        Long at = GLITCHED.get(entityId);
        Minecraft mc = Minecraft.getInstance();
        if (at == null || mc.level == null) {
            return -1.0F;
        }
        float age = mc.level.getGameTime() - at + partial;
        return age < 0.0F || age > SPLIT ? -1.0F : age;
    }

    public static void glitch(int entityId) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null) {
            GLITCHED.put(entityId, mc.level.getGameTime());
        }
    }

    // ------------------------------------------------------------------ packets

    public static void handle(Minecraft mc, Net.Fx fx) {
        ClientLevel level = mc.level;
        if (level == null || mc.player == null) {
            return;
        }
        if (CreatureClient.handle(mc, fx)) {
            return;
        }
        TrollConfig cfg = ClientState.config;
        Entity e = fx.entity() < 0 ? null : level.getEntity(fx.entity());
        Vec3 at = new Vec3(fx.x(), fx.y(), fx.z());
        boolean me = e == mc.player;
        switch (fx.kind()) {
            case Net.HIT -> {
                burst(level, at, 34, 0.42F, cfg.color(), cfg.color2());
                if (e != null) {
                    glitch(e.getId());
                }
                if (me) {
                    ScreenFx.glitch(24);
                    ScreenFx.jolt(1.0F);
                    Power p = Power.byIndex(fx.data());
                    if (p != null) {
                        ScreenFx.hit(p);
                    }
                }
            }
            case Net.SWAP -> {
                column(level, at, cfg.color(), cfg.color2());
                if (e != null) {
                    glitch(e.getId());
                }
                if (me) {
                    ScreenFx.glitch(12);
                }
            }
            case Net.LAG_JUMP -> {
                burst(level, at, 16, 0.18F, 0xFFFFFF, cfg.color2());
                if (e != null) {
                    glitch(e.getId());
                    Vec3 now = e.position().add(0.0, 1.0, 0.0);
                    line(level, at, now, cfg.color2());
                    burst(level, now, 14, 0.2F, cfg.color(), cfg.color2());
                }
                if (me) {
                    ScreenFx.glitch(7);
                    ScreenFx.jolt(0.5F);
                }
            }
            case Net.POP -> {
                burst(level, at, 26, 0.35F, cfg.color(), cfg.color2());
                if (me) {
                    ScreenFx.glitch(10);
                }
            }
            case Net.BLOCKED -> {
                shield(level, at, 26);
                if (me) {
                    ScreenFx.blocked();
                }
            }
            case Net.DECOY_SPAWN -> burst(level, at, 24, 0.25F, cfg.color(), cfg.color2());
            case Net.DECOY_VANISH -> {
                burst(level, at, 60, 0.55F, cfg.color(), cfg.color2());
                column(level, at, 0x101010, cfg.color());
            }
            case Net.INVIS_ON, Net.INVIS_OFF -> {
                burst(level, at, 40, 0.3F, cfg.color(), cfg.color2());
                if (me) {
                    ScreenFx.glitch(8);
                }
            }
            case Net.FORM_ON, Net.FORM_OFF -> {
                burst(level, at, 46, 0.4F, cfg.color(), 0x101010);
                column(level, at, cfg.color(), cfg.color2());
                if (e != null) {
                    glitch(e.getId());
                }
                if (me) {
                    ScreenFx.glitch(10);
                }
            }
            case Net.CLEANED -> {
                for (int i = 0; i < 4; i++) {
                    burst(level, at.add(0.0, i * 0.4 - 0.6, 0.0), 60, 0.6F + i * 0.15F, i % 2 == 0 ? cfg.color() : 0x60FF90, cfg.color2());
                }
                shield(level, at, 40);
                if (e != null) {
                    glitch(e.getId());
                }
                if (mc.player.position().distanceTo(at) < 64.0) {
                    ScreenFx.glitch(me ? 50 : 28);
                    ScreenFx.jolt(me ? 1.8F : 1.0F);
                }
            }
            case Net.IMMUNE -> {
                shield(level, at, 24);
                if (me) {
                    ScreenFx.protectedNow();
                }
            }
            case Net.CROWNED -> {
                burst(level, at, 60, 0.45F, cfg.color(), cfg.color2());
                if (me) {
                    ScreenFx.crowned();
                    ScreenFx.glitch(18);
                }
            }
            case Net.SHUFFLED -> {
                if (me) {
                    ScreenFx.shuffled();
                }
            }
            case Net.CLEAN_HIT -> {
                burst(level, at, 30, 0.4F, 0x60FF90, cfg.color());
                shield(level, at, 8);
                if (e != null) {
                    glitch(e.getId());
                }
                if (me) {
                    ScreenFx.glitch(8);
                    ScreenFx.jolt(0.7F);
                }
            }
            default -> {
            }
        }
    }

    // ------------------------------------------------------------------ every tick

    public static void tick(Minecraft mc) {
        ClientLevel level = mc.level;
        long now = level.getGameTime();
        for (Iterator<Map.Entry<Integer, Long>> it = GLITCHED.entrySet().iterator(); it.hasNext(); ) {
            if (now - it.next().getValue() > SPLIT + 5) {
                it.remove();
            }
        }
        RandomSource r = level.getRandom();
        TrollConfig cfg = ClientState.config;
        for (AbstractClientPlayer p : level.players()) {
            King k = ModData.king(p);
            Status s = ModData.status(p);
            boolean self = p == mc.player;
            boolean firstPerson = self && mc.options.getCameraType().isFirstPerson();
            if (k.invisible(now)) {
                footprints(level, p, cfg);
                if (r.nextInt(7) == 0 && !firstPerson) {
                    Vec3 at = p.position().add((r.nextFloat() - 0.5F) * 0.5F, r.nextFloat() * 1.7F, (r.nextFloat() - 0.5F) * 0.5F);
                    pixel(level, at, Vec3.ZERO, r.nextBoolean() ? cfg.color() : cfg.color2(), 0.04F + r.nextFloat() * 0.04F, 6);
                }
            } else {
                LAST_STEP.remove(p.getId());
                if (k.king() && k.form() && !firstPerson && !p.isInvisible()) {
                    aura(level, p, cfg, r);
                }
            }
            if (s.floating(now) && !firstPerson) {
                // pixels falling from the feet, like a broken jetpack
                for (int i = 0; i < 2; i++) {
                    Vec3 at = p.position().add((r.nextFloat() - 0.5F) * 0.4F, -0.05, (r.nextFloat() - 0.5F) * 0.4F);
                    pixel(level, at, new Vec3((r.nextFloat() - 0.5F) * 0.05F, -0.12 - r.nextFloat() * 0.12, (r.nextFloat() - 0.5F) * 0.05F),
                            r.nextBoolean() ? cfg.color() : cfg.color2(), 0.05F + r.nextFloat() * 0.05F, 14);
                }
            }
            if (s.ghost(now) && !firstPerson) {
                // the ground swallowing him: pixels rising around the feet
                double a = r.nextDouble() * Math.PI * 2.0;
                Vec3 at = new Vec3(p.getX() + Math.cos(a) * 0.45, Math.max(p.getY(), Math.floor(p.getY() + 0.9)) + 0.05, p.getZ() + Math.sin(a) * 0.45);
                pixel(level, at, new Vec3(0.0, 0.06 + r.nextFloat() * 0.06, 0.0), r.nextBoolean() ? 0xFFFFFF : cfg.color2(), 0.05F + r.nextFloat() * 0.05F, 16);
            }
            if (s.immune(now) && !firstPerson && r.nextInt(4) == 0) {
                double a = r.nextDouble() * Math.PI * 2.0;
                Vec3 at = p.position().add(Math.cos(a) * 0.75, 0.3 + r.nextDouble() * 1.5, Math.sin(a) * 0.75);
                shieldAt(level, at, new Vec3(0.0, 0.01, 0.0));
            }
            if (s.installUntil() > now && !firstPerson && r.nextInt(2) == 0) {
                Vec3 at = p.position().add((r.nextFloat() - 0.5F) * 0.8F, 0.6 + r.nextFloat() * 1.0F, (r.nextFloat() - 0.5F) * 0.8F);
                Vec3 to = p.getEyePosition().subtract(at).scale(0.12);
                pixel(level, at, to, 0x60FF90, 0.04F + r.nextFloat() * 0.04F, 10);
            }
        }
    }

    /** The trail of the invisible king: a footprint every step, left and right in turn, and pixels in the air when he jumps. */
    private static void footprints(ClientLevel level, AbstractClientPlayer p, TrollConfig cfg) {
        int id = p.getId();
        Vec3 pos = p.position();
        Vec3 last = LAST_STEP.get(id);
        if (last == null) {
            LAST_STEP.put(id, pos);
            return;
        }
        double dx = pos.x - last.x;
        double dz = pos.z - last.z;
        if (dx * dx + dz * dz < 0.55 * 0.55 || !p.onGround()) {
            return;
        }
        LAST_STEP.put(id, pos);
        boolean left = LEFT_FOOT.merge(id, true, (a, b) -> !a);
        double yaw = Math.atan2(dx, dz);
        double side = left ? 0.13 : -0.13;
        double x = pos.x + Math.cos(yaw) * side;
        double z = pos.z - Math.sin(yaw) * side;
        Particle part = Minecraft.getInstance().particleEngine.createParticle(ModParticles.STEP, x, pos.y + 0.02, z, yaw, 0.0, 0.0);
        if (part instanceof GlitchParticle.Step step) {
            step.setColor(((cfg.color() >> 16) & 255) / 255.0F, ((cfg.color() >> 8) & 255) / 255.0F, (cfg.color() & 255) / 255.0F);
        }
    }

    /** The king in his glitch form: pixels coming off him all the time. */
    private static void aura(ClientLevel level, AbstractClientPlayer p, TrollConfig cfg, RandomSource r) {
        if (r.nextInt(3) != 0) {
            return;
        }
        double a = r.nextDouble() * Math.PI * 2.0;
        double h = r.nextDouble() * 1.9;
        Vec3 at = p.position().add(Math.cos(a) * 0.42, h, Math.sin(a) * 0.42);
        int c = switch (r.nextInt(5)) {
            case 0 -> 0x080808;
            case 1 -> 0xFFFFFF;
            case 2 -> cfg.color2();
            default -> cfg.color();
        };
        pixel(level, at, new Vec3(Math.cos(a) * 0.02, 0.03 + r.nextFloat() * 0.04, Math.sin(a) * 0.02), c, 0.03F + r.nextFloat() * 0.06F, 12 + r.nextInt(10));
    }

    // ------------------------------------------------------------------ shapes

    private static Particle add(ParticleOptions type, Vec3 at, Vec3 v) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.gameRenderer.mainCamera().position().distanceToSqr(at) < 0.8) {
            // inside the eyes of whoever is hit: his screen has its own effects
            return null;
        }
        return Minecraft.getInstance().particleEngine.createParticle(type, at.x, at.y, at.z, v.x, v.y, v.z);
    }

    public static void pixel(ClientLevel level, Vec3 at, Vec3 v, int color, float size, int life) {
        if (add(ModParticles.GLITCH, at, v) instanceof GlitchParticle.Pixel p) {
            p.color(color).size(size).life(life);
        }
    }

    private static void shieldAt(ClientLevel level, Vec3 at, Vec3 v) {
        add(ModParticles.SHIELD, at, v);
    }

    /** Pixels thrown out in all directions, a few of them in flat horizontal slices like a broken picture. */
    private static void burst(ClientLevel level, Vec3 at, int count, float speed, int c1, int c2) {
        RandomSource r = level.getRandom();
        for (int i = 0; i < count; i++) {
            boolean slice = r.nextInt(3) == 0;
            double a = r.nextDouble() * Math.PI * 2.0;
            double y = (r.nextDouble() - 0.5) * 1.7;
            double v = speed * (0.3 + 0.7 * r.nextDouble());
            Vec3 from = at.add(Math.cos(a) * 0.3, y, Math.sin(a) * 0.3);
            Vec3 vel = slice ? new Vec3(Math.cos(a) * v * 1.4, 0.0, Math.sin(a) * v * 1.4)
                    : new Vec3(Math.cos(a) * v, (r.nextDouble() - 0.35) * speed, Math.sin(a) * v);
            int c = switch (r.nextInt(8)) {
                case 0 -> 0xFFFFFF;
                case 1 -> 0x080808;
                case 2, 3, 4 -> c1;
                default -> c2;
            };
            pixel(level, from, vel, c, 0.04F + r.nextFloat() * 0.09F, 12 + r.nextInt(18));
        }
    }

    /** A column of pixels from the ground up, where somebody has just gone. */
    private static void column(ClientLevel level, Vec3 at, int c1, int c2) {
        RandomSource r = level.getRandom();
        for (int i = 0; i < 40; i++) {
            Vec3 from = at.add((r.nextFloat() - 0.5F) * 0.7F, (r.nextFloat() - 0.5F) * 2.0F, (r.nextFloat() - 0.5F) * 0.7F);
            pixel(level, from, new Vec3(0.0, 0.05 + r.nextFloat() * 0.18, 0.0), r.nextBoolean() ? c1 : c2, 0.05F + r.nextFloat() * 0.08F,
                    16 + r.nextInt(16));
        }
    }

    /** A dashed line between two points: the way he was pulled back. */
    private static void line(ClientLevel level, Vec3 a, Vec3 b, int color) {
        double d = a.distanceTo(b);
        int n = Mth.clamp((int) (d * 4.0), 2, 60);
        for (int i = 0; i <= n; i++) {
            if (i % 3 == 2) {
                continue;
            }
            pixel(level, a.lerp(b, (double) i / n), Vec3.ZERO, color, 0.05F, 14);
        }
    }

    /** Green hexagons all around. */
    private static void shield(ClientLevel level, Vec3 at, int count) {
        RandomSource r = level.getRandom();
        for (int i = 0; i < count; i++) {
            double a = r.nextDouble() * Math.PI * 2.0;
            double y = (r.nextDouble() - 0.5) * 2.0;
            double rad = 0.85 * Math.sqrt(Math.max(0.1, 1.0 - y * y * 0.35));
            Vec3 from = at.add(Math.cos(a) * rad, y, Math.sin(a) * rad);
            shieldAt(level, from, new Vec3(Math.cos(a) * 0.04, 0.01, Math.sin(a) * 0.04));
        }
    }
}
