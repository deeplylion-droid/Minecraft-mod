package com.ondate.client.mixin;

import com.ondate.client.abyss.AbyssClient;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.FogRenderer;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The water outside the windows: blue, then black, and never very far. */
@Mixin(FogRenderer.class)
public abstract class FogRendererMixin {
    @Inject(method = "setupFog", at = @At("RETURN"))
    private void ondate$deep(Camera camera, int renderDistance, DeltaTracker delta, float darken, ClientLevel level, CallbackInfoReturnable<FogData> cir) {
        if (!AbyssClient.inSea()) {
            return;
        }
        float partial = delta.getGameTimeDeltaPartialTick(false);
        FogData fog = cir.getReturnValue();
        float end = AbyssClient.fogEnd(partial);
        float start = AbyssClient.fogStart(partial);
        fog.environmentalStart = start;
        fog.environmentalEnd = end;
        fog.renderDistanceStart = start;
        fog.renderDistanceEnd = end;
        fog.skyEnd = end;
        fog.cloudEnd = end;
        Vector3f c = AbyssClient.fog(partial);
        fog.color.set(c.x, c.y, c.z, 1.0F);
    }
}
