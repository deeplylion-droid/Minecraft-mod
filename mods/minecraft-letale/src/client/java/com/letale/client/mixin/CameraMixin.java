package com.letale.client.mixin;

import com.letale.client.pose.Poses;
import com.letale.client.run.DeathCinematic;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The death cinematic flies the camera around the body; at the wake up the eyes are on the ground where the body lies. */
@Mixin(Camera.class)
public abstract class CameraMixin {
    @Shadow
    private @Nullable Entity entity;
    @Shadow
    private boolean detached;

    @Shadow
    protected abstract void setPosition(Vec3 position);

    @Shadow
    protected abstract void setRotation(float yRot, float xRot);

    @Inject(method = "alignWithEntity", at = @At("TAIL"))
    private void letale$view(float partial, CallbackInfo ci) {
        double[] c = DeathCinematic.camera(partial);
        if (c != null) {
            this.setPosition(new Vec3(c[0], c[1], c[2]));
            this.setRotation((float) c[3], (float) c[4]);
            this.detached = true;
            return;
        }
        if (this.detached || this.entity == null) {
            return;
        }
        Vec3 eyes = Poses.eyes(this.entity, partial);
        if (eyes != null) {
            this.setPosition(eyes);
        }
    }
}
