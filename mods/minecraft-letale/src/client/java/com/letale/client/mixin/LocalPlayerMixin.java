package com.letale.client.mixin;

import com.letale.leprosy.LeperPart;
import com.letale.leprosy.Leprosy;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** On one leg you cannot run. */
@Mixin(LocalPlayer.class)
public abstract class LocalPlayerMixin {
    @Inject(method = "canStartSprinting", at = @At("HEAD"), cancellable = true)
    private void letale$oneLeg(CallbackInfoReturnable<Boolean> cir) {
        if (Leprosy.missing((LocalPlayer) (Object) this, LeperPart.LEG)) {
            cir.setReturnValue(false);
        }
    }
}
