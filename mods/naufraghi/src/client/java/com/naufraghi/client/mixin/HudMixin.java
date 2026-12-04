package com.naufraghi.client.mixin;

import com.naufraghi.client.hud.ThirstHud;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The thirst droplets go right above the food bar (the sun icon at their right end); the air bubbles
 * move one row higher; the heat haze goes under everything.
 */
@Mixin(Hud.class)
public abstract class HudMixin {
    @Inject(method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/DeltaTracker;)V", at = @At("TAIL"))
    private void naufraghi$overlays(GuiGraphicsExtractor graphics, net.minecraft.client.DeltaTracker delta, CallbackInfo ci) {
        com.naufraghi.client.fx.ScreenFx.draw(graphics);
        com.naufraghi.client.pile.PileHud.draw(graphics);
        com.naufraghi.client.anaconda.Swallowed.draw(graphics);
        com.naufraghi.client.hud.PingHud.draw(graphics);
        com.naufraghi.client.fx.StormFx.draw(graphics);
        com.naufraghi.client.fx.Intro.draw(graphics);
        com.naufraghi.client.rescue.Ending.draw(graphics);
    }

    @Inject(method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/DeltaTracker;)V", at = @At("HEAD"))
    private void naufraghi$under(GuiGraphicsExtractor graphics, net.minecraft.client.DeltaTracker delta, CallbackInfo ci) {
        com.naufraghi.client.sun.SunHud.overlay(graphics);
        com.naufraghi.client.hud.MaskHud.draw(graphics);
    }

    @Inject(method = "extractFood", at = @At("TAIL"))
    private void naufraghi$thirst(GuiGraphicsExtractor graphics, Player player, int yLineBase, int xRight, CallbackInfo ci) {
        ThirstHud.draw(graphics, player, yLineBase - 10, xRight);
        com.naufraghi.client.sun.SunHud.icon(graphics, player, yLineBase - 10, xRight);
    }

    @ModifyVariable(method = "extractAirBubbles", at = @At("HEAD"), argsOnly = true, ordinal = 1)
    private int naufraghi$airUp(int yLineAir) {
        Player p = Minecraft.getInstance().player;
        return p != null && ThirstHud.visible(p) ? yLineAir - 10 : yLineAir;
    }
}
