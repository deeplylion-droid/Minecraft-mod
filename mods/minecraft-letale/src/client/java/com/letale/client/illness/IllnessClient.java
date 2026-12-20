package com.letale.client.illness;

import com.letale.client.fx.Shake;
import com.letale.client.hud.Overlays;
import com.letale.client.particle.LetaleParticle;
import com.letale.client.particle.LetaleParticle.Kind;
import com.letale.data.Leper;
import com.letale.data.Look;
import com.letale.data.ModData;
import com.letale.effect.ModEffects;
import com.letale.illness.Colds;
import com.letale.leprosy.LeperPart;
import com.letale.net.Net;
import com.letale.util.Fx;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * The illnesses on the client: what the server announces (a sneeze, scratching, a hiccup, the urge,
 * the stab of pain, a leper's piece popping off, a bonk), the gestures on the bodies, and every tick
 * the little things that show who has what: the drop under a cold nose, the green stink and the flies,
 * the lice. Also the cramp, that pulls you down in the water.
 */
public final class IllnessClient {
    private IllnessClient() {
    }

    /** Particles closer than this to the camera are not made (they would be big squares in front of the eyes). */
    private static final double NEAR = 1.5;
    /** The urge: until when (game time), and how long it was. */
    private static long urgeUntil = -1;
    private static int urgeTotal = 1;

    public static void reset() {
        Acts.reset();
        urgeUntil = -1;
    }

    /** Ticks left to make it in time, and the whole time: -1 if there is no hurry. */
    public static float urge(Minecraft mc, float partial) {
        if (urgeUntil < 0 || mc.level == null) {
            return -1.0F;
        }
        float left = urgeUntil - mc.level.getGameTime() - partial;
        return left > 0.0F ? left : -1.0F;
    }

    public static int urgeTotal() {
        return urgeTotal;
    }

    public static boolean receive(Net.Fx fx) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        LocalPlayer me = mc.player;
        if (level == null || me == null) {
            return false;
        }
        Entity e = fx.entity() >= 0 ? level.getEntity(fx.entity()) : null;
        Vec3 at = new Vec3(fx.x(), fx.y(), fx.z());
        switch (fx.kind()) {
            case Fx.SNEEZE -> {
                if (e == null) {
                    return true;
                }
                if (fx.value() < 0.5F) {
                    Acts.start(e, Acts.AH);
                } else {
                    Acts.start(e, Acts.SNEEZE);
                    sneeze(mc, level, e);
                    if (e == me) {
                        Shake.kick(0.55F);
                        IllnessHud.blink();
                    }
                }
            }
            case Fx.SCRATCH -> {
                if (e != null) {
                    Acts.start(e, fx.value() >= 0 ? Acts.SCRATCH_HEAD : Acts.SCRATCH_BODY, (int) Math.abs(fx.value()));
                }
            }
            case Fx.RELIEF -> {
                if (e != null) {
                    Acts.start(e, Acts.RELIEF);
                    puff(mc, level, e, 0.45F, 0.33F, 0.15F, 6);
                }
            }
            case Fx.ACCIDENT -> {
                if (e != null) {
                    Acts.start(e, Acts.ACCIDENT);
                    puff(mc, level, e, 0.42F, 0.3F, 0.12F, 18);
                    if (e == me) {
                        Shake.kick(0.3F);
                    }
                }
            }
            case Fx.HICCUP -> {
                if (e != null) {
                    Acts.start(e, Acts.HICCUP);
                    if (e == me) {
                        Shake.kick(0.18F);
                    } else if (e instanceof LivingEntity living) {
                        Vec3 m = mouth(living);
                        if (!near(mc, m)) {
                            level.addParticle(ParticleTypes.BUBBLE_POP, m.x, m.y, m.z, 0.0, 0.03, 0.0);
                        }
                    }
                }
            }
            case Fx.OUCH -> {
                if (e != null) {
                    Acts.start(e, fx.value() > 0.5F ? Acts.OUCH_LEG : Acts.OUCH_BUM);
                    if (e == me) {
                        Overlays.hurt(0.3F);
                        Shake.kick(0.3F);
                    }
                }
            }
            case Fx.URGE -> {
                if (fx.value() <= 0.0F) {
                    urgeUntil = -1;
                } else {
                    urgeTotal = Math.max(1, (int) fx.value());
                    urgeUntil = level.getGameTime() + urgeTotal;
                }
            }
            case Fx.SNIP -> {
                if (e != null && !seenFromInside(mc, e)) {
                    for (int i = 0; i < 14; i++) {
                        RandomSource r = level.getRandom();
                        level.addParticle(ParticleTypes.SQUID_INK, e.getX() + r.nextGaussian() * 0.15, e.getY() + e.getBbHeight() + 0.05,
                                e.getZ() + r.nextGaussian() * 0.15, r.nextGaussian() * 0.03, -0.02, r.nextGaussian() * 0.03);
                    }
                }
            }
            case Fx.PIECE_POP -> {
                if (!near(mc, at)) {
                    RandomSource r = level.getRandom();
                    for (int i = 0; i < 8; i++) {
                        level.addParticle(ParticleTypes.POOF, at.x, at.y, at.z, r.nextGaussian() * 0.04, 0.03, r.nextGaussian() * 0.04);
                    }
                }
                if (e == me) {
                    Shake.kick(0.35F);
                    if (LeperPart.of((int) fx.value()) == LeperPart.EYE) {
                        IllnessHud.lostEye();
                    }
                }
            }
            case Fx.BONK -> {
                if (!near(mc, at)) {
                    level.addParticle(ParticleTypes.CRIT, at.x, at.y, at.z, 0.0, 0.1, 0.0);
                    for (int i = 0; i < 5; i++) {
                        RandomSource r = level.getRandom();
                        level.addParticle(ParticleTypes.ENCHANTED_HIT, at.x, at.y, at.z, r.nextGaussian() * 0.2, 0.15, r.nextGaussian() * 0.2);
                    }
                } else {
                    Shake.kick(0.4F);
                }
            }
            default -> {
                return false;
            }
        }
        return true;
    }

    // ------------------------------------------------------------------ every tick

    public static void tick(Minecraft mc) {
        Acts.tick(mc);
        ClientLevel level = mc.level;
        LocalPlayer me = mc.player;
        if (level == null || me == null) {
            urgeUntil = -1;
            return;
        }
        if (urgeUntil >= 0 && level.getGameTime() > urgeUntil + 20) {
            urgeUntil = -1;
        }
        if (mc.isPaused()) {
            return;
        }
        // the cramp: the leg locks and pulls you down
        if (me.hasEffect(ModEffects.CRAMP) && me.isInWater() && !me.onGround()) {
            Vec3 v = me.getDeltaMovement();
            me.setDeltaMovement(v.x * 0.55, Math.min(v.y, -0.05), v.z * 0.55);
        }
        RandomSource r = level.getRandom();
        for (Entity e : level.entitiesForRendering()) {
            if (e instanceof Player p && p.isAlive() && !p.isSpectator()) {
                ill(mc, level, p, r);
            } else if (e instanceof Villager v && v.isAlive() && Colds.villagerHasCold(v) && r.nextInt(70) == 0) {
                drip(mc, v);
            }
        }
    }

    private static void ill(Minecraft mc, ClientLevel level, Player p, RandomSource r) {
        Look look = ModData.look(p);
        boolean inside = seenFromInside(mc, p);
        if (look.has(Look.COLD) && !inside && r.nextInt(45) == 0) {
            drip(mc, p);
        }
        if (look.has(Look.STINK) || look.has(Look.URGE)) {
            // green wisps of stink, and the flies that go round and round
            if (r.nextInt(look.has(Look.STINK) ? 4 : 12) == 0) {
                Vec3 at = p.position().add(r.nextGaussian() * 0.3, 0.4 + r.nextDouble() * 0.8, r.nextGaussian() * 0.3);
                if (!near(mc, at) && !inside) {
                    LetaleParticle g = LetaleParticle.spawn(Kind.GAS, at.x, at.y, at.z, 0.0, 0.012, 0.0);
                    if (g != null) {
                        g.shape(0.08F + r.nextFloat() * 0.06F, 1.02F, 30 + r.nextInt(20)).tint(0.62F, 0.72F, 0.25F);
                    }
                }
            }
            if (look.has(Look.STINK) && r.nextInt(6) == 0) {
                Vec3 at = p.position().add(r.nextGaussian() * 0.5, 0.6 + r.nextDouble() * 1.2, r.nextGaussian() * 0.5);
                if (!near(mc, at)) {
                    LetaleParticle.spawn(Kind.FLY, at.x, at.y, at.z, 0.0, 0.0, 0.0);
                }
            }
        }
        if (look.has(Look.POX) && !inside && r.nextInt(90) == 0) {
            Vec3 at = p.position().add(r.nextGaussian() * 0.25, 0.3 + r.nextDouble() * 1.4, r.nextGaussian() * 0.25);
            if (!near(mc, at)) {
                level.addParticle(ParticleTypes.CRIMSON_SPORE, at.x, at.y, at.z, 0.0, 0.0, 0.0);
            }
        }
        Leper leper = ModData.leper(p);
        if (leper != null && leper.lost(LeperPart.NOSE.bit()) && !inside && r.nextInt(120) == 0) {
            // through the hole, now and then, a little sniff of dust
            Vec3 m = mouth(p).add(0.0, 0.08, 0.0);
            if (!near(mc, m)) {
                level.addParticle(ParticleTypes.WHITE_ASH, m.x, m.y, m.z, 0.0, 0.0, 0.0);
            }
        }
    }

    /** A drop under the nose: it hangs, then falls. */
    private static void drip(Minecraft mc, LivingEntity e) {
        Vec3 nose = mouth(e).add(0.0, 0.1, 0.0);
        if (near(mc, nose)) {
            return;
        }
        LetaleParticle d = LetaleParticle.spawn(Kind.VOMIT, nose.x, nose.y, nose.z, 0.0, -0.005, 0.0);
        if (d != null) {
            d.shape(0.035F, 1.0F, 50).tint(0.78F, 0.92F, 0.62F);
        }
    }

    private static void sneeze(Minecraft mc, ClientLevel level, Entity e) {
        if (!(e instanceof LivingEntity living)) {
            return;
        }
        RandomSource r = level.getRandom();
        Vec3 look = living.getLookAngle();
        Vec3 from = seenFromInside(mc, e) ? living.getEyePosition().add(look.scale(1.7)) : mouth(living);
        for (int i = 0; i < (seenFromInside(mc, e) ? 6 : 16); i++) {
            double s = 0.12 + r.nextDouble() * 0.2;
            LetaleParticle d = LetaleParticle.spawn(Kind.VOMIT, from.x, from.y, from.z, look.x * s + r.nextGaussian() * 0.04,
                    look.y * s + 0.04 + r.nextGaussian() * 0.03, look.z * s + r.nextGaussian() * 0.04);
            if (d != null) {
                d.shape(0.025F + r.nextFloat() * 0.025F, 1.0F, 40).tint(0.85F, 0.95F, 0.75F);
            }
        }
        for (int i = 0; i < 4; i++) {
            LetaleParticle g = LetaleParticle.spawn(Kind.GAS, from.x, from.y, from.z, look.x * 0.1, look.y * 0.1 + 0.01, look.z * 0.1);
            if (g != null) {
                g.shape(0.1F + r.nextFloat() * 0.08F, 1.04F, 18).tint(0.95F, 0.95F, 0.95F);
            }
        }
    }

    /** A small brown cloud behind someone (who made it in time, or not). */
    private static void puff(Minecraft mc, ClientLevel level, Entity e, float red, float green, float blue, int n) {
        RandomSource r = level.getRandom();
        float yaw = (e instanceof LivingEntity l ? l.yBodyRot : e.getYRot()) * Mth.DEG_TO_RAD;
        Vec3 behind = e.position().add(Mth.sin(yaw) * 0.3, 0.45, -Mth.cos(yaw) * 0.3);
        if (near(mc, behind) && seenFromInside(mc, e)) {
            n /= 3;
        }
        for (int i = 0; i < n; i++) {
            LetaleParticle g = LetaleParticle.spawn(Kind.GAS, behind.x + r.nextGaussian() * 0.12, behind.y + r.nextGaussian() * 0.08,
                    behind.z + r.nextGaussian() * 0.12, r.nextGaussian() * 0.02, 0.01 + r.nextDouble() * 0.02, r.nextGaussian() * 0.02);
            if (g != null) {
                g.shape(0.12F + r.nextFloat() * 0.12F, 1.025F, 30 + r.nextInt(30)).tint(red, green, blue);
            }
        }
    }

    private static Vec3 mouth(LivingEntity e) {
        return e.getEyePosition().add(e.getLookAngle().scale(0.3)).add(0.0, -0.12, 0.0);
    }

    private static boolean near(Minecraft mc, Vec3 at) {
        return mc.gameRenderer.mainCamera().position().distanceToSqr(at) < NEAR * NEAR;
    }

    private static boolean seenFromInside(Minecraft mc, Entity e) {
        return e == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson();
    }
}
