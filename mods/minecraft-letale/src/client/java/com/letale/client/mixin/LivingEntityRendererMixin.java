package com.letale.client.mixin;

import com.letale.client.pose.Poses;
import com.letale.client.render.States;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** What the layers of the mod need (rabid, egg sac, wounds), and the bodies lying on their back at the wake up. */
@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMixin {
    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;F)V",
            at = @At("TAIL"))
    private void letale$extract(LivingEntity entity, LivingEntityRenderState state, float partial, CallbackInfo ci) {
        States.extract(entity, state, partial);
        Poses.extract(entity, state, partial);
    }

    @Inject(method = "setupRotations(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;FF)V",
            at = @At("TAIL"))
    private void letale$lying(LivingEntityRenderState state, PoseStack poseStack, float bodyRot, float scale, CallbackInfo ci) {
        float[] lie = state.getData(Poses.LIE);
        if (lie == null) {
            return;
        }
        // tipped about the hips, which sink to the ground
        poseStack.translate(0.0F, lie[1] - lie[2], 0.0F);
        poseStack.rotateDegrees(Axis.XP, lie[0]);
        poseStack.translate(0.0F, -lie[1], 0.0F);
    }
}
