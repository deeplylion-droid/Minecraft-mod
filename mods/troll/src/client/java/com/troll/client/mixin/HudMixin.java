package com.troll.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.troll.client.arena.ArenaClient;
import com.troll.client.creature.Jaws;
import com.troll.client.guide.GuideClient;
import com.troll.client.hud.Banners;
import com.troll.client.hud.ScreenFx;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The broken picture goes over everything, even with the HUD hidden (F1); so do the jaws, the guide and the announcements. */
@Mixin(Hud.class)
public abstract class HudMixin {
    /** In the arena the mod shows the border: no red picture for who films from outside. */
    @ModifyExpressionValue(method = "extractVignette", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/border/WorldBorder;getDistanceToBorder(Lnet/minecraft/world/entity/Entity;)D"))
    private double troll$noRed(double distance) {
        return ArenaClient.here() != null ? 1000.0 : distance;
    }

    @Inject(method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/DeltaTracker;)V", at = @At("TAIL"))
    private void troll$screen(GuiGraphicsExtractor graphics, DeltaTracker delta, CallbackInfo ci) {
        float partial = delta.getGameTimeDeltaPartialTick(false);
        ScreenFx.draw(graphics, partial);
        Jaws.drawBitten(graphics, partial);
        GuideClient.hud(graphics, delta);
        GuideClient.celebration(graphics, delta);
        Banners.draw(graphics, delta);
    }
}
