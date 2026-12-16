package com.disabilities.client.mixin;

import com.disabilities.client.Me;
import com.disabilities.condition.Condition;
import net.minecraft.client.renderer.ScreenEffectRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ScreenEffectRenderer.class)
public abstract class ScreenEffectRendererMixin {
    /** Analgesia: you do not notice you are on fire. */
    @Inject(method = "submit", at = @At("HEAD"))
    private void disabilities$noFire(float partialTicks, SubmitNodeCollector collector, PlayerRenderState playerRenderState,
                                     CameraRenderState cameraRenderState, boolean hideGui, CallbackInfo ci) {
        if (Me.has(Condition.ANALGESIA)) {
            playerRenderState.isOnFire = false;
        }
    }
}
