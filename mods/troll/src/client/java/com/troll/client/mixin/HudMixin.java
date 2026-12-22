package com.troll.client.mixin;

import com.troll.client.hud.ScreenFx;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The broken picture goes over everything, even with the HUD hidden (F1). */
@Mixin(Hud.class)
public abstract class HudMixin {
    @Inject(method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/DeltaTracker;)V", at = @At("TAIL"))
    private void troll$screen(GuiGraphicsExtractor graphics, DeltaTracker delta, CallbackInfo ci) {
        ScreenFx.draw(graphics, delta.getGameTimeDeltaPartialTick(false));
    }
}
