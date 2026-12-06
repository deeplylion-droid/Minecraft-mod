package com.limiti.client.mixin;

import com.limiti.client.Me;
import com.limiti.limit.Limit;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Camera.class)
public abstract class CameraMixin {
    /** Blind: no sky either (no sun, no moon, no stars). */
    @Inject(method = "extractRenderState", at = @At("TAIL"))
    private void limiti$noSky(CameraRenderState cameraState, DeltaTracker deltaTracker, CallbackInfo ci) {
        if (Me.has(Limit.BLIND)) {
            cameraState.entityRenderState.doesMobEffectBlockSky = true;
        }
    }
}
