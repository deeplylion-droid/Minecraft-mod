package com.ondate.client.mixin;

import com.ondate.client.abyss.AbyssClient;
import net.minecraft.client.renderer.LightmapRenderStateExtractor;
import net.minecraft.client.renderer.state.LightmapRenderState;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The light of the sea goes out with the depth: at the end only what a lamp lights can be seen, whatever the brightness option says. */
@Mixin(LightmapRenderStateExtractor.class)
public abstract class LightmapMixin {
    @Inject(method = "extract", at = @At("TAIL"))
    private void ondate$deep(LightmapRenderState state, float partialTicks, CallbackInfo ci) {
        if (state.needsUpdate && AbyssClient.inSea()) {
            Vector3f light = AbyssClient.ambient(partialTicks);
            state.ambientColor = light;
            state.skyFactor = 0.0F;
            state.brightness *= Math.min(1.0F, 0.2F + light.z);
        }
    }
}
