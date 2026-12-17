package com.tsunami.wave;

import com.tsunami.ModDamage;
import com.tsunami.element.Element;
import com.tsunami.entity.Elemental;
import com.tsunami.game.TsunamiData;
import com.tsunami.game.WaveMath;
import com.tsunami.game.WaveState;
import com.tsunami.util.Fx;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * What the tsunami does to creatures: the wall of the wave throws them away, the flood drowns, burns,
 * dissolves, ties or swallows them (one way per element). The bunker's floors are always dry; the dome
 * only if it holds.
 */
public final class Flood {
    private Flood() {
    }

    /** Damage of the wall of the wave. */
    public static final float WAVE_DAMAGE = 8.0F;
    /** Who was already hit by the wall of this wave. */
    private static final Set<UUID> HIT = new HashSet<>();
    private static long hitWave;

    public static void clear(ServerLevel level, TsunamiData d) {
        HIT.clear();
    }

    public static void tick(ServerLevel level, TsunamiData d, WaveState s, long now) {
        if (hitWave != d.waveStart) {
            hitWave = d.waveStart;
            HIT.clear();
        }
        Element e = d.element();
        if (e == null) {
            return;
        }
        // the wall: every tick, for whoever is in its way
        boolean wall = d.waveStart != 0L && d.recedeStart == 0L;
        boolean effects = now % 5 == 0;
        if (!wall && !effects) {
            return;
        }
        double r = WaveMath.ZONE;
        AABB box = new AABB(d.cx - r, d.base - 40, d.cz - r, d.cx + r, d.base + 90, d.cz + r);
        if (effects || wall) {
            List<Entity> all = level.getEntities((Entity) null, box, ent -> ent instanceof LivingEntity || ent instanceof ItemEntity);
            for (Entity ent : all) {
                if (ent instanceof Player p && (p.isSpectator() || p.isCreative())) {
                    continue;
                }
                double ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(ent.getX()), Mth.floor(ent.getZ()));
                if (wall) {
                    wallHit(level, d, s, e, ent, now, ground);
                }
                if (effects && ent instanceof LivingEntity living && !Elemental.isOf(living, e)) {
                    double y = living.getY() + living.getBbHeight() * 0.5;
                    if (WaveMath.submerged(s, living.getX(), y, living.getZ(), now, ground)) {
                        under(level, d, s, e, living, now);
                    }
                }
            }
        }
    }

    private static void wallHit(ServerLevel level, TsunamiData d, WaveState s, Element e, Entity ent, long now, double ground) {
        float band = WaveMath.frontBand(s, ent.getX(), ent.getZ(), now);
        if (Float.isNaN(band) || HIT.contains(ent.getUUID())) {
            return;
        }
        if (WaveMath.insideDome(s, ent.getX(), ent.getY(), ent.getZ()) || WaveMath.underBunker(s, ent.getX(), ent.getY(), ent.getZ())) {
            return;
        }
        float top = WaveMath.surfaceAt(s, ent.getX(), ent.getZ(), now);
        if (ent.getY() < ground - 6.0 || (!Float.isNaN(top) && ent.getY() > top + 1.0)) {
            return;
        }
        HIT.add(ent.getUUID());
        if (ent instanceof ItemEntity item) {
            item.discard();
            return;
        }
        LivingEntity living = (LivingEntity) ent;
        if (Elemental.isOf(living, e)) {
            return;
        }
        Vec3 push = new Vec3(d.dx, 0.0, d.dz).scale(2.2).add(0.0, 0.7, 0.0);
        living.hurtServer(level, level.damageSources().source(ModDamage.WAVE), WAVE_DAMAGE);
        living.setDeltaMovement(push);
        living.needsSync = true;
        if (living instanceof ServerPlayer p) {
            Fx.shake(p, 1.6F, 25);
            Fx.splash(level, p.getX(), p.getY() + 1.0, p.getZ(), e);
        }
    }

    /** One step (5 ticks) under the flood. */
    private static void under(ServerLevel level, TsunamiData d, WaveState s, Element e, LivingEntity living, long now) {
        boolean outside = !WaveMath.insideDome(s, living.getX(), living.getY(), living.getZ());
        switch (e) {
            case ACQUA -> {
                if (!living.hasEffect(MobEffects.WATER_BREATHING) && !living.canBreatheUnderwater()) {
                    living.setAirSupply(Math.max(-20, living.getAirSupply() - 12));
                    if (living.getAirSupply() <= 0 && now % 20 == 0) {
                        living.hurtServer(level, level.damageSources().source(ModDamage.DROWNED), 2.0F);
                    }
                }
                living.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 30, 0, true, false));
                if (outside) {
                    current(living, d, 0.06);
                }
                if (living.getRemainingFireTicks() > 0) {
                    living.clearFire();
                }
            }
            case LAVA -> {
                if (!living.fireImmune()) {
                    living.igniteForSeconds(4.0F);
                    if (now % 20 == 0) {
                        boolean resists = living.hasEffect(MobEffects.FIRE_RESISTANCE);
                        living.hurtServer(level, level.damageSources().source(ModDamage.MOLTEN), resists ? 1.0F : 4.0F);
                    }
                }
                living.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 30, 2, true, false));
                if (outside) {
                    current(living, d, 0.03);
                }
            }
            case ACIDO -> {
                if (now % 20 == 0) {
                    living.hurtServer(level, level.damageSources().source(ModDamage.ACID), 2.5F);
                    living.addEffect(new MobEffectInstance(MobEffects.POISON, 60, 0));
                    for (EquipmentSlot slot : new EquipmentSlot[] {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
                        ItemStack armour = living.getItemBySlot(slot);
                        if (!armour.isEmpty() && armour.isDamageableItem()) {
                            armour.hurtAndBreak(2, living, slot);
                        }
                    }
                }
                if (outside) {
                    current(living, d, 0.05);
                }
            }
            case NATURA -> {
                living.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 30, 3, true, false));
                living.addEffect(new MobEffectInstance(MobEffects.MINING_FATIGUE, 30, 1, true, false));
                if (now % 20 == 0) {
                    living.hurtServer(level, level.damageSources().source(ModDamage.ROOTS), 2.0F);
                    level.sendParticles(ParticleTypes.SPORE_BLOSSOM_AIR, living.getX(), living.getY() + 0.8, living.getZ(), 6, 0.4, 0.6, 0.4, 0.0);
                }
            }
            case VUOTO -> {
                living.addEffect(new MobEffectInstance(MobEffects.LEVITATION, 15, 0, true, false));
                living.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 60, 0, true, false));
                if (now % 20 == 0) {
                    living.hurtServer(level, level.damageSources().source(ModDamage.VOID), 3.0F);
                }
            }
            case TEMPESTA -> {
                // inside the thundercloud: shocks, and outside the dome the gale throws you round
                if (now % 30 == 0) {
                    living.hurtServer(level, level.damageSources().source(ModDamage.STORM), 3.0F);
                    com.tsunami.power.Storm.shock(living, 0.8F);
                    level.sendParticles(ParticleTypes.ELECTRIC_SPARK, living.getX(), living.getY() + living.getBbHeight() * 0.6, living.getZ(), 16, 0.4, 0.6,
                            0.4, 0.4);
                    if (living instanceof ServerPlayer p) {
                        com.tsunami.net.Net.send(p, Fx.fx(Fx.FLASH, -1, Element.TEMPESTA.ordinal(), p.getX(), p.getY(), p.getZ(), 0, 0, 0, 0.45F));
                    }
                }
                if (outside) {
                    double a = (now / 40) * 2.399 + living.getId();
                    living.push(Math.cos(a) * 0.09 + d.dx * 0.05, living.onGround() ? 0.08 : 0.0, Math.sin(a) * 0.09 + d.dz * 0.05);
                    living.needsSync = true;
                    living.fallDistance = 0.0F;
                }
            }
            case SABBIA -> {
                // buried in the sand: slow as a stone, blind without night vision
                living.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 30, 3, true, false));
                if (!living.hasEffect(MobEffects.NIGHT_VISION)) {
                    living.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 40, 0, true, false));
                }
                living.setDeltaMovement(living.getDeltaMovement().multiply(0.6, 1.0, 0.6).add(0.0, -0.02, 0.0));
                living.needsSync = true;
                if (now % 20 == 0) {
                    living.hurtServer(level, level.damageSources().source(ModDamage.SAND), 2.0F);
                }
                if (outside) {
                    current(living, d, 0.02);
                }
            }
            case ORO -> {
                // molten gold: it burns and gilds, five times and you are a statue
                boolean resists = living.hasEffect(MobEffects.FIRE_RESISTANCE);
                if (!living.fireImmune()) {
                    living.igniteForSeconds(3.0F);
                }
                if (now % 20 == 0) {
                    living.hurtServer(level, level.damageSources().source(ModDamage.GOLD), resists || living.fireImmune() ? 1.0F : 3.0F);
                }
                if (now % (resists ? 60 : 40) == 0) {
                    com.tsunami.power.Gild.add(level, living, null, 1, 60, 0.0F);
                }
                living.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 30, 1, true, false));
                if (outside) {
                    current(living, d, 0.03);
                }
            }
            case GLITCH -> {
                // the world is broken in here: it hurts, it spins, it throws you somewhere else
                living.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 120, 0, true, false));
                if (now % 20 == 0) {
                    living.hurtServer(level, level.damageSources().source(ModDamage.GLITCH), 2.0F);
                }
                if (now % 5 == 0 && level.getRandom().nextInt(12) == 0) {
                    com.tsunami.entity.ElementBolt.glitchHop(level, living, 3.0 + level.getRandom().nextDouble() * 4.0);
                }
                if (living instanceof ServerPlayer p && now % 20 == 0 && level.getRandom().nextInt(4) == 0) {
                    com.tsunami.net.Net.send(p, Fx.fx(Fx.LAG, p.getId(), 10, p.getX(), p.getY(), p.getZ(), 0, 0, 0, 0.6F));
                }
            }
        }
    }

    /** The flood drags along the wave's direction. */
    private static void current(LivingEntity living, TsunamiData d, double k) {
        living.push(d.dx * k, 0.0, d.dz * k);
        living.needsSync = true;
    }

    /** Is this position (feet) under the flood right now? For other parts of the mod. */
    public static boolean flooded(ServerLevel level, WaveState s, BlockPos pos, long now) {
        double ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, pos.getX(), pos.getZ());
        return WaveMath.submerged(s, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, now, ground);
    }
}
