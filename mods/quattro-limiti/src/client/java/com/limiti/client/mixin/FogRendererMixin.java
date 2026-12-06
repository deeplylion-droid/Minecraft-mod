package com.limiti.client.mixin;

import com.limiti.client.Fx;
import com.limiti.client.Me;
import com.limiti.limit.Limit;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.FogRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(FogRenderer.class)
public abstract class FogRendererMixin {
    /** Blind: black fog a couple of blocks away (far for a moment after a tap of the cane). */
    @Inject(method = "setupFog", at = @At("RETURN"))
    private void limiti$fog(Camera camera, int renderDistance, DeltaTracker delta, float darken, ClientLevel level,
                            CallbackInfoReturnable<FogData> cir) {
        if (Me.has(Limit.BLIND)) {
            FogData fog = cir.getReturnValue();
            float radius = Fx.blindRadius(delta.getGameTimeDeltaPartialTick(false));
            float clear = Math.max(0.4F, radius * Fx.BLIND_CLEAR);
            fog.environmentalStart = clear;
            fog.environmentalEnd = radius;
            fog.renderDistanceStart = clear;
            fog.renderDistanceEnd = radius;
            fog.skyEnd = radius;
            fog.cloudEnd = radius;
            fog.color.set(0.0F, 0.0F, 0.0F, 1.0F);
        }
    }
}
