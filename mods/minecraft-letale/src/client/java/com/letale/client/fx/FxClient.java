package com.letale.client.fx;

import com.letale.ModSounds;
import com.letale.client.hud.Overlays;
import com.letale.client.particle.LetaleParticle;
import com.letale.client.particle.LetaleParticle.Kind;
import com.letale.net.Net;
import com.letale.util.Fx;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Draws what the server sends with {@link Fx}: shots, nuclear blasts, grit from a ceiling about to
 * fall, gas, vomit, splinters, leeches, hearts... The sounds are played by the server; here only what
 * one sees. Particles are never made right in front of one's own eyes (they would be huge squares).
 */
public final class FxClient {
    private FxClient() {
    }

    /** Grit falling from a ceiling for a while. */
    private static final class Grit {
        final Vec3 at;
        final float radius;
        int left = 50;

        Grit(Vec3 at, float radius) {
            this.at = at;
            this.radius = radius;
        }
    }

    private static final List<Grit> GRIT = new ArrayList<>();
    /** Particles closer than this to the camera are not made. */
    private static final double NEAR = 1.6;

    public static void reset() {
        GRIT.clear();
        GAS.clear();
    }

    public static void receive(Net.Fx fx) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        LocalPlayer me = mc.player;
        if (level == null || me == null) {
            return;
        }
        Vec3 at = new Vec3(fx.x(), fx.y(), fx.z());
        Entity entity = fx.entity() >= 0 ? level.getEntity(fx.entity()) : null;
        switch (fx.kind()) {
            case Fx.NUKE -> Nukes.explode(at, fx.value());
            case Fx.RADZONE -> Nukes.zone(at, fx.value(), fx.x2());
            case Fx.SHOT -> shot(mc, level, me, entity, fx.other() >= 0 ? level.getEntity(fx.other()) : null, at, new Vec3(fx.x2(), fx.y2(), fx.z2()));
            case Fx.SHAKE -> Shake.kick(fx.value());
            case Fx.HURT -> Overlays.hurt(fx.value());
            case Fx.FLASH -> Overlays.flash(fx.value());
            case Fx.DUST -> {
                GRIT.add(new Grit(at, fx.value()));
                if (me.position().distanceTo(at) < fx.value() + 6.0) {
                    Shake.kick(0.25F);
                }
            }
            case Fx.GAS -> gas(level, at, fx.value());
            case Fx.VOMIT -> {
                if (entity instanceof LivingEntity living) {
                    vomit(mc, level, living);
                }
            }
            case Fx.SPLINTER -> {
                if (entity != null) {
                    splinter(mc, level, entity);
                }
            }
            case Fx.TOSS -> {
                if (entity != null) {
                    around(mc, level, entity, ParticleTypes.PORTAL, 40, 1.0);
                    if (entity == me) {
                        Shake.kick(0.6F);
                    }
                }
            }
            case Fx.HEART -> {
                if (entity != null) {
                    around(mc, level, entity, ParticleTypes.HEART, 12, 0.6);
                    around(mc, level, entity, ParticleTypes.HAPPY_VILLAGER, 16, 0.4);
                }
            }
            case Fx.EGG_BURST -> eggBurst(level, at);
            case Fx.LEECH_OFF -> {
                if (entity != null) {
                    around(mc, level, entity, ParticleTypes.SMOKE, 18 + 6 * (int) fx.value(), 0.2);
                    around(mc, level, entity, ParticleTypes.SMALL_FLAME, 6 + 2 * (int) fx.value(), 0.1);
                }
            }
            case Fx.COUGH -> {
                if (entity instanceof LivingEntity living) {
                    cough(mc, level, living, fx.value() > 0.5F);
                }
            }
            case Fx.WEB -> burst(mc, level, at, new BlockParticleOption(ParticleTypes.BLOCK, Blocks.COBWEB.defaultBlockState()), 30, 0.25);
            default -> com.letale.client.illness.IllnessClient.receive(fx);
        }
    }

    public static void tick(Minecraft mc) {
        ClientLevel level = mc.level;
        if (level == null) {
            GRIT.clear();
        GAS.clear();
            return;
        }
        RandomSource r = level.getRandom();
        for (Iterator<Grit> it = GRIT.iterator(); it.hasNext(); ) {
            Grit g = it.next();
            if (--g.left <= 0) {
                it.remove();
                continue;
            }
            int n = g.left > 30 ? 3 : 7;
            for (int i = 0; i < n; i++) {
                double a = r.nextDouble() * Math.PI * 2.0;
                double d = Math.sqrt(r.nextDouble()) * g.radius;
                double x = g.at.x + Math.cos(a) * d;
                double z = g.at.z + Math.sin(a) * d;
                double y = ceiling(level, x, g.at.y, z);
                if (y < 0 || nearCamera(mc, x, y, z)) {
                    continue;
                }
                level.addParticle(com.letale.ModParticles.DUST, x, y - 0.05, z, 0.0, -0.02, 0.0);
                if (r.nextInt(5) == 0) {
                    BlockState rock = level.getBlockState(BlockPos.containing(x, y + 0.1, z));
                    if (!rock.isAir()) {
                        level.addParticle(new BlockParticleOption(ParticleTypes.FALLING_DUST, rock), x, y - 0.05, z, 0, 0, 0);
                    }
                }
            }
        }
    }

    /** The underside of the first solid block above x y z (within 6 blocks), or -1. */
    private static double ceiling(ClientLevel level, double x, double y, double z) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int dy = 0; dy < 7; dy++) {
            pos.set(x, y + dy, z);
            if (!level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()) {
                return pos.getY();
            }
        }
        return -1;
    }

    private static boolean nearCamera(Minecraft mc, double x, double y, double z) {
        Vec3 cam = mc.gameRenderer.mainCamera().position();
        return cam.distanceToSqr(x, y, z) < NEAR * NEAR;
    }

    /** Is this entity the one we look out of, in first person? */
    private static boolean seenFromInside(Minecraft mc, Entity e) {
        return e == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson();
    }

    // ------------------------------------------------------------------ shots

    private static void shot(Minecraft mc, ClientLevel level, LocalPlayer me, @Nullable Entity shooter, @Nullable Entity target, Vec3 from, Vec3 to) {
        Lasers.tracer(from, to);
        RandomSource r = level.getRandom();
        // muzzle: flash and smoke (not in front of one's own eyes)
        if (!nearCamera(mc, from.x, from.y, from.z)) {
            Vec3 dir = to.subtract(from).normalize();
            for (int i = 0; i < 8; i++) {
                level.addParticle(ParticleTypes.SMOKE, from.x + dir.x * 0.2, from.y + dir.y * 0.2, from.z + dir.z * 0.2,
                        dir.x * 0.06 + r.nextGaussian() * 0.01, dir.y * 0.06 + 0.01, dir.z * 0.06 + r.nextGaussian() * 0.01);
            }
            level.addParticle(ParticleTypes.FLAME, from.x + dir.x * 0.25, from.y + dir.y * 0.25, from.z + dir.z * 0.25, dir.x * 0.05, dir.y * 0.05, dir.z * 0.05);
        }
        // the hit
        if (!nearCamera(mc, to.x, to.y, to.z)) {
            if (target instanceof LivingEntity) {
                for (int i = 0; i < 14; i++) {
                    LetaleParticle.spawn(Kind.BLOOD, to.x, to.y, to.z, r.nextGaussian() * 0.12, 0.08 + r.nextDouble() * 0.15, r.nextGaussian() * 0.12);
                }
            } else {
                Vec3 into = to.add(to.subtract(from).normalize().scale(0.1));
                BlockState block = level.getBlockState(BlockPos.containing(into));
                if (!block.isAir()) {
                    burst(mc, level, to, new BlockParticleOption(ParticleTypes.BLOCK, block), 14, 0.18);
                }
                for (int i = 0; i < 4; i++) {
                    level.addParticle(ParticleTypes.SMOKE, to.x, to.y, to.z, r.nextGaussian() * 0.02, 0.03, r.nextGaussian() * 0.02);
                }
                level.addParticle(ParticleTypes.CRIT, to.x, to.y, to.z, 0, 0.1, 0);
            }
        }
        // a bullet that flies past your head whizzes
        if (shooter != me && target != me) {
            Vec3 eye = me.getEyePosition();
            Vec3 d = to.subtract(from);
            double len2 = d.lengthSqr();
            if (len2 > 1.0E-4) {
                double t = Mth.clamp(eye.subtract(from).dot(d) / len2, 0.0, 1.0);
                Vec3 near = from.add(d.scale(t));
                if (near.distanceTo(eye) < 3.0 && t > 0.05) {
                    level.playLocalSound(near.x, near.y, near.z, ModSounds.BULLET_WHIZ, SoundSource.HOSTILE, 1.0F, 0.9F + r.nextFloat() * 0.2F, false);
                }
            }
        }
    }

    // ------------------------------------------------------------------ bodies

    /** Where the mouth of {@code e} is, and where it looks. */
    private static Vec3 mouth(LivingEntity e) {
        return e.getEyePosition().add(e.getLookAngle().scale(0.3)).add(0, -0.12, 0);
    }

    private static void vomit(Minecraft mc, ClientLevel level, LivingEntity e) {
        RandomSource r = level.getRandom();
        Vec3 look = e.getLookAngle();
        Vec3 from = mouth(e);
        if (seenFromInside(mc, e)) {
            // seen from inside: the stream falls from under your chin, a little ahead
            from = e.getEyePosition().add(look.x * 1.1, -0.55, look.z * 1.1);
        }
        for (int i = 0; i < 26; i++) {
            double s = 0.18 + r.nextDouble() * 0.16;
            LetaleParticle.spawn(Kind.VOMIT, from.x, from.y, from.z, look.x * s + r.nextGaussian() * 0.03, -0.02 + r.nextDouble() * 0.08,
                    look.z * s + r.nextGaussian() * 0.03);
        }
        if (e == mc.player) {
            Shake.kick(0.35F);
        }
    }

    private static void cough(Minecraft mc, ClientLevel level, LivingEntity e, boolean bad) {
        RandomSource r = level.getRandom();
        Vec3 look = e.getLookAngle();
        Vec3 from = seenFromInside(mc, e) ? e.getEyePosition().add(look.scale(1.5)).add(0, -0.25, 0) : mouth(e);
        int n = bad ? 9 : 5;
        for (int i = 0; i < n; i++) {
            LetaleParticle p = LetaleParticle.spawn(Kind.GAS, from.x, from.y, from.z, look.x * 0.08 + r.nextGaussian() * 0.015,
                    look.y * 0.05 + 0.005, look.z * 0.08 + r.nextGaussian() * 0.015);
            if (p != null) {
                p.shape(0.12F + r.nextFloat() * 0.1F, 1.03F, 25 + r.nextInt(15));
                if (bad) {
                    p.tint(0.75F, 0.55F, 0.55F);
                }
            }
        }
        if (bad && !seenFromInside(mc, e)) {
            for (int i = 0; i < 4; i++) {
                LetaleParticle.spawn(Kind.BLOOD, from.x, from.y, from.z, look.x * 0.15 + r.nextGaussian() * 0.03, 0.03, look.z * 0.15 + r.nextGaussian() * 0.03);
            }
        }
    }

    private static void splinter(Minecraft mc, ClientLevel level, Entity e) {
        if (e == mc.player) {
            Overlays.hurt(0.35F);
            Shake.kick(0.3F);
        }
        if (seenFromInside(mc, e) || !(e instanceof LivingEntity living)) {
            return;
        }
        // from the right hand
        float yaw = living.yBodyRot * Mth.DEG_TO_RAD;
        Vec3 hand = e.position().add(-Mth.cos(yaw) * 0.38, e.getBbHeight() * 0.42, -Mth.sin(yaw) * 0.38).add(living.getLookAngle().scale(0.35));
        RandomSource r = level.getRandom();
        BlockParticleOption wood = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.OAK_LOG.defaultBlockState());
        for (int i = 0; i < 12; i++) {
            level.addParticle(wood, hand.x, hand.y, hand.z, r.nextGaussian() * 0.1, 0.1 + r.nextDouble() * 0.1, r.nextGaussian() * 0.1);
        }
        for (int i = 0; i < 6; i++) {
            LetaleParticle.spawn(Kind.BLOOD, hand.x, hand.y, hand.z, r.nextGaussian() * 0.05, 0.05, r.nextGaussian() * 0.05);
        }
    }

    private static void around(Minecraft mc, ClientLevel level, Entity e, ParticleOptions type, int n, double speed) {
        if (seenFromInside(mc, e)) {
            n /= 3;
        }
        RandomSource r = level.getRandom();
        for (int i = 0; i < n; i++) {
            double a = r.nextDouble() * Math.PI * 2.0;
            double d = e.getBbWidth() * (0.6 + r.nextDouble() * 0.6);
            double x = e.getX() + Math.cos(a) * d;
            double y = e.getY() + r.nextDouble() * e.getBbHeight();
            double z = e.getZ() + Math.sin(a) * d;
            if (nearCamera(mc, x, y, z)) {
                continue;
            }
            level.addParticle(type, x, y, z, Math.cos(a) * 0.05 * speed, 0.05 * speed + r.nextDouble() * 0.05, Math.sin(a) * 0.05 * speed);
        }
    }

    private static void burst(Minecraft mc, ClientLevel level, Vec3 at, ParticleOptions type, int n, double speed) {
        RandomSource r = level.getRandom();
        for (int i = 0; i < n; i++) {
            if (nearCamera(mc, at.x, at.y, at.z)) {
                return;
            }
            level.addParticle(type, at.x, at.y, at.z, r.nextGaussian() * speed, r.nextDouble() * speed * 1.4, r.nextGaussian() * speed);
        }
    }

    private record GasCloud(Vec3 at, float radius, long start) {
    }

    private static final List<GasCloud> GAS = new ArrayList<>();
    /** How long a pocket of gas hangs in the air: as long as the server's cloud. */
    private static final int GAS_TICKS = com.letale.hazard.Mines.GAS_TICKS;

    /** How deep the camera is in a cloud of gas, 0 to 1 (the screen goes green). */
    public static float inGas(Minecraft mc) {
        if (mc.level == null || GAS.isEmpty()) {
            return 0.0F;
        }
        Vec3 cam = mc.gameRenderer.mainCamera().position();
        long now = mc.level.getGameTime();
        float most = 0.0F;
        for (GasCloud g : GAS) {
            long t = now - g.start;
            if (t < 0 || t > GAS_TICKS) {
                continue;
            }
            float grow = Mth.clamp(t / 20.0F, 0.0F, 1.0F);
            float fade = t > GAS_TICKS - 40 ? (GAS_TICKS - t) / 40.0F : 1.0F;
            double d = cam.distanceTo(g.at.add(0, 1.0, 0));
            float in = (float) Mth.clamp(1.0 - d / (g.radius * (0.6 + 0.6 * grow)), 0.0, 1.0);
            most = Math.max(most, Math.min(1.0F, in * 1.6F) * fade);
        }
        return most;
    }

    private static void gas(ClientLevel level, Vec3 at, float radius) {
        GAS.removeIf(g -> level.getGameTime() - g.start > GAS_TICKS);
        GAS.add(new GasCloud(at, radius, level.getGameTime()));
        RandomSource r = level.getRandom();
        for (int i = 0; i < 60; i++) {
            double a = r.nextDouble() * Math.PI * 2.0;
            double s = 0.05 + r.nextDouble() * 0.12;
            LetaleParticle p = LetaleParticle.spawn(Kind.GAS, at.x, at.y + 0.2, at.z, Math.cos(a) * s * radius / 3.0, 0.02 + r.nextDouble() * 0.08,
                    Math.sin(a) * s * radius / 3.0);
            if (p != null) {
                p.shape(0.4F + r.nextFloat() * 0.5F, 1.01F, 80 + r.nextInt(60));
            }
        }
        for (int i = 0; i < 20; i++) {
            level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.STONE.defaultBlockState()), at.x, at.y + 0.1, at.z,
                    r.nextGaussian() * 0.2, 0.2 + r.nextDouble() * 0.2, r.nextGaussian() * 0.2);
        }
    }

    private static void eggBurst(ClientLevel level, Vec3 at) {
        RandomSource r = level.getRandom();
        for (int i = 0; i < 30; i++) {
            level.addParticle(ParticleTypes.ITEM_COBWEB, at.x, at.y, at.z, r.nextGaussian() * 0.15, 0.1 + r.nextDouble() * 0.2, r.nextGaussian() * 0.15);
            level.addParticle(ParticleTypes.ITEM_SLIME, at.x, at.y, at.z, r.nextGaussian() * 0.15, 0.1 + r.nextDouble() * 0.2, r.nextGaussian() * 0.15);
        }
        for (int i = 0; i < 10; i++) {
            LetaleParticle p = LetaleParticle.spawn(Kind.VOMIT, at.x, at.y, at.z, r.nextGaussian() * 0.12, 0.15 + r.nextDouble() * 0.15, r.nextGaussian() * 0.12);
            if (p != null) {
                p.tint(0.85F, 1.0F, 0.8F);
            }
        }
    }
}
