package com.tsunami.power;

import com.tsunami.ModDamage;
import com.tsunami.ModSounds;
import com.tsunami.data.ModData;
import com.tsunami.effect.ModEffects;
import com.tsunami.element.Element;
import com.tsunami.entity.ElementalBoss;
import com.tsunami.util.Fx;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;

/**
 * The Midas touch of the gold: every gilding hit adds a level of {@link ModEffects#DORATURA}; at
 * {@link #STACKS} levels the creature is a golden STATUE for a while ({@link ModEffects#STATUA}: it cannot move,
 * hit or dig, every blow hurts it {@link #STATUE_DAMAGE} times as much). A statue made by a power or the cannon
 * SHATTERS when it ends (a last hit of gold). The bosses only stay statues for a short time, and not again for
 * a while. Everybody sees the statue golden: the game time it ends is in {@link ModData#STATUE}.
 */
public final class Gild {
    private Gild() {
    }

    /** Levels of gilding that make a statue. */
    public static final int STACKS = 5;
    /** How long the gilding lasts (each new level starts it again). */
    public static final int GILD_TICKS = 160;
    /** A statue takes this much more from every blow. */
    public static final float STATUE_DAMAGE = 1.5F;
    /** The bosses: the statue lasts this share of the time, and they cannot be one again for this long. */
    public static final float BOSS_SHARE = 0.35F;
    public static final int BOSS_IMMUNE = 300;

    private record Statue(ServerLevel level, UUID owner, long until, float shatter) {
    }

    private static final Map<UUID, Statue> STATUES = new HashMap<>();
    private static final Map<UUID, Long> BOSS_IMMUNITY = new HashMap<>();

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(Gild::tick);
    }

    public static void clear() {
        STATUES.clear();
        BOSS_IMMUNITY.clear();
    }

    /** Is it a golden statue now? Works on the client too (the attachment is synced to everybody). */
    public static boolean isStatue(Entity e) {
        Long until = e.getAttached(ModData.STATUE);
        return until != null && until > e.level().getGameTime();
    }

    /** How golden it looks, 0 to 1 (1 = a statue). Works on the client too. */
    public static float goldness(Entity e) {
        if (isStatue(e)) {
            return 1.0F;
        }
        Long g = e.getAttached(ModData.GILD);
        if (g == null || (g >> 3) <= e.level().getGameTime()) {
            return 0.0F;
        }
        return (g & 7) / (float) STACKS;
    }

    /** One more level of gold on {@code target} (a coin, the king's rain, the flood); the fifth makes a statue. */
    public static void add(ServerLevel level, LivingEntity target, Entity by, int levels, int statueTicks, float shatter) {
        if (!target.isAlive() || isStatue(target)) {
            return;
        }
        MobEffectInstance now = target.getEffect(ModEffects.DORATURA);
        int stacks = (now == null ? 0 : now.getAmplifier() + 1) + levels;
        if (stacks >= STACKS) {
            target.removeEffect(ModEffects.DORATURA);
            statue(level, target, by, statueTicks, shatter);
            return;
        }
        target.addEffect(new MobEffectInstance(ModEffects.DORATURA, GILD_TICKS, stacks - 1, false, true, true));
        target.setAttached(ModData.GILD, (level.getGameTime() + GILD_TICKS) * 8L + stacks);
        level.sendParticles(new DustParticleOptions(0xFFD54A, 1.2F), target.getX(), target.getY() + target.getBbHeight() * 0.5, target.getZ(),
                4 + stacks * 3, target.getBbWidth() * 0.4, target.getBbHeight() * 0.35, target.getBbWidth() * 0.4, 0.0);
    }

    /** Turns {@code target} into a golden statue for {@code ticks} (less for a boss); it shatters at the end for {@code shatter}. */
    public static boolean statue(ServerLevel level, LivingEntity target, Entity by, int ticks, float shatter) {
        long now = level.getGameTime();
        if (target instanceof ElementalBoss) {
            Long immune = BOSS_IMMUNITY.get(target.getUUID());
            if (immune != null && now < immune) {
                return false;
            }
            ticks = Math.max(20, Math.round(ticks * BOSS_SHARE));
            BOSS_IMMUNITY.put(target.getUUID(), now + ticks + BOSS_IMMUNE);
        }
        target.addEffect(new MobEffectInstance(ModEffects.STATUA, ticks, 0, false, false, true));
        target.removeAttached(ModData.GILD);
        target.setAttached(ModData.STATUE, now + ticks);
        target.setDeltaMovement(0.0, Math.min(0.0, target.getDeltaMovement().y), 0.0);
        target.needsSync = true;
        STATUES.put(target.getUUID(), new Statue(level, by == null ? null : by.getUUID(), now + ticks, shatter));
        level.playSound(null, target.getX(), target.getY(), target.getZ(), ModSounds.GOLD_STATUE, SoundSource.HOSTILE, 1.4F, 0.9F);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.GOLD_BLOCK.defaultBlockState()), target.getX(),
                target.getY() + target.getBbHeight() * 0.5, target.getZ(), 40, target.getBbWidth() * 0.5, target.getBbHeight() * 0.4,
                target.getBbWidth() * 0.5, 0.1);
        Fx.show(level, Fx.RING, null, Element.ORO, target.getX(), target.getY() + 0.1, target.getZ(), 0, 0, 0, target.getBbWidth() + 1.5F);
        return true;
    }

    private static void tick(MinecraftServer server) {
        if (STATUES.isEmpty()) {
            return;
        }
        Iterator<Map.Entry<UUID, Statue>> it = STATUES.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Statue> en = it.next();
            Statue s = en.getValue();
            if (s.level.getServer() != server) {
                it.remove();
                continue;
            }
            long now = s.level.getGameTime();
            Entity e = s.level.getEntity(en.getKey());
            if (!(e instanceof LivingEntity living) || !living.isAlive()) {
                it.remove();
                continue;
            }
            if (now % 6 == 0) {
                s.level.sendParticles(ParticleTypes.WAX_ON, living.getX(), living.getY() + living.getBbHeight() * 0.6, living.getZ(), 2,
                        living.getBbWidth() * 0.4, living.getBbHeight() * 0.3, living.getBbWidth() * 0.4, 0.0);
            }
            if (now >= s.until) {
                it.remove();
                living.removeAttached(ModData.STATUE);
                living.removeEffect(ModEffects.STATUA);
                if (s.shatter > 0.0F) {
                    shatter(s.level, living, s.owner == null ? null : s.level.getEntity(s.owner), s.shatter);
                }
            }
        }
    }

    /** The statue breaks: a last blow of gold and a burst of gold pieces. */
    private static void shatter(ServerLevel level, LivingEntity living, Entity by, float damage) {
        level.playSound(null, living.getX(), living.getY(), living.getZ(), ModSounds.GOLD_SHATTER, SoundSource.HOSTILE, 1.6F, 1.0F);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.GOLD_BLOCK.defaultBlockState()), living.getX(),
                living.getY() + living.getBbHeight() * 0.5, living.getZ(), 70, living.getBbWidth() * 0.5, living.getBbHeight() * 0.4,
                living.getBbWidth() * 0.5, 0.25);
        boolean byPlayer = by instanceof Player;
        var source = byPlayer ? level.damageSources().source(ModDamage.POWER, by) : level.damageSources().source(ModDamage.GOLD);
        living.damageCooldownTime = 0;
        living.hurtServer(level, source, damage);
    }
}
