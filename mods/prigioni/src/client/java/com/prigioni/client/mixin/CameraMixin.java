package com.prigioni.client.mixin;

import com.prigioni.client.cctv.CameraView;
import net.minecraft.client.Camera;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** While the director watches a security camera, the view is in the camera's lens (CameraView). */
@Mixin(Camera.class)
public abstract class CameraMixin {
    @Shadow
    private boolean detached;

    @Shadow
    protected abstract void setRotation(float yRot, float xRot);

    @Shadow
    protected abstract void setPosition(Vec3 position);

    @Inject(method = "alignWithEntity", at = @At("TAIL"))
    private void prigioni$cctv(float partial, CallbackInfo ci) {
        CameraView.View view = CameraView.view(partial);
        if (view == null) {
            return;
        }
        this.setRotation(view.yaw(), view.pitch());
        this.setPosition(view.position());
        // the director's own body shows (the camera may see them), and no hand in front of the lens
        this.detached = true;
    }
}
