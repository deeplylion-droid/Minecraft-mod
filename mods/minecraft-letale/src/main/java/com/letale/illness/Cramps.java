package com.letale.illness;

import com.letale.ModSounds;
import com.letale.effect.ModEffects;
import com.letale.hazard.Hazards;
import com.letale.util.Fx;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;

/**
 * The cramp of the grandmothers: swimming with a full stomach (within two minutes of eating), now and
 * then the leg locks for seven seconds and pulls you down. Not an illness, a warning: grandma was right.
 */
public final class Cramps {
    private Cramps() {
    }

    /** After eating, for this long. */
    public static final int AFTER_EAT = 2400;
    /** Every 5 seconds swimming: this chance (twice running in the water). */
    public static final float CHANCE = 0.05F;
    public static final int TICKS = 140;

    public static boolean give(ServerPlayer p, boolean force) {
        if (p.hasEffect(ModEffects.CRAMP) || (!force && !Contagion.open(p))) {
            return false;
        }
        p.addEffect(ModEffects.quiet(ModEffects.CRAMP, TICKS, 0));
        ServerLevel level = p.level();
        level.playSound(null, p.getX(), p.getY(), p.getZ(), ModSounds.BONE_CRACK, SoundSource.PLAYERS, 0.6F, 1.5F);
        level.playSound(null, p.getX(), p.getEyeY(), p.getZ(), ModSounds.OUCH, SoundSource.PLAYERS, 1.0F, 0.9F);
        Fx.send(level, Fx.OUCH, p, 1.0F);
        Hazards.warn(p, "letale.cramp.caught");
        return true;
    }

    static void second(ServerPlayer p, Sick.State st, long now, boolean fiveSeconds) {
        if (!fiveSeconds || p.hasEffect(ModEffects.CRAMP) || now - st.lastEat > AFTER_EAT || !p.isInWater() || p.onGround()) {
            return;
        }
        boolean moving = p.isSwimming() || p.getKnownMovement().horizontalDistanceSqr() > 0.0016;
        if (moving && Contagion.roll(p.level(), CHANCE * (p.isSprinting() ? 2.0F : 1.0F))) {
            give(p, false);
        }
    }
}
