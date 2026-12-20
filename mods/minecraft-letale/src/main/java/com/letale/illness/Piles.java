package com.letale.illness;

import com.letale.ModDamage;
import com.letale.ModSounds;
import com.letale.effect.ModEffects;
import com.letale.hazard.Hazards;
import com.letale.util.Fx;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Hemorrhoids (not contagious). They come from sitting for too long (boats, minecarts, horses: after two
 * minutes in a vehicle, a chance every minute) and after the runs. Sitting hurts, landing from a jump
 * hurts, crouching can hurt: "AHI!". You walk like a duck. The cure is a sitz bath: ten seconds standing
 * still in the water (or in a cauldron with water).
 */
public final class Piles {
    private Piles() {
    }

    public static final int MIN_TICKS = 9600;
    public static final int MAX_TICKS = 14400;
    /** Riding: no danger for this long, then a chance every this many ticks. */
    public static final int RIDE_SAFE = 2400;
    public static final int RIDE_EVERY = 1200;
    public static final float RIDE_CHANCE = 0.2F;
    /** With them, riding hurts every this many ticks. */
    public static final int RIDE_PAIN_EVERY = 100;
    /** A landing from at least this high hurts. */
    public static final float LAND_FALL = 2.0F;
    /** Landing hurts at most once every this many ticks. */
    public static final int LAND_COOLDOWN = 40;
    /** Crouching: this chance that it hurts, at most once every this many ticks. */
    public static final float CROUCH_CHANCE = 0.35F;
    public static final int CROUCH_COOLDOWN = 80;
    public static final float PAIN = 1.0F;
    /** The sitz bath. */
    public static final int BATH_TICKS = 200;

    public static boolean give(ServerPlayer p, String message, boolean force) {
        if (p.hasEffect(ModEffects.PILES) || (!force && !Contagion.open(p))) {
            return false;
        }
        p.addEffect(ModEffects.quiet(ModEffects.PILES, Mth.nextInt(p.getRandom(), MIN_TICKS, MAX_TICKS), 0));
        Hazards.warn(p, message);
        return true;
    }

    static void tick(ServerPlayer p, Sick.State st, long now) {
        boolean has = p.hasEffect(ModEffects.PILES);
        if (p.isPassenger()) {
            st.rideTicks++;
            if (has && st.rideTicks % RIDE_PAIN_EVERY == 0) {
                ouch(p, st, now, "letale.piles.sitting");
            } else if (!has && st.rideTicks > RIDE_SAFE && (st.rideTicks - RIDE_SAFE) % RIDE_EVERY == 0 && Contagion.roll(p.level(), RIDE_CHANCE)) {
                give(p, "letale.piles.caught_ride", false);
            }
        }
        boolean crouching = p.isShiftKeyDown();
        if (has && crouching && !st.wasCrouching && now >= st.crouchPainAt) {
            st.crouchPainAt = now + CROUCH_COOLDOWN;
            if (Contagion.roll(p.level(), CROUCH_CHANCE)) {
                ouch(p, st, now, "letale.piles.crouching");
            }
        }
        st.wasCrouching = crouching;
        if (has && sitzBath(p)) {
            if (++st.bath >= BATH_TICKS) {
                st.bath = 0;
                p.removeEffect(ModEffects.PILES);
                Hazards.relief(p, "letale.piles.bath");
            }
        } else {
            st.bath = 0;
        }
    }

    /** Standing still in the water (not swimming), or in a cauldron with water. */
    private static boolean sitzBath(ServerPlayer p) {
        BlockState at = p.level().getBlockState(p.blockPosition());
        if (at.getBlock() instanceof LayeredCauldronBlock && at.is(net.minecraft.world.level.block.Blocks.WATER_CAULDRON)) {
            return true;
        }
        return p.isInWater() && !p.isSwimming() && !p.isUnderWater() && p.getKnownMovement().horizontalDistanceSqr() < 0.004;
    }

    /**
     * A landing (from the mixin on {@code LivingEntity.causeFallDamage}, while the movement packets are
     * handled: the fall distance there is right even when a slow client sends a whole fall at once; read at
     * the end of a tick it was always near 0 in the tests).
     */
    public static void landed(ServerPlayer p, double fall) {
        if (com.letale.Letale.DEBUG) {
            com.letale.Letale.LOG.info("[piles] {} landed after a fall of {}", p.getGameProfile().name(), String.format(java.util.Locale.ROOT, "%.2f", fall));
        }
        if (fall < LAND_FALL || !p.hasEffect(ModEffects.PILES) || !Hazards.exposed(p) || p.isInWater()) {
            return;
        }
        Sick.State st = Sick.of(p);
        long now = p.level().getGameTime();
        if (now - st.landPainAt >= LAND_COOLDOWN) {
            st.landPainAt = now;
            ouch(p, st, now, "letale.piles.landing");
        }
    }

    public static void ouch(ServerPlayer p, Sick.State st, long now, String key) {
        ServerLevel level = p.level();
        ModDamage.hurt(p, ModDamage.PILES, PAIN);
        if (now - st.ouchAt > 10) {
            st.ouchAt = now;
            level.playSound(null, p.getX(), p.getEyeY(), p.getZ(), ModSounds.OUCH, SoundSource.PLAYERS, 1.0F, 1.0F + level.getRandom().nextFloat() * 0.2F);
            Fx.send(level, Fx.OUCH, p, 0.0F);
        }
        Hazards.warn(p, key);
    }
}
