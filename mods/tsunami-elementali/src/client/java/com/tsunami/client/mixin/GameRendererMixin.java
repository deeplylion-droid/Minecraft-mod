package com.tsunami.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.tsunami.client.fx.Shake;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
    /** The ground shakes (titans, the wave's impact, the bosses), where vanilla tilts the view when you get hurt. */
    @Inject(method = "bobHurt", at = @At("TAIL"))
    private void tsunami$shake(CameraRenderState cameraState, PoseStack poseStack, CallbackInfo ci) {
        Shake.apply(poseStack);
    }
}
