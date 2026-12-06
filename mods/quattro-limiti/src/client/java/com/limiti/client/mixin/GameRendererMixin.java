package com.limiti.client.mixin;

import com.limiti.client.Me;
import com.limiti.limit.Limit;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
    /** Tied hands: nothing in your hands in first person. */
    @Inject(method = "renderItemInHand", at = @At("HEAD"), cancellable = true)
    private void limiti$noHands(CallbackInfo ci) {
        if (Me.has(Limit.TIED)) {
            ci.cancel();
        }
    }
}
