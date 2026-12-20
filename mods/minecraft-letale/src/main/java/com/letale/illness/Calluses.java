package com.letale.illness;

import com.letale.ModDamage;
import com.letale.ModSounds;
import com.letale.effect.ModEffects;
import com.letale.hazard.Hazards;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;

/**
 * Blisters and calluses on the hands (not contagious): they come from working a lot with bare hands
 * (breaking blocks, punching). With them the hands are slow and clumsy, punching hurts, and a tool can
 * slip out of the hand. A bandage, or ten minutes, and they go.
 */
public final class Calluses {
    private Calluses() {
    }

    public static final int TICKS = 12000;
    /** Bare-hand work: from this much on a chance at every blow, higher from {@link #SURE}. One less every {@link #DECAY_EVERY} ticks. */
    public static final int THRESHOLD = 25;
    public static final int SURE = 50;
    public static final float LOW_CHANCE = 0.08F;
    public static final float HIGH_CHANCE = 0.3F;
    public static final int DECAY_EVERY = 300;
    /** With calluses: a bare-hand blow hurts this often, and a tool slips this often at every block. */
    public static final float PAIN_CHANCE = 0.2F;
    public static final float SLIP_CHANCE = 0.06F;

    public static boolean give(ServerPlayer p, boolean force) {
        if (p.hasEffect(ModEffects.CALLUSES) || (!force && !Contagion.open(p))) {
            return false;
        }
        p.addEffect(ModEffects.quiet(ModEffects.CALLUSES, TICKS, 0));
        Hazards.warn(p, "letale.calluses.caught");
        return true;
    }

    /** A block broken or a blow given with bare hands. */
    public static void work(ServerPlayer p) {
        if (!Contagion.open(p)) {
            return;
        }
        Sick.State st = Sick.of(p);
        st.handWork++;
        if (p.hasEffect(ModEffects.CALLUSES)) {
            if (Contagion.roll(p.level(), PAIN_CHANCE)) {
                ModDamage.hurt(p, ModDamage.CALLUSES, 1.0F);
                p.level().playSound(null, p.getX(), p.getEyeY(), p.getZ(), ModSounds.OUCH, SoundSource.PLAYERS, 0.7F, 1.25F);
                Hazards.warn(p, "letale.calluses.pain");
            }
            return;
        }
        float chance = st.handWork >= SURE ? HIGH_CHANCE : st.handWork >= THRESHOLD ? LOW_CHANCE : 0.0F;
        if (Contagion.roll(p.level(), chance)) {
            give(p, false);
        }
    }

    /** A block broken with a tool: with calluses the tool can slip. */
    public static void tool(ServerPlayer p) {
        if (p.hasEffect(ModEffects.CALLUSES) && !p.getMainHandItem().isEmpty() && Contagion.roll(p.level(), SLIP_CHANCE)) {
            p.drop(true);
            Hazards.warn(p, "letale.calluses.slip");
        }
    }

    static void second(ServerPlayer p, Sick.State st, long now) {
        if (st.handWork > 0 && now % DECAY_EVERY < 20) {
            st.handWork--;
        }
    }
}
