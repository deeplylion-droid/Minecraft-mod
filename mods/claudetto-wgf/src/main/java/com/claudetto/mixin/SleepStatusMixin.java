package com.claudetto.mixin;

import com.claudetto.bot.Bots;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.SleepStatus;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import java.util.List;

/** The bot does not count when the others want to skip the night by sleeping. */
@Mixin(SleepStatus.class)
public abstract class SleepStatusMixin {
    @ModifyVariable(method = "update", at = @At("HEAD"), argsOnly = true)
    private List<ServerPlayer> claudetto$withoutBot(List<ServerPlayer> players) {
        return withoutBot(players);
    }

    @ModifyVariable(method = "areEnoughDeepSleeping", at = @At("HEAD"), argsOnly = true)
    private List<ServerPlayer> claudetto$withoutBotDeep(List<ServerPlayer> players) {
        return withoutBot(players);
    }

    private static List<ServerPlayer> withoutBot(List<ServerPlayer> players) {
        for (ServerPlayer p : players) {
            if (Bots.isBot(p)) return players.stream().filter(q -> !Bots.isBot(q)).toList();
        }
        return players;
    }
}
