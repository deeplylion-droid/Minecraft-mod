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

/** The thirst droplets go right above the food bar; the air bubbles move one row higher. */
@Mixin(Hud.class)
public abstract class HudMixin {
    @Inject(method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/DeltaTracker;)V", at = @At("TAIL"))
    private void naufraghi$overlays(GuiGraphicsExtractor graphics, net.minecraft.client.DeltaTracker delta, CallbackInfo ci) {
        com.naufraghi.client.fx.ScreenFx.draw(graphics);
        com.naufraghi.client.pile.PileHud.draw(graphics);
    }

    @Inject(method = "extractFood", at = @At("TAIL"))
    private void naufraghi$thirst(GuiGraphicsExtractor graphics, Player player, int yLineBase, int xRight, CallbackInfo ci) {
        ThirstHud.draw(graphics, player, yLineBase - 10, xRight);
    }

    @ModifyVariable(method = "extractAirBubbles", at = @At("HEAD"), argsOnly = true, ordinal = 1)
    private int naufraghi$airUp(int yLineAir) {
        Player p = Minecraft.getInstance().player;
        return p != null && ThirstHud.visible(p) ? yLineAir - 10 : yLineAir;
    }
}
