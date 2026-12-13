package com.letale.hazard;

import com.letale.mob.Mobs;
import com.letale.run.Runs;
import com.letale.server.ModRules;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** What all the dangers of the world share. */
public final class Hazards {
    private Hazards() {
    }

    /** A player the dangers can hit now (alive, playing, not lying in the cinematic, rule on). */
    public static boolean exposed(ServerPlayer p) {
        return p.isAlive() && !p.isCreative() && !p.isSpectator() && !Runs.safe(p) && ModRules.on(p.level().getServer(), ModRules.HAZARDS);
    }

    /** The first minutes of an attempt are the worst. */
    public static boolean early(ServerLevel level) {
        return Mobs.early(level);
    }

    public static void warn(ServerPlayer p, String key, Object... args) {
        p.sendOverlayMessage(Component.translatable(key, args).withStyle(ChatFormatting.RED));
    }
}
