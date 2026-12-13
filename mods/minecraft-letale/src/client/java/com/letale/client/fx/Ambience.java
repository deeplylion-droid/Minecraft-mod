package com.letale.client.fx;

import com.letale.ModSounds;
import com.letale.client.particle.LetaleParticle;
import com.letale.client.particle.LetaleParticle.Kind;
import com.letale.data.Look;
import com.letale.data.ModData;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * What warns you, every tick, on the client: the nuclear creeper beeps faster and faster while it
 * swells and a Geiger counter clicks when one is near (even behind a wall), rabid animals foam at the
 * mouth, and the others' wounds show: sparks on who is charged, drops of blood, green motes of
 * radiation, sweat of the fever.
 */
public final class Ambience {
    private Ambience() {
    }

    /** Within this many blocks the Geiger counter feels a creeper. */
    public static final double GEIGER_RANGE = 12.0;
    private static final Map<Integer, Integer> NEXT_BEEP = new HashMap<>();
    private static int geigerWait;
    private static int ticks;

    public static void reset() {
        NEXT_BEEP.clear();
        geigerWait = 0;
    }

    public static void tick(Minecraft mc) {
        ClientLevel level = mc.level;
        LocalPlayer me = mc.player;
        if (level == null || me == null || mc.isPaused()) {
            return;
        }
        ticks++;
        RandomSource r = level.getRandom();
        double nearestCreeper = Double.MAX_VALUE;
        for (Entity e : level.entitiesForRendering()) {
            if (e instanceof Creeper creeper && creeper.isAlive()) {
                double d = creeper.distanceTo(me);
                nearestCreeper = Math.min(nearestCreeper, d);
                beep(level, creeper);
            } else if (e instanceof LivingEntity living && living.isAlive()) {
                if (Boolean.TRUE.equals(e.getAttached(ModData.RABID))) {
                    foam(mc, level, living, r);
                }
                if (e instanceof Player p) {
                    wounds(mc, level, p, r);
                }
            }
        }
        // the Geiger counter: faster the closer the bomb
        if (nearestCreeper < GEIGER_RANGE) {
            if (--geigerWait <= 0) {
                float k = (float) (1.0 - nearestCreeper / GEIGER_RANGE);
                level.playLocalSound(me.getX(), me.getEyeY(), me.getZ(), ModSounds.GEIGER, SoundSource.HOSTILE, 0.25F + 0.55F * k,
                        0.9F + r.nextFloat() * 0.25F, false);
                geigerWait = Math.max(1, (int) (14 - 12 * k) + r.nextInt(Math.max(1, (int) (8 - 7 * k))));
            }
        }
    }

    private static void beep(ClientLevel level, Creeper creeper) {
        float swell = creeper.getSwelling(0.0F);
        int id = creeper.getId();
        if (swell <= 0.01F) {
            NEXT_BEEP.remove(id);
            return;
        }
        int next = NEXT_BEEP.getOrDefault(id, 0);
        if (ticks >= next) {
            level.playLocalSound(creeper.getX(), creeper.getY() + 1.0, creeper.getZ(), ModSounds.NUKE_BEEP, SoundSource.HOSTILE, 1.0F,
                    1.0F + swell * 0.6F, false);
            NEXT_BEEP.put(id, ticks + Math.max(2, Math.round(9 - 7 * swell)));
        }
    }

    /** Particles born this close to the camera become big squares in front of the eyes: they are skipped. */
    private static boolean nearCamera(Minecraft mc, double x, double y, double z, double d) {
        Vec3 cam = mc.gameRenderer.mainCamera().position();
        return cam.distanceToSqr(x, y, z) < d * d;
    }

    private static boolean seenFromInside(Minecraft mc, Entity e) {
        return e == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson();
    }

    private static void foam(Minecraft mc, ClientLevel level, LivingEntity e, RandomSource r) {
        if (r.nextInt(3) != 0) {
            return;
        }
        float yaw = e.getYHeadRot() * Mth.DEG_TO_RAD;
        double reach = e.getBbWidth() * 0.5 + 0.25;
        Vec3 mouth = new Vec3(e.getX() - Mth.sin(yaw) * reach, e.getEyeY() - 0.2, e.getZ() + Mth.cos(yaw) * reach);
        if (!nearCamera(mc, mouth.x, mouth.y, mouth.z, 1.3)) {
            LetaleParticle.spawn(Kind.FOAM, mouth.x, mouth.y, mouth.z, r.nextGaussian() * 0.01, -0.01, r.nextGaussian() * 0.01);
        }
        double cloudY = e.getY() + e.getBbHeight() + 0.35;
        if (r.nextInt(6) == 0 && !nearCamera(mc, mouth.x, cloudY, mouth.z, 3.0)) {
            level.addParticle(ParticleTypes.ANGRY_VILLAGER, mouth.x, cloudY, mouth.z, 0, 0, 0);
        }
    }

    private static void wounds(Minecraft mc, ClientLevel level, Player p, RandomSource r) {
        Look look = ModData.look(p);
        if (look.flags() == 0 || seenFromInside(mc, p) || nearCamera(mc, p.getX(), p.getY() + p.getBbHeight() * 0.5, p.getZ(), 1.6)) {
            return;
        }
        double w = p.getBbWidth() * 0.6;
        if (look.has(Look.ELECTRIFIED)) {
            for (int i = 0; i < 3; i++) {
                LetaleParticle.spawn(Kind.SPARK, p.getX() + r.nextGaussian() * w, p.getY() + r.nextDouble() * p.getBbHeight(),
                        p.getZ() + r.nextGaussian() * w, 0, 0, 0);
            }
        }
        if (look.has(Look.BLEEDING) && r.nextInt(5) == 0) {
            LetaleParticle.spawn(Kind.BLOOD, p.getX() + r.nextGaussian() * 0.2, p.getY() + p.getBbHeight() * (0.3 + r.nextDouble() * 0.4),
                    p.getZ() + r.nextGaussian() * 0.2, 0, -0.02, 0);
        }
        if (look.has(Look.RADIATED) && r.nextInt(3) == 0) {
            LetaleParticle.spawn(Kind.RADIATION, p.getX() + r.nextGaussian() * w, p.getY() + r.nextDouble() * p.getBbHeight(),
                    p.getZ() + r.nextGaussian() * w, 0, 0.01, 0);
        }
        if (look.has(Look.FEVER) && r.nextInt(8) == 0) {
            level.addParticle(ParticleTypes.FALLING_WATER, p.getX() + r.nextGaussian() * 0.15, p.getEyeY() + 0.1, p.getZ() + r.nextGaussian() * 0.15, 0, 0, 0);
        }
        if (look.has(Look.TURNING) && r.nextInt(10) == 0) {
            LetaleParticle g = LetaleParticle.spawn(Kind.GAS, p.getX() + r.nextGaussian() * 0.2, p.getY() + p.getBbHeight() * 0.6,
                    p.getZ() + r.nextGaussian() * 0.2, 0, 0.01, 0);
            if (g != null) {
                g.shape(0.15F, 1.02F, 30);
            }
        }
    }
}
