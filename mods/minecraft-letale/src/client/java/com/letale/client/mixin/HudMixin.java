package com.letale.client.mixin;

import com.letale.client.hud.Overlays;
import com.letale.client.run.DeathCinematic;
import com.letale.client.run.WakeUp;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Under the HUD the screen effects of the wounds (veins, blood, radiation, the laser on you...),
 * drawn even with F1; during the death cinematic and the waking up, only those and nothing else.
 */
@Mixin(Hud.class)
public abstract class HudMixin {
    @Inject(method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/DeltaTracker;)V", at = @At("HEAD"),
            cancellable = true)
    private void letale$overlays(GuiGraphicsExtractor graphics, DeltaTracker delta, CallbackInfo ci) {
        if (DeathCinematic.playing()) {
            DeathCinematic.draw(graphics);
            ci.cancel();
            return;
        }
        if (WakeUp.playing()) {
            WakeUp.draw(graphics);
            ci.cancel();
            return;
        }
        Overlays.draw(graphics, delta.getGameTimeDeltaPartialTick(false));
    }

    /** Aiming the sniper rifle: a round scope with its reticle, not the spyglass window. */
    @Inject(method = "extractSpyglassOverlay(Lnet/minecraft/client/gui/GuiGraphicsExtractor;F)V", at = @At("HEAD"), cancellable = true)
    private void letale$rifleScope(GuiGraphicsExtractor graphics, float scale, CallbackInfo ci) {
        net.minecraft.client.player.LocalPlayer p = net.minecraft.client.Minecraft.getInstance().player;
        if (p != null && Overlays.scoping(p)) {
            Overlays.scope(graphics, scale);
            ci.cancel();
        }
    }
}
