package com.vincoli.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.vincoli.client.ClientGame;
import com.vincoli.client.fx.Shake;
import com.vincoli.vincolo.Vincolo;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
    /** "You cannot" shakes the view a little, where vanilla tilts it when you get hurt. */
    @Inject(method = "bobHurt", at = @At("TAIL"))
    private void vincoli$shake(CameraRenderState cameraState, PoseStack poseStack, CallbackInfo ci) {
        Shake.apply(poseStack);
    }

    /** Tied hands: nothing in your hands in first person. */
    @Inject(method = "renderItemInHand", at = @At("HEAD"), cancellable = true)
    private void vincoli$noHands(CallbackInfo ci) {
        if (ClientGame.on(Vincolo.MANI_LEGATE)) {
            ci.cancel();
        }
    }
}
