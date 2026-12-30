package com.vincoli.client.mixin;

import com.vincoli.client.ClientGame;
import com.vincoli.vincolo.Vincolo;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Snails do not run. */
@Mixin(LocalPlayer.class)
public abstract class LocalPlayerMixin {
    @Inject(method = "canStartSprinting", at = @At("HEAD"), cancellable = true)
    private void vincoli$snail(CallbackInfoReturnable<Boolean> cir) {
        if (ClientGame.on(Vincolo.LUMACA)) {
            cir.setReturnValue(false);
        }
    }
}
