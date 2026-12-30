package com.chiride.mixin;

import com.chiride.game.Temptations;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The server hears of every jump (it may be a fart). */
@Mixin(ServerPlayer.class)
public class ServerPlayerMixin {
    @Inject(method = "jumpFromGround", at = @At("HEAD"))
    private void chiride$jump(CallbackInfo ci) {
        Temptations.jumped((ServerPlayer) (Object) this);
    }
}
