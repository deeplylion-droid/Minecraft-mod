package com.limiti.client.mixin;

import com.limiti.client.Me;
import com.limiti.limit.Limit;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.DebugScreenOverlay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(DebugScreenOverlay.class)
public abstract class DebugScreenOverlayMixin {
    /** Blind: no debug lines (coordinates, facing). */
    @Inject(method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V", at = @At("HEAD"), cancellable = true)
    private void limiti$hide(GuiGraphicsExtractor graphics, CallbackInfo ci) {
        if (Me.has(Limit.BLIND)) {
            ci.cancel();
        }
    }
}
