package com.letale.client.mixin;

import com.letale.Letale;
import com.letale.client.fx.Shake;
import com.letale.client.run.DeathCinematic;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
    @Unique
    private static final Identifier LETALE_DEATH = Letale.id("death");

    /** After a death the world goes grey and red. */
    @Inject(method = "update", at = @At("TAIL"))
    private void letale$postEffects(DeltaTracker deltaTracker, CallbackInfo ci) {
        if (DeathCinematic.grey()) {
            ((GameRenderer) (Object) this).getRequestedPostEffects().add(LETALE_DEATH);
        }
    }

    /** Blasts, cave-ins, lightning, splinters: the view shakes. */
    @Inject(method = "bobHurt", at = @At("HEAD"))
    private void letale$shake(CameraRenderState cameraState, PoseStack poseStack, CallbackInfo ci) {
        Shake.apply(poseStack, cameraState.cameraEntityPartialTicks);
    }
}
