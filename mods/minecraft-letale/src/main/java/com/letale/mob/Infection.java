package com.letale.mob;

import com.letale.ModSounds;
import com.letale.effect.ModEffects;
import com.letale.server.ModRules;
import com.letale.util.Fx;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;

/** A zombie's bite can carry the infection: a minute later you are dead (golden apple or serum to cure it). */
public final class Infection {
    private Infection() {
    }

    /** Every new bite of an infected player takes this much time away. */
    public static final int WORSE_TICKS = 200;
    public static final int LEAST_TICKS = 200;

    public static void bitten(ServerLevel level, ServerPlayer p) {
        MobEffectInstance now = p.getEffect(ModEffects.INFECTION);
        if (now != null) {
            int left = Math.max(LEAST_TICKS, now.getDuration() - WORSE_TICKS);
            p.removeEffect(ModEffects.INFECTION);
            p.addEffect(ModEffects.quiet(ModEffects.INFECTION, left, 0));
            Mobs.warn(p, "letale.infection.worse");
            return;
        }
        float chance = ModRules.get(level.getServer(), ModRules.INFECTION_CHANCE) / 100.0F;
        if (level.getRandom().nextFloat() >= chance) {
            return;
        }
        infect(level, p);
    }

    public static void infect(ServerLevel level, ServerPlayer p) {
        int ticks = ModRules.get(level.getServer(), ModRules.INFECTION_SECONDS) * 20;
        p.addEffect(ModEffects.quiet(ModEffects.INFECTION, ticks, 0));
        level.playSound(null, p.getX(), p.getY(), p.getZ(), ModSounds.INFECTED_GROAN, SoundSource.PLAYERS, 0.8F, 1.3F);
        p.sendOverlayMessage(Component.translatable("letale.infection.bitten", ticks / 20).withStyle(ChatFormatting.DARK_GREEN));
        Fx.send(level, Fx.COUGH, p, 1.0F);
    }
}
