package com.claudetto.mixin;

import com.claudetto.bot.Bots;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The bot's movement tick: a real player's would come from his connection, the bot's comes from here. */
@Mixin(ServerPlayer.class)
public abstract class ServerPlayerMixin {
    @Inject(method = "tick", at = @At("TAIL"))
    private void claudetto$botTick(CallbackInfo ci) {
        ServerPlayer self = (ServerPlayer) (Object) this;
        if (Bots.isBot(self)) Bots.tickBody(self);
    }
}
