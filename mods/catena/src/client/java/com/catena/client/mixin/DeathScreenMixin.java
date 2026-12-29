package com.catena.client.mixin;

import com.catena.client.hud.DeathHud;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.DeathScreen;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Who dies on a chain comes back by himself, with the other: vanilla's death screen (and its buttons) stays hidden
 * under the scene of the two, unless nobody comes to take him back.
 */
@Mixin(DeathScreen.class)
public abstract class DeathScreenMixin {
    @Shadow
    @Final
    private List<Button> exitButtons;

    @Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
    private void catena$hide(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a, CallbackInfo ci) {
        boolean hidden = DeathHud.hidesVanilla();
        for (Button b : this.exitButtons) {
            b.visible = !hidden;
        }
        if (hidden) {
            ci.cancel();
        }
    }

    @Inject(method = "extractBackground", at = @At("HEAD"), cancellable = true)
    private void catena$hideBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a, CallbackInfo ci) {
        if (DeathHud.hidesVanilla()) {
            ci.cancel();
        }
    }
}
