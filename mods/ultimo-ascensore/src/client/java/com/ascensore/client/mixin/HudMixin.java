package com.ascensore.client.mixin;

import com.ascensore.client.fx.Scare;
import com.ascensore.client.hud.Cards;
import com.ascensore.client.lift.ClientLift;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** In the lift there are no hearts, no food and no items to look at; the black and its words are over everything, also with F1. */
@Mixin(Hud.class)
public abstract class HudMixin {
    @Inject(method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/DeltaTracker;)V", at = @At("TAIL"))
    private void ascensore$cards(GuiGraphicsExtractor graphics, DeltaTracker delta, CallbackInfo ci) {
        if (!(Minecraft.getInstance().gui.screen() instanceof LevelLoadingScreen)) {
            graphics.nextStratum();
            Cards.draw(graphics);
        }
    }

    @Inject(method = "extractHotbarAndDecorations", at = @At("HEAD"), cancellable = true)
    private void ascensore$empty(GuiGraphicsExtractor graphics, DeltaTracker delta, CallbackInfo ci) {
        if (ClientLift.here() && !Minecraft.getInstance().player.isCreative() && !Minecraft.getInstance().player.isSpectator()) {
            ci.cancel();
        }
    }

    @Inject(method = "extractCrosshair", at = @At("HEAD"), cancellable = true)
    private void ascensore$noCrosshair(GuiGraphicsExtractor graphics, DeltaTracker delta, CallbackInfo ci) {
        if (Scare.away()) {
            ci.cancel();
        }
    }
}
