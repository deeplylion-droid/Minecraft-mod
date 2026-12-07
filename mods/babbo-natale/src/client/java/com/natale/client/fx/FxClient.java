package com.natale.client.fx;

import com.natale.ModParticles;
import com.natale.client.particle.ConfettiParticle;
import com.natale.client.particle.StinkParticle;
import com.natale.net.Net;
import com.natale.util.Fx;
import it.unimi.dsi.fastutil.ints.IntList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.FireworkExplosion;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Draws what the server's Fx packets ask for (the sounds come from the server). */
public final class FxClient {
    private FxClient() {
    }

    /** The colours of the six wrapping papers (gift_0..5.png) and of the six baubles. */
    public static final int[] WRAP = {0xD42A33, 0x1F8B45, 0x2F62C8, 0xE7B52A, 0x8B3FB8, 0xF2F2F2};
    public static final int[] BAUBLE = {0xE0222E, 0xF3C33B, 0x2E6FE6, 0x1FA34F, 0xD9DEE6, 0x9A3FD0};

    public static void receive(Net.Fx fx) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null) {
            return;
        }
        Entity e = fx.entity() >= 0 ? level.getEntity(fx.entity()) : null;
        Entity other = fx.other() >= 0 ? level.getEntity(fx.other()) : null;
        Vec3 at = new Vec3(fx.x(), fx.y(), fx.z());
        RandomSource r = level.getRandom();
        switch (fx.kind()) {
            case Fx.SPANK -> spank(level, r, e, other, at);
            case Fx.CONFETTI -> confetti(level, r, at.add(0.0, 0.45, 0.0), 70, 0.42, wrapColor((int) fx.value()));
            case Fx.COAL -> coal(level, r, e, at);
            case Fx.HO_HO_HO -> hoHoHo(level, r, e, at);
            case Fx.FART -> fart(level, r, e, at, (int) fx.value());
            case Fx.BELLY -> belly(level, r, e, other, at);
            case Fx.BAUBLE -> bauble(level, r, at, BAUBLE[Math.floorMod((int) fx.value(), BAUBLE.length)]);
            case Fx.STAR_HIT -> starHit(level, r, at);
            case Fx.POOP -> poop(level, r, at, Math.max(1.0F, fx.value()));
            case Fx.SHAKE -> Shake.start(fx.value());
            case Fx.DIRTY -> Dirty.splat(fx.value());
            case Fx.NUT_CRIT -> nutCrit(level, r, e, at);
            case Fx.HOOK -> hook(level, r, e, other, at);
            case Fx.STINK -> stink(level, r, at, Math.max(1.0F, fx.value()));
            case Fx.GIFT_BOOM -> giftBoom(level, r, at, (int) fx.value());
            case Fx.SLEIGH_BOOST -> sleighBoost(level, r, e, at);
            case Fx.VICTORY -> victory(level, r, at);
            case Fx.FROST -> frost(level, r, at, Math.max(1.0F, fx.value()));
            default -> {
            }
        }
    }

    // ------------------------------------------------------------------ helpers

    public static @Nullable Particle spawn(ParticleOptions type, double x, double y, double z, double vx, double vy, double vz) {
        return Minecraft.getInstance().particleEngine.createParticle(type, x, y, z, vx, vy, vz);
    }

    /** A particle of the mod in a colour (0xRRGGBB). */
    public static @Nullable Particle tinted(ParticleOptions type, int rgb, double x, double y, double z, double vx, double vy, double vz) {
        Particle p = spawn(type, x, y, z, vx, vy, vz);
        if (p instanceof SingleQuadParticle q) {
            q.setColor((rgb >> 16 & 255) / 255.0F, (rgb >> 8 & 255) / 255.0F, (rgb & 255) / 255.0F);
        }
        return p;
    }

    private static int wrapColor(int wrap) {
        return WRAP[Math.floorMod(wrap, WRAP.length)];
    }

    private static double spread(RandomSource r, double k) {
        return (r.nextDouble() - 0.5) * 2.0 * k;
    }

    /** A burst of confetti going up in a cone; every other scrap in {@code main}, the rest in Christmas colours. */
    public static void confetti(ClientLevel level, RandomSource r, Vec3 at, int count, double speed, int main) {
        for (int i = 0; i < count; i++) {
            double a = r.nextDouble() * Mth.TWO_PI;
            double s = speed * (0.4 + r.nextDouble() * 0.8);
            double up = speed * (0.7 + r.nextDouble() * 0.9);
            Particle p = spawn(ModParticles.CONFETTI, at.x, at.y, at.z, Math.cos(a) * s * 0.55, up, Math.sin(a) * s * 0.55);
            if (p instanceof SingleQuadParticle q && i % 2 == 0) {
                q.setColor((main >> 16 & 255) / 255.0F, (main >> 8 & 255) / 255.0F, (main & 255) / 255.0F);
            }
        }
        for (int i = 0; i < count / 6; i++) {
            tinted(ModParticles.GLITTER, i % 2 == 0 ? 0xFFE58A : 0xFFFFFF, at.x, at.y, at.z, spread(r, 0.25), 0.1 + r.nextDouble() * 0.3, spread(r, 0.25));
        }
    }

    private static void ring(ParticleOptions type, int rgb, Vec3 at, int count, double speed, double up) {
        for (int i = 0; i < count; i++) {
            double a = i * Mth.TWO_PI / count;
            tinted(type, rgb, at.x, at.y, at.z, Math.cos(a) * speed, up, Math.sin(a) * speed);
        }
    }

    // ------------------------------------------------------------------ kinds

    /** Santa's spanking: stars and a red flash off the elf's bottom. */
    private static void spank(ClientLevel level, RandomSource r, @Nullable Entity elf, @Nullable Entity santa, Vec3 at) {
        Vec3 back = Vec3.ZERO;
        if (elf != null) {
            Vec3 look = Vec3.directionFromRotation(0.0F, elf.getYRot());
            back = look.scale(-0.28);
        }
        Vec3 c = at.add(back);
        for (int i = 0; i < 14; i++) {
            spawn(ParticleTypes.CRIT, c.x, c.y, c.z, spread(r, 0.5), 0.1 + r.nextDouble() * 0.35, spread(r, 0.5));
        }
        for (int i = 0; i < 10; i++) {
            tinted(ModParticles.GLITTER, i % 3 == 0 ? 0xFFFFFF : 0xFF3A3A, c.x, c.y, c.z, spread(r, 0.3), 0.08 + r.nextDouble() * 0.2, spread(r, 0.3));
        }
        spawn(ParticleTypes.SWEEP_ATTACK, c.x, c.y, c.z, 0.0, 0.0, 0.0);
    }

    /** Coal: black dust and lumps of coal flying out. */
    private static void coal(ClientLevel level, RandomSource r, @Nullable Entity e, Vec3 at) {
        Vec3 c = e != null ? e.position().add(0.0, e.getBbHeight() * 0.6, 0.0) : at.add(0.0, 0.4, 0.0);
        ItemParticleOption lump = new ItemParticleOption(ParticleTypes.ITEM, Items.COAL);
        for (int i = 0; i < 14; i++) {
            spawn(lump, c.x, c.y, c.z, spread(r, 0.18), 0.12 + r.nextDouble() * 0.25, spread(r, 0.18));
        }
        for (int i = 0; i < 10; i++) {
            spawn(ParticleTypes.LARGE_SMOKE, c.x + spread(r, 0.4), c.y + spread(r, 0.3), c.z + spread(r, 0.4), 0.0, 0.03, 0.0);
        }
        for (int i = 0; i < 4; i++) {
            spawn(ParticleTypes.ANGRY_VILLAGER, c.x + spread(r, 0.5), c.y + 0.5 + r.nextDouble() * 0.4, c.z + spread(r, 0.5), 0.0, 0.0, 0.0);
        }
    }

    /** HO HO HO: a golden ring that runs out over the ground, notes and snow around Santa. */
    private static void hoHoHo(ClientLevel level, RandomSource r, @Nullable Entity santa, Vec3 at) {
        Vec3 feet = santa != null ? santa.position() : at;
        Vec3 head = santa != null ? feet.add(0.0, santa.getBbHeight() + 0.3, 0.0) : feet.add(0.0, 2.2, 0.0);
        ring(ModParticles.GLITTER, 0xFFD040, feet.add(0.0, 0.15, 0.0), 48, 0.9, 0.02);
        ring(ModParticles.GLITTER, 0xFFFFFF, feet.add(0.0, 0.25, 0.0), 32, 0.6, 0.05);
        for (int i = 0; i < 7; i++) {
            spawn(ParticleTypes.NOTE, head.x + spread(r, 0.7), head.y + r.nextDouble() * 0.5, head.z + spread(r, 0.7), r.nextDouble(), 0.0, 0.0);
        }
        for (int i = 0; i < 60; i++) {
            double a = r.nextDouble() * Mth.TWO_PI;
            double d = 1.0 + r.nextDouble() * 4.0;
            spawn(ParticleTypes.SNOWFLAKE, feet.x + Math.cos(a) * d, feet.y + 0.5 + r.nextDouble() * 2.5, feet.z + Math.sin(a) * d,
                    Math.cos(a) * 0.12, 0.02, Math.sin(a) * 0.12);
        }
        confetti(level, r, head, 24, 0.3, 0xE8202A);
    }

    /** The elf's fart: glitter in the elf's colour out of the bottom, a little green cloud left behind. */
    private static void fart(ClientLevel level, RandomSource r, @Nullable Entity elf, Vec3 at, int rgb) {
        Vec3 bottom = at.add(0.0, 0.45, 0.0);
        Vec3 back = Vec3.ZERO;
        if (elf != null) {
            back = Vec3.directionFromRotation(0.0F, elf.getYRot()).scale(-1.0);
            bottom = elf.position().add(0.0, elf.getBbHeight() * 0.42, 0.0).add(back.scale(0.2));
        }
        for (int i = 0; i < 36; i++) {
            int c = i % 4 == 0 ? 0xFFFFFF : i % 4 == 1 ? 0xFFE070 : rgb;
            tinted(ModParticles.GLITTER, c, bottom.x, bottom.y, bottom.z,
                    back.x * 0.25 + spread(r, 0.22), -0.12 - r.nextDouble() * 0.25, back.z * 0.25 + spread(r, 0.22));
        }
        for (int i = 0; i < 7; i++) {
            spawn(ModParticles.STINK, bottom.x + spread(r, 0.3), bottom.y - 0.3 + spread(r, 0.2), bottom.z + spread(r, 0.3),
                    back.x * 0.04 + spread(r, 0.03), 0.0, back.z * 0.04 + spread(r, 0.03));
        }
        // a rainbow of confetti for the very best farts
        if (r.nextInt(4) == 0) {
            confetti(level, r, bottom, 18, 0.25, rgb);
        }
    }

    /** A poke in Santa's belly: a jolly puff of sparkles at the front of the coat. */
    private static void belly(ClientLevel level, RandomSource r, @Nullable Entity santa, @Nullable Entity elf, Vec3 at) {
        Vec3 c = at;
        if (santa != null) {
            Vec3 front = Vec3.directionFromRotation(0.0F, santa.getYRot()).scale(0.45);
            c = santa.position().add(0.0, santa.getBbHeight() * 0.48, 0.0).add(front);
        }
        for (int i = 0; i < 10; i++) {
            tinted(ModParticles.GLITTER, i % 2 == 0 ? 0xFFFFFF : 0xFFD040, c.x, c.y, c.z, spread(r, 0.2), 0.1 + r.nextDouble() * 0.15, spread(r, 0.2));
        }
        spawn(ParticleTypes.HEART, c.x, c.y + 0.4, c.z, 0.0, 0.0, 0.0);
    }

    /** A bauble bomb: shards of coloured glass and a bang. */
    private static void bauble(ClientLevel level, RandomSource r, Vec3 at, int rgb) {
        spawn(ParticleTypes.EXPLOSION, at.x, at.y, at.z, 1.0, 0.0, 0.0);
        for (int i = 0; i < 40; i++) {
            Vec3 v = new Vec3(spread(r, 1), spread(r, 1), spread(r, 1)).normalize().scale(0.25 + r.nextDouble() * 0.35);
            tinted(ModParticles.GLITTER, i % 5 == 0 ? 0xFFFFFF : rgb, at.x, at.y, at.z, v.x, v.y + 0.1, v.z);
        }
        for (int i = 0; i < 16; i++) {
            spawn(ParticleTypes.FIREWORK, at.x, at.y, at.z, spread(r, 0.3), r.nextDouble() * 0.3, spread(r, 0.3));
        }
        spawn(ColorParticleOption.create(ParticleTypes.FLASH, 0xFF000000 | rgb), at.x, at.y, at.z, 0.0, 0.0, 0.0);
    }

    /** The star wand's bolt hits: a golden flash and stars. */
    private static void starHit(ClientLevel level, RandomSource r, Vec3 at) {
        spawn(ColorParticleOption.create(ParticleTypes.FLASH, 0xFFFFE070), at.x, at.y, at.z, 0.0, 0.0, 0.0);
        for (int i = 0; i < 26; i++) {
            Vec3 v = new Vec3(spread(r, 1), spread(r, 1), spread(r, 1)).normalize().scale(0.18 + r.nextDouble() * 0.25);
            tinted(ModParticles.GLITTER, i % 3 == 0 ? 0xFFFFFF : 0xFFD040, at.x, at.y, at.z, v.x, v.y, v.z);
        }
        for (int i = 0; i < 8; i++) {
            spawn(ParticleTypes.END_ROD, at.x, at.y, at.z, spread(r, 0.12), spread(r, 0.12), spread(r, 0.12));
        }
    }

    /** The Giant Reindeer's poop bomb: lumps everywhere, smears on the ground, a stinking cloud. */
    private static void poop(ClientLevel level, RandomSource r, Vec3 at, float radius) {
        spawn(ParticleTypes.EXPLOSION, at.x, at.y + 0.5, at.z, 1.0, 0.0, 0.0);
        for (int i = 0; i < 70; i++) {
            double a = r.nextDouble() * Mth.TWO_PI;
            double s = 0.15 + r.nextDouble() * 0.35 * radius / 4.0;
            spawn(ModParticles.POOP, at.x, at.y + 0.3, at.z, Math.cos(a) * s, 0.25 + r.nextDouble() * 0.45, Math.sin(a) * s);
        }
        stink(level, r, at, radius);
    }

    /** A stinking cloud: green puffs in a ring that drift and swell. */
    private static void stink(ClientLevel level, RandomSource r, Vec3 at, float radius) {
        int n = Math.round(10 + radius * 6);
        for (int i = 0; i < n; i++) {
            double a = r.nextDouble() * Mth.TWO_PI;
            double d = Math.sqrt(r.nextDouble()) * radius;
            Particle p = spawn(ModParticles.STINK, at.x + Math.cos(a) * d, at.y + 0.2 + r.nextDouble() * 1.2, at.z + Math.sin(a) * d,
                    Math.cos(a) * 0.02, 0.01, Math.sin(a) * 0.02);
            if (p instanceof StinkParticle s) {
                s.shape(0.6F, 60 + r.nextInt(50));
            }
        }
        for (int i = 0; i < 12; i++) {
            spawn(ParticleTypes.SNEEZE, at.x + spread(r, radius * 0.6), at.y + 0.5 + r.nextDouble(), at.z + spread(r, radius * 0.6), 0.0, 0.05, 0.0);
        }
    }

    /** The nutcracker's low blow: a crack of stars. */
    private static void nutCrit(ClientLevel level, RandomSource r, @Nullable Entity target, Vec3 at) {
        Vec3 c = target != null ? target.position().add(0.0, target.getBbHeight() * 0.45, 0.0) : at.add(0.0, 0.8, 0.0);
        for (int i = 0; i < 22; i++) {
            spawn(ParticleTypes.CRIT, c.x, c.y, c.z, spread(r, 0.6), r.nextDouble() * 0.5, spread(r, 0.6));
        }
        for (int i = 0; i < 12; i++) {
            spawn(ParticleTypes.ENCHANTED_HIT, c.x, c.y, c.z, spread(r, 0.5), r.nextDouble() * 0.4, spread(r, 0.5));
        }
        // little stars round the head
        Vec3 head = target != null ? target.position().add(0.0, target.getBbHeight() + 0.25, 0.0) : at.add(0.0, 2.0, 0.0);
        for (int i = 0; i < 8; i++) {
            double a = i * Mth.TWO_PI / 8;
            tinted(ModParticles.GLITTER, 0xFFE860, head.x + Math.cos(a) * 0.45, head.y, head.z + Math.sin(a) * 0.45, -Math.sin(a) * 0.06, 0.0, Math.cos(a) * 0.06);
        }
    }

    /** The candy cane's hook: a red and white trail from the victim to whoever pulled. */
    private static void hook(ClientLevel level, RandomSource r, @Nullable Entity target, @Nullable Entity player, Vec3 at) {
        Vec3 from = target != null ? target.position().add(0.0, target.getBbHeight() * 0.6, 0.0) : at;
        Vec3 to = player != null ? player.position().add(0.0, player.getBbHeight() * 0.6, 0.0) : from;
        int n = Math.max(4, (int) (from.distanceTo(to) * 4));
        for (int i = 0; i <= n; i++) {
            Vec3 p = from.lerp(to, (double) i / n);
            tinted(ModParticles.GLITTER, (i / 2) % 2 == 0 ? 0xE8202A : 0xFFFFFF, p.x, p.y, p.z, 0.0, 0.02, 0.0);
        }
    }

    /** A bomb gift from the Giant Reindeer blows: wrapping paper and a big bang. */
    private static void giftBoom(ClientLevel level, RandomSource r, Vec3 at, int wrap) {
        spawn(ParticleTypes.EXPLOSION_EMITTER, at.x, at.y, at.z, 1.0, 0.0, 0.0);
        confetti(level, r, at.add(0.0, 0.3, 0.0), 110, 0.75, wrapColor(wrap));
        for (int i = 0; i < 12; i++) {
            spawn(ParticleTypes.LARGE_SMOKE, at.x + spread(r, 1.5), at.y + r.nextDouble() * 1.5, at.z + spread(r, 1.5), 0.0, 0.04, 0.0);
        }
    }

    /** Stardust in the sleigh: a golden burst behind it. */
    private static void sleighBoost(ClientLevel level, RandomSource r, @Nullable Entity sleigh, Vec3 at) {
        for (int i = 0; i < 40; i++) {
            Vec3 v = new Vec3(spread(r, 1), r.nextDouble(), spread(r, 1)).normalize().scale(0.15 + r.nextDouble() * 0.3);
            tinted(ModParticles.GLITTER, i % 3 == 0 ? 0xFFFFFF : 0xFFD040, at.x, at.y, at.z, v.x, v.y, v.z);
        }
        for (int i = 0; i < 6; i++) {
            spawn(ParticleTypes.END_ROD, at.x, at.y, at.z, spread(r, 0.1), 0.1 + r.nextDouble() * 0.1, spread(r, 0.1));
        }
    }

    /** The Giant Reindeer is beaten: fireworks and confetti everywhere. */
    private static void victory(ClientLevel level, RandomSource r, Vec3 at) {
        for (int i = 0; i < 8; i++) {
            double a = i * Mth.TWO_PI / 8;
            IntList colors = IntList.of(WRAP[i % WRAP.length], 0xFFFFFF, 0xF3C33B);
            FireworkExplosion boom = new FireworkExplosion(i % 3 == 0 ? FireworkExplosion.Shape.STAR : i % 3 == 1 ? FireworkExplosion.Shape.LARGE_BALL
                    : FireworkExplosion.Shape.BURST, colors, IntList.of(0xFFFFFF), true, true);
            level.createFireworks(at.x + Math.cos(a) * 10, at.y + 8 + r.nextDouble() * 10, at.z + Math.sin(a) * 10, 0.0, 0.0, 0.0, List.of(boom), true);
        }
        confetti(level, r, at.add(0.0, 2.0, 0.0), 160, 0.9, 0xE8202A);
    }

    /** The blizzard: a swirl of snow. */
    private static void frost(ClientLevel level, RandomSource r, Vec3 at, float radius) {
        Vec3 eye = Minecraft.getInstance().gameRenderer.mainCamera().position();
        int n = Math.round(30 + radius * 10);
        for (int i = 0; i < n; i++) {
            double a = r.nextDouble() * Mth.TWO_PI;
            double d = Math.sqrt(r.nextDouble()) * radius;
            double x = at.x + Math.cos(a) * d;
            double y = at.y + r.nextDouble() * 2.5;
            double z = at.z + Math.sin(a) * d;
            // round and round
            double vx = -Math.sin(a) * 0.25;
            double vz = Math.cos(a) * 0.25;
            if (passesEye(eye, x, y, z, vx, vz)) {
                continue;
            }
            spawn(ParticleTypes.SNOWFLAKE, x, y, z, vx, 0.02 + r.nextDouble() * 0.05, vz);
        }
        for (int i = 0; i < 10; i++) {
            spawn(ParticleTypes.ITEM_SNOWBALL, at.x + spread(r, radius * 0.5), at.y + r.nextDouble(), at.z + spread(r, radius * 0.5), 0.0, 0.1, 0.0);
        }
        for (int i = 0; i < 6; i++) {
            spawn(ParticleTypes.CLOUD, at.x + spread(r, radius * 0.5), at.y + 0.3 + r.nextDouble(), at.z + spread(r, radius * 0.5), 0.0, 0.02, 0.0);
        }
    }

    /**
     * Whether a snowflake would drift right past the camera: up close it becomes a huge square in front of the
     * eyes. A snowflake keeps 95% of its speed every tick, so it drifts at most 20 times its starting speed.
     */
    private static boolean passesEye(Vec3 eye, double x, double y, double z, double vx, double vz) {
        for (int k = 0; k <= 4; k++) {
            double travel = 20.0 * k / 4.0;
            double dx = x + vx * travel - eye.x;
            double dy = y - eye.y;
            double dz = z + vz * travel - eye.z;
            if (dx * dx + dy * dy + dz * dz < 1.6 * 1.6) {
                return true;
            }
        }
        return false;
    }
}
