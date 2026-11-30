package com.naufraghi.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.naufraghi.client.anaconda.Swallowed;
import com.naufraghi.entity.Anaconda;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** While the anaconda swallows something, it is drawn lying along the snake, going in head first. */
@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMixin {
    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;F)V",
            at = @At("TAIL"))
    private void naufraghi$swallowing(LivingEntity entity, LivingEntityRenderState state, float partial, CallbackInfo ci) {
        if (entity.getVehicle() instanceof Anaconda a && a.mode() == Anaconda.SWALLOW) {
            state.setData(Swallowed.LYING, a.getYRot(partial));
        } else {
            state.setData(Swallowed.LYING, null);
        }
    }

    @Inject(method = "setupRotations(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;FF)V",
            at = @At("TAIL"))
    private void naufraghi$lying(LivingEntityRenderState state, PoseStack poseStack, float bodyRot, float scale, CallbackInfo ci) {
        Float yaw = state.getData(Swallowed.LYING);
        if (yaw == null) {
            return;
        }
        float h = state.boundingBoxHeight / 2.0F;
        poseStack.rotateDegrees(Axis.YP, -(180.0F - bodyRot));
        poseStack.rotateDegrees(Axis.YP, 180.0F - yaw);
        poseStack.translate(0.0F, h, 0.0F);
        poseStack.rotateDegrees(Axis.XP, 90.0F);
        poseStack.translate(0.0F, -h, 0.0F);
    }
}
