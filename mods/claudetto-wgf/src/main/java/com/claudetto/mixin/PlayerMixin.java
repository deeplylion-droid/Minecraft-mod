package com.claudetto.mixin;

import com.claudetto.bot.Bots;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Players normally move on their own computer and the server only checks. The bot has no computer: the server
 * must simulate him like a mob (the same thing Minecraft's own test players do).
 */
@Mixin(Player.class)
public abstract class PlayerMixin {
    @Inject(method = "isClientAuthoritative", at = @At("HEAD"), cancellable = true)
    private void claudetto$serverSide(CallbackInfoReturnable<Boolean> cir) {
        if ((Object) this instanceof ServerPlayer player && Bots.isBot(player)) cir.setReturnValue(false);
    }
}
