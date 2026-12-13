package com.letale.client.mixin;

import com.letale.client.hud.Overlays;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SkyRenderer;
import net.minecraft.world.level.MoonPhase;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** The blood moon: full, almost twice as big, and red. */
@Mixin(SkyRenderer.class)
public abstract class SkyRendererMixin {
    private static boolean letale$blood() {
        return Overlays.bloodMoon(Minecraft.getInstance().level);
    }

    @ModifyVariable(method = "renderMoon", at = @At("HEAD"), argsOnly = true)
    private MoonPhase letale$full(MoonPhase phase) {
        return letale$blood() ? MoonPhase.FULL_MOON : phase;
    }

    @ModifyArg(method = "renderMoon", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/SkyRenderer;applyCelestialBodyTransform(Lcom/mojang/blaze3d/vertex/PoseStack;FF)Lorg/joml/Matrix4f;"),
            index = 2)
    private float letale$big(float scale) {
        return letale$blood() ? scale * 1.8F : scale;
    }

    @ModifyArg(method = "renderMoon", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/DynamicGpuData;writeTransform(Lorg/joml/Matrix4f;Lorg/joml/Vector4f;)Lcom/mojang/renderpearl/api/buffers/GpuBufferSlice;"),
            index = 1)
    private Vector4f letale$red(Vector4f color) {
        return letale$blood() ? new Vector4f(1.0F, 0.18F, 0.12F, color.w()) : color;
    }
}
