package com.naufraghi.client.mixin;

import com.naufraghi.client.fx.Views;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** In first person the eyes are where the body is drawn: low in a hammock, on the sand in the shipwreck scene. */
@Mixin(Camera.class)
public abstract class CameraMixin {
    @Shadow
    private @Nullable Entity entity;
    @Shadow
    private boolean detached;

    @Shadow
    protected abstract void setPosition(Vec3 position);

    @Inject(method = "alignWithEntity", at = @At("TAIL"))
    private void naufraghi$eyes(float partial, CallbackInfo ci) {
        if (this.detached || this.entity == null) {
            return;
        }
        Vec3 eyes = Views.eyes(this.entity, partial);
        if (eyes != null) {
            this.setPosition(eyes);
        }
    }
}
