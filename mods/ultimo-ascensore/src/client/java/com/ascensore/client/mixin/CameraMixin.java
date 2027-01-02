package com.ascensore.client.mixin;

import com.ascensore.client.fx.Scare;
import com.ascensore.client.fx.Zoom;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.Camera;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** When something gets in the view goes where there is nothing else to see; and the zoom. */
@Mixin(Camera.class)
public abstract class CameraMixin {
    @Shadow
    private boolean detached;

    @Shadow
    protected abstract void setPosition(Vec3 position);

    @Shadow
    protected abstract void setRotation(float yRot, float xRot);

    @Inject(method = "alignWithEntity", at = @At("TAIL"))
    private void ascensore$nowhere(float partial, CallbackInfo ci) {
        Vec3 eyes = Scare.eyes();
        if (eyes != null) {
            this.setPosition(eyes);
            this.setRotation(0.0F, 0.0F);
            this.detached = true;
        }
    }

    @ModifyReturnValue(method = "calculateFov", at = @At("RETURN"))
    private float ascensore$fov(float fov, float partial) {
        if (Scare.away()) {
            // the same picture for everybody, whatever their field of view
            return 70.0F * (Scare.showing() ? Scare.fov() : 1.0F);
        }
        return fov * Zoom.factor(partial);
    }
}
