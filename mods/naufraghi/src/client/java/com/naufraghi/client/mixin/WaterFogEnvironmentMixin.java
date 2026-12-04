package com.naufraghi.client.mixin;

import com.naufraghi.client.hud.MaskHud;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.environment.WaterFogEnvironment;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** With the diving mask on the water is clear at once, and further than bare eyes ever see. */
@Mixin(WaterFogEnvironment.class)
public class WaterFogEnvironmentMixin {
    @Inject(method = "setupFog", at = @At("TAIL"))
    private void naufraghi$mask(FogData fog, Camera camera, ClientLevel level, float renderDistance, DeltaTracker deltaTracker, CallbackInfo ci) {
        if (camera.entity() instanceof LocalPlayer player && MaskHud.wearing(player)) {
            float clear = fog.environmentalEnd / Math.max(0.25F, player.getWaterVision()) * MaskHud.CLARITY;
            fog.environmentalEnd = clear;
            fog.skyEnd = clear;
            fog.cloudEnd = clear;
        }
    }
}
