package com.ascensore.client.mixin;

import com.ascensore.client.fx.Scare;
import com.ascensore.client.fx.Shake;
import com.ascensore.client.fx.Zoom;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
    @Inject(method = "bobHurt", at = @At("TAIL"))
    private void ascensore$shake(CameraRenderState cameraState, PoseStack pose, CallbackInfo ci) {
        Shake.apply(pose);
    }

    /** No hand in front of it, and none while looking far away. */
    @Inject(method = "renderItemInHand", at = @At("HEAD"), cancellable = true)
    private void ascensore$noHand(CallbackInfo ci) {
        if (Scare.away() || Zoom.factor(1.0F) < 0.6F) {
            ci.cancel();
        }
    }
}
