package com.soldi.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.soldi.client.fx.Shake;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
    /** The stamp of the bankruptcy slams: the view shakes, where vanilla tilts it when you get hurt. */
    @Inject(method = "bobHurt", at = @At("TAIL"))
    private void soldi$shake(CameraRenderState cameraState, PoseStack poseStack, CallbackInfo ci) {
        Shake.apply(poseStack);
    }
}
