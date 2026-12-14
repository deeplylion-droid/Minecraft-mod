package com.tsunami.client.mixin;

import com.tsunami.client.fx.Submersion;
import com.tsunami.element.Element;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.FogRenderer;
import net.minecraft.util.Mth;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(FogRenderer.class)
public abstract class FogRendererMixin {
    /** Inside the element: its fog, in its colour, as far as it lets you see. */
    @Inject(method = "setupFog", at = @At("RETURN"))
    private void tsunami$fog(Camera camera, int renderDistance, DeltaTracker delta, float darken, ClientLevel level, CallbackInfoReturnable<FogData> cir) {
        float k = Submersion.amount(delta.getGameTimeDeltaPartialTick(false));
        if (k <= 0.001F) {
            return;
        }
        FogData fog = cir.getReturnValue();
        Element e = Submersion.element();
        float end = e.fogEnd;
        float start = e == Element.LAVA ? 0.0F : -end * 0.15F;
        fog.environmentalStart = Mth.lerp(k, fog.environmentalStart, start);
        fog.environmentalEnd = Mth.lerp(k, fog.environmentalEnd, end);
        fog.renderDistanceStart = Mth.lerp(k, fog.renderDistanceStart, start);
        fog.renderDistanceEnd = Mth.lerp(k, fog.renderDistanceEnd, end);
        fog.skyEnd = Mth.lerp(k, fog.skyEnd, end);
        fog.cloudEnd = Mth.lerp(k, fog.cloudEnd, end);
        int c = e.fogColour;
        float r = ((c >> 16) & 255) / 255.0F;
        float g = ((c >> 8) & 255) / 255.0F;
        float b = (c & 255) / 255.0F;
        fog.color.set(Mth.lerp(k, fog.color.x(), r), Mth.lerp(k, fog.color.y(), g), Mth.lerp(k, fog.color.z(), b), 1.0F);
    }
}
