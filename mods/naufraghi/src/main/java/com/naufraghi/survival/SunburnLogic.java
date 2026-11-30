package com.naufraghi.survival;

import com.naufraghi.ModDamage;
import com.naufraghi.ModSounds;
import com.naufraghi.data.ModData;
import com.naufraghi.data.Sunburn;
import com.naufraghi.item.ModItems;
import com.naufraghi.server.ModRules;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Sunburn, server side. In the direct sun the skin heats up (faster at midday, slower with a hat,
 * clothes and coconut oil); in the shade, at night and in the water it cools down. 25 = reddened (more
 * thirst), 50 = sunburnt (weak, and every blow burns), 75 = sunstroke (slow, dizzy, it hurts).
 * Everything can be changed with game rules (naufraghi:sunburn...).
 */
public final class SunburnLogic {
    private SunburnLogic() {
    }

    /** The logic runs every this many ticks (cheap, and the numbers are per tick anyway). */
    private static final int STEP = 10;
    /** Below this much of the sun's strength the skin does not heat up (dawn, dusk). */
    private static final float WEAK_SUN = 0.05F;
    /** Fractions of heat between updates of the attachment (it only changes on whole points). */
    private static final Map<UUID, Float> FINE = new HashMap<>();

    public static void forget(ServerPlayer p) {
        FINE.remove(p.getUUID());
    }

    public static boolean enabled(ServerLevel level) {
        return level.getDifficulty() != Difficulty.PEACEFUL && level.getGameRules().get(ModRules.SUNBURN);
    }

    /** How strong the sun is right now: 0 at night, 0.35 in the early morning, 1 at midday. */
    public static float daylight(ServerLevel level) {
        if (!level.isBrightOutside()) {
            return 0.0F;
        }
        long t = Math.floorMod(level.getOverworldClockTime(), 24000L);
        if (t >= 12500L && t < 23500L) {
            return 0.0F;
        }
        // 0 = sunrise (~6:00), 6000 = midday, 12000 = sunset
        float day = t >= 23500L ? (t - 24000L) / 12000.0F : t / 12000.0F;
        float s = Mth.sin(Math.max(0.0F, Math.min(1.0F, day)) * Mth.PI);
        return 0.35F + 0.65F * s;
    }

    /** Is the sun beating on this player right now (sky above the head, no rain, not in water, no parasol)? */
    public static boolean inSun(ServerPlayer p) {
        ServerLevel level = p.level();
        if (daylight(level) < WEAK_SUN || p.isInWater() || p.isUnderWater()) {
            return false;
        }
        BlockPos head = BlockPos.containing(p.getEyePosition());
        if (!level.canSeeSky(head) || level.isRainingAt(head)) {
            return false;
        }
        return !com.naufraghi.entity.Parasol.shades(p);
    }

    /** How much of the sun gets through to the skin (1 = all of it). */
    public static float exposure(Player p, long now) {
        float keep = 1.0F;
        ItemStack head = p.getItemBySlot(EquipmentSlot.HEAD);
        if (head.is(ModItems.STRAW_HAT)) {
            keep *= 0.6F;
        } else if (!head.isEmpty()) {
            keep *= 0.7F;
        }
        if (!p.getItemBySlot(EquipmentSlot.CHEST).isEmpty()) {
            keep *= 0.75F;
        }
        if (!p.getItemBySlot(EquipmentSlot.LEGS).isEmpty()) {
            keep *= 0.88F;
        }
        if (!p.getItemBySlot(EquipmentSlot.FEET).isEmpty()) {
            keep *= 0.95F;
        }
        Sunburn s = ModData.sunburn(p);
        if (s.oiled(now)) {
            keep *= 0.4F;
        }
        if (s.soothed(now)) {
            keep *= 0.5F;
        }
        return keep;
    }

    /** Hot places burn more, cold ones hardly at all. */
    private static float climate(ServerPlayer p) {
        float temp = p.level().getBiome(p.blockPosition()).value().getBaseTemperature();
        if (temp >= 1.5F) {
            return 1.25F;
        }
        if (temp >= 0.9F) {
            return 1.1F;
        }
        if (temp < 0.3F) {
            return 0.35F;
        }
        return 0.85F;
    }

    public static void tick(ServerPlayer p) {
        if (p.tickCount % STEP != 0) {
            return;
        }
        ServerLevel level = p.level();
        Sunburn s = ModData.sunburn(p);
        long now = level.getGameTime();
        boolean active = enabled(level) && !p.isCreative() && !p.isSpectator() && p.isAlive();
        if (!active) {
            if (s.heat() > 0 || s.exposed()) {
                FINE.remove(p.getUUID());
                set(p, new Sunburn(0, false, s.oilUntil(), s.aloeUntil()));
            }
            return;
        }
        boolean sun = inSun(p);
        float heat = FINE.getOrDefault(p.getUUID(), (float) s.heat());
        if (sun) {
            int minutes = Math.max(1, level.getGameRules().get(ModRules.SUNBURN_MINUTES));
            float perTick = Sunburn.STROKE / (minutes * 1200.0F);
            heat += perTick * STEP * daylight(level) * climate(p) * exposure(p, now);
        } else {
            int minutes = Math.max(1, level.getGameRules().get(ModRules.SUNBURN_RECOVERY_MINUTES));
            float perTick = Sunburn.MAX / (minutes * 1200.0F);
            float k = 1.0F;
            if (p.isInWater()) {
                k = 3.0F;
            } else if (daylight(level) <= 0.0F) {
                k = 1.5F;
            }
            if (s.soothed(now)) {
                k *= 2.0F;
            }
            heat -= perTick * STEP * k;
        }
        heat = Mth.clamp(heat, 0.0F, Sunburn.MAX);
        FINE.put(p.getUUID(), heat);
        int whole = (int) heat;
        int before = s.stage();
        if (whole != s.heat() || sun != s.exposed()) {
            s = new Sunburn(whole, sun, s.oilUntil(), s.aloeUntil());
            set(p, s);
        }
        int stage = s.stage();
        if (stage > before) {
            worse(p, stage);
        } else if (stage == 0 && before >= 2) {
            p.sendOverlayMessage(Component.translatable("naufraghi.sunburn.cool").withStyle(ChatFormatting.AQUA));
        }
        effects(p, s, now);
    }

    /** The skin got one step worse: a message and a hiss. */
    private static void worse(ServerPlayer p, int stage) {
        ChatFormatting colour = stage == 1 ? ChatFormatting.GOLD : stage == 2 ? ChatFormatting.RED : ChatFormatting.DARK_RED;
        p.sendOverlayMessage(Component.translatable("naufraghi.sunburn.stage" + stage).withStyle(colour));
        p.level().playSound(null, p.getX(), p.getY(), p.getZ(), stage == 3 ? ModSounds.SUNSTROKE : ModSounds.SUNBURN_SIZZLE,
                SoundSource.PLAYERS, 0.8F, 1.0F);
    }

    private static void effects(ServerPlayer p, Sunburn s, long now) {
        int stage = s.stage();
        ServerLevel level = p.level();
        if (stage >= 2 && p.tickCount % 40 == 0) {
            p.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 60, 0, true, false, true));
        }
        if (stage >= 3) {
            if (p.tickCount % 40 == 0) {
                p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 0, true, false, true));
            }
            // waves of dizziness
            if (p.tickCount % 500 == 0) {
                p.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 160, 0, true, false, true));
            }
            if (p.tickCount % 160 == 0 && level.getGameRules().get(ModRules.SUNBURN_DAMAGE)) {
                Difficulty d = level.getDifficulty();
                if (p.getHealth() > 10.0F || d == Difficulty.HARD || p.getHealth() > 1.0F && d == Difficulty.NORMAL) {
                    p.hurtServer(level, level.damageSources().source(ModDamage.SUNSTROKE), 1.0F);
                }
            }
        }
        // sweat for the others to see (not for yourself: drops at your eyes would fill the screen)
        if (stage >= 2 && p.tickCount % 20 == 0) {
            int n = stage == 3 ? 3 : 2;
            for (ServerPlayer other : level.players()) {
                if (other != p && other.distanceToSqr(p) < 32 * 32) {
                    level.sendParticles(other, ParticleTypes.FALLING_WATER, false, false, p.getX(), p.getY() + p.getBbHeight() * 0.75, p.getZ(),
                            n, 0.22, 0.25, 0.22, 0.0);
                }
            }
        }
    }

    /** How much faster thirst grows with burnt skin. */
    public static float thirstFactor(Player p) {
        return switch (ModData.sunburn(p).stage()) {
            case 1 -> 1.15F;
            case 2 -> 1.3F;
            case 3 -> 1.5F;
            default -> 1.0F;
        };
    }

    /** Blows hurt more on sunburnt skin. */
    public static float hurtFactor(Player p) {
        return ModData.sunburn(p).stage() >= 2 ? 1.2F : 1.0F;
    }

    /** Aloe, coconut oil, a drink: less heat now, and protection for a while. */
    public static void care(ServerPlayer p, int cool, int aloeTicks, int oilTicks) {
        Sunburn s = ModData.sunburn(p);
        long now = p.level().getGameTime();
        float heat = Math.max(0.0F, FINE.getOrDefault(p.getUUID(), (float) s.heat()) - cool);
        FINE.put(p.getUUID(), heat);
        long aloe = aloeTicks > 0 ? Math.max(s.aloeUntil(), now + aloeTicks) : s.aloeUntil();
        long oil = oilTicks > 0 ? Math.max(s.oilUntil(), now + oilTicks) : s.oilUntil();
        set(p, new Sunburn((int) heat, s.exposed(), oil, aloe));
    }

    /** Sets the heat directly (commands, tests). */
    public static void setHeat(ServerPlayer p, int heat) {
        Sunburn s = ModData.sunburn(p);
        int h = Mth.clamp(heat, 0, Sunburn.MAX);
        FINE.put(p.getUUID(), (float) h);
        int before = s.stage();
        s = new Sunburn(h, s.exposed(), s.oilUntil(), s.aloeUntil());
        set(p, s);
        if (s.stage() > before) {
            worse(p, s.stage());
        }
    }

    private static void set(ServerPlayer p, Sunburn s) {
        p.setAttached(ModData.SUNBURN, s);
    }
}
