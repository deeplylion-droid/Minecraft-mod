package com.dolci.client;

import com.dolci.client.sound.LoopSound;
import com.dolci.network.Net;
import com.dolci.registry.ModSounds;
import com.dolci.sweet.Effects;
import com.dolci.sweet.Sweet;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** The sweets working on entities, as the client knows them, and their particles. */
public final class ClientEffects {
    private static final Int2ObjectMap<Effects.Active> ACTIVE = new Int2ObjectOpenHashMap<>();
    private static final DustParticleOptions STINK = new DustParticleOptions(new Vector3f(0.45F, 0.7F, 0.12F), 1.2F);
    private static final DustParticleOptions[] DISCO = {
        new DustParticleOptions(new Vector3f(1.0F, 0.2F, 0.6F), 1.0F),
        new DustParticleOptions(new Vector3f(0.2F, 0.8F, 1.0F), 1.0F),
        new DustParticleOptions(new Vector3f(1.0F, 0.9F, 0.2F), 1.0F),
        new DustParticleOptions(new Vector3f(0.5F, 1.0F, 0.3F), 1.0F),
    };

    private ClientEffects() {
    }

    public static void init() {
        Effects.clientLookup = ClientEffects::get;
    }

    public static @Nullable Effects.Active get(Entity entity) {
        Effects.Active a = ACTIVE.get(entity.getId());
        if (a == null) {
            return null;
        }
        long now = entity.level().getGameTime();
        if (now > a.start() + a.duration() + 40) {
            ACTIVE.remove(entity.getId());
            return null;
        }
        return a;
    }

    /** Age of the effect at this moment, with the partial tick. */
    public static float age(Entity entity, Effects.Active a, float partial) {
        return entity.level().getGameTime() - a.start() + partial;
    }

    public static void apply(Net.EffectSync msg) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }
        Entity entity = level.getEntity(msg.entity());
        Sweet sweet = Sweet.byOrdinal(msg.sweet());
        if (sweet == null) {
            ACTIVE.remove(msg.entity());
        } else {
            ACTIVE.put(msg.entity(), new Effects.Active(sweet, msg.start(), msg.duration(), null));
            if (sweet == Sweet.DANCE && entity != null) {
                Minecraft.getInstance().getSoundManager().play(new LoopSound(ModSounds.DISCO_LOOP.get(), entity,
                        e -> Effects.is(e, Sweet.DANCE), 0.9F));
            }
        }
        if (entity != null) {
            entity.refreshDimensions();
        }
    }

    public static void forget(int id) {
        ACTIVE.remove(id);
    }

    public static void clear() {
        ACTIVE.clear();
    }

    /** Particles, every client tick. */
    public static void tick(ClientLevel level) {
        if (ACTIVE.isEmpty()) {
            return;
        }
        List<Integer> gone = new ArrayList<>();
        for (Int2ObjectMap.Entry<Effects.Active> e : ACTIVE.int2ObjectEntrySet()) {
            Entity entity = level.getEntity(e.getIntKey());
            if (entity == null) {
                if (level.getGameTime() > e.getValue().start() + e.getValue().duration() + 40) {
                    gone.add(e.getIntKey());
                }
                continue;
            }
            if (entity instanceof LivingEntity living && !living.isInvisible()) {
                particles(level, living, e.getValue(), (int) (level.getGameTime() - e.getValue().start()));
            }
        }
        for (int id : gone) {
            ACTIVE.remove(id);
        }
    }

    private static boolean firstPerson(Entity entity) {
        Minecraft mc = Minecraft.getInstance();
        return entity == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson();
    }

    /** How close to the camera a flame may get, in blocks. */
    private static final double CAMERA_GAP = 1.2;

    /**
     * Ticks a flame shot from a point with this speed may live before it gets closer than {@link #CAMERA_GAP} to
     * the camera: -1 = it never gets that close, 0 = it starts too close (do not make it). Flames and smoke slow
     * down by 0.96 each tick, so after n ticks they have gone speed × (1 - 0.96^n) / 0.04.
     */
    private static int ticksBeforeCamera(double x, double y, double z, double vx, double vy, double vz, Vec3 cam) {
        double speed = Math.sqrt(vx * vx + vy * vy + vz * vz);
        if (speed < 1.0E-4) {
            return -1;
        }
        double cx = cam.x - x;
        double cy = cam.y - y;
        double cz = cam.z - z;
        double along = (cx * vx + cy * vy + cz * vz) / speed;
        double side2 = cx * cx + cy * cy + cz * cz - along * along;
        if (along <= 0.0 || side2 >= CAMERA_GAP * CAMERA_GAP) {
            return -1;
        }
        double stop = along - Math.sqrt(CAMERA_GAP * CAMERA_GAP - side2);
        if (stop <= 0.1) {
            return 0;
        }
        double k = 1.0 - stop * 0.04 / speed;
        if (k <= 0.0) {
            return -1;
        }
        return Math.max(1, (int) (Math.log(k) / Math.log(0.96)));
    }

    private static void particles(ClientLevel level, LivingEntity e, Effects.Active a, int age) {
        RandomSource r = level.random;
        double x = e.getX();
        double y = e.getY();
        double z = e.getZ();
        float h = e.getBbHeight();
        switch (a.sweet()) {
            case JUMP -> {
                if (!e.onGround() && age % 2 == 0) {
                    level.addParticle(new DustParticleOptions(new Vector3f(0.35F, 0.95F, 0.3F), 1.0F),
                            x + (r.nextDouble() - 0.5) * 0.5, y + 0.1, z + (r.nextDouble() - 0.5) * 0.5, 0, 0, 0);
                }
            }
            case RUN -> {
                double dx = e.getX() - e.xo;
                double dz = e.getZ() - e.zo;
                if (dx * dx + dz * dz > 0.01 && e.onGround()) {
                    level.addParticle(ParticleTypes.CLOUD, x - dx * 2 + (r.nextDouble() - 0.5) * 0.3, y + 0.1,
                            z - dz * 2 + (r.nextDouble() - 0.5) * 0.3, -dx * 0.1, 0.02, -dz * 0.1);
                }
            }
            case BALLOON -> {
                if (age >= Sweet.BALLOON_ZIP) {
                    Vec3 v = new Vec3(e.getX() - e.xo, e.getY() - e.yo, e.getZ() - e.zo);
                    for (int i = 0; i < 2; i++) {
                        level.addParticle(ParticleTypes.CLOUD, x - v.x * 3, y + h * 0.3, z - v.z * 3,
                                -v.x * 0.3 + (r.nextDouble() - 0.5) * 0.05, -v.y * 0.3, -v.z * 0.3 + (r.nextDouble() - 0.5) * 0.05);
                    }
                } else if (age >= Sweet.BALLOON_UP && age % 5 == 0) {
                    level.addParticle(new DustParticleOptions(new Vector3f(1.0F, 0.6F, 0.85F), 1.0F),
                            x + (r.nextDouble() - 0.5) * 1.2, y + r.nextDouble() * h * 1.4, z + (r.nextDouble() - 0.5) * 1.2, 0, 0.02, 0);
                }
            }
            case FIRE -> {
                if (Sweet.fireBurst(age)) {
                    Vec3 look = Vec3.directionFromRotation(e.getXRot(), e.getYHeadRot());
                    boolean fp = firstPerson(e);
                    // in first person the fire starts a little further out (right in front of the eyes the flames
                    // are giant squares) and without the big dark smoke
                    double out = fp ? 1.1 : 0.35;
                    double mx = x + look.x * out;
                    double my = e.getEyeY() - 0.18 + look.y * out;
                    double mz = z + look.z * out;
                    Minecraft mc = Minecraft.getInstance();
                    Vec3 cam = mc.gameRenderer.getMainCamera().getPosition();
                    for (int i = 0; i < 5; i++) {
                        double s = 0.32 + r.nextDouble() * 0.2;
                        double vx = look.x * s + (r.nextDouble() - 0.5) * 0.08;
                        double vy = look.y * s + (r.nextDouble() - 0.5) * 0.08 + 0.01;
                        double vz = look.z * s + (r.nextDouble() - 0.5) * 0.08;
                        // whoever stands in front of the fire sees it stop just before their face: a flame that
                        // reaches the camera covers the whole screen with giant squares
                        int clear = ticksBeforeCamera(mx, my, mz, vx, vy, vz, cam);
                        if (clear == 0) {
                            continue;
                        }
                        ParticleOptions type = i < 4 ? ParticleTypes.FLAME : fp ? ParticleTypes.SMOKE : ParticleTypes.LARGE_SMOKE;
                        Particle p = mc.particleEngine.createParticle(type, mx, my, mz, vx, vy, vz);
                        if (p != null && clear > 0 && clear < p.getLifetime()) {
                            p.setLifetime(clear);
                        }
                    }
                }
            }
            case DANCE -> {
                if (age % 5 == 0) {
                    level.addParticle(ParticleTypes.NOTE, x + (r.nextDouble() - 0.5) * 0.8, y + h + 0.3, z + (r.nextDouble() - 0.5) * 0.8,
                            r.nextInt(25) / 24.0, 0, 0);
                }
                if (!firstPerson(e)) {
                    float ang = age * 0.35F;
                    level.addParticle(DISCO[(age / 3) % DISCO.length], x + Mth.cos(ang) * 0.8, y + 0.2 + (age % 20) * 0.08,
                            z + Mth.sin(ang) * 0.8, 0, 0, 0);
                }
            }
            case EXPIRED -> {
                if (age % 6 == 0 && !firstPerson(e)) {
                    level.addParticle(STINK, x + (r.nextDouble() - 0.5) * 0.6, y + h * (0.5 + r.nextDouble() * 0.6),
                            z + (r.nextDouble() - 0.5) * 0.6, 0, 0.03, 0);
                }
                if (Sweet.puking(age)) {
                    Vec3 look = Vec3.directionFromRotation(Math.max(20.0F, e.getXRot()), e.getYHeadRot());
                    boolean fp = firstPerson(e);
                    for (int i = 0; i < 3; i++) {
                        level.addParticle(ParticleTypes.ITEM_SLIME, x + look.x * (fp ? 0.7 : 0.35), e.getEyeY() - 0.25,
                                z + look.z * (fp ? 0.7 : 0.35), look.x * 0.25 + (r.nextDouble() - 0.5) * 0.06, -0.05,
                                look.z * 0.25 + (r.nextDouble() - 0.5) * 0.06);
                    }
                }
            }
            case LOVE -> {
                if (age % 7 == 0 && !firstPerson(e)) {
                    level.addParticle(ParticleTypes.HEART, x + (r.nextDouble() - 0.5) * 0.6, y + h + 0.25, z + (r.nextDouble() - 0.5) * 0.6,
                            0, 0.05, 0);
                }
            }
            default -> {
            }
        }
    }
}
