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

/**
 * While the anaconda swallows something, it is drawn lying along the snake, going in head first; and the
 * other bodies that lie down (hammock, banana peel, the shipwreck scene, see {@link com.naufraghi.client.pose.Poses}).
 */
@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMixin {
    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;F)V",
            at = @At("TAIL"))
    private void naufraghi$swallowing(LivingEntity entity, LivingEntityRenderState state, float partial, CallbackInfo ci) {
        state.setData(Swallowed.SWING, null);
        if (entity.getVehicle() instanceof Anaconda a && a.mode() == Anaconda.SWALLOW) {
            state.setData(Swallowed.LYING, a.getYRot(partial));
        } else if (entity.getVehicle() instanceof com.naufraghi.entity.Hammock h) {
            // in a hammock: on the back, head towards one post, swinging with the net; not the sitting pose of riders
            state.setData(Swallowed.LYING, h.lyingYaw());
            state.setData(Swallowed.SWING, net.minecraft.util.Mth.lerp(partial, h.swingO, h.swing));
            if (state instanceof net.minecraft.client.renderer.entity.state.HumanoidRenderState humanoid) {
                humanoid.isPassenger = false;
            }
            state.walkAnimationSpeed = 0.0F;
        } else {
            state.setData(Swallowed.LYING, null);
        }
        if (com.naufraghi.client.pose.Poses.extract(entity, state, partial)) {
            // on the back where it stands: the head behind, the feet where it was going
            state.setData(Swallowed.LYING, state.bodyRot);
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
        Float swing = state.getData(Swallowed.SWING);
        if (swing != null) {
            // about the line between the tops of the posts
            float pivot = com.naufraghi.entity.Hammock.PIVOT_Y - (float) com.naufraghi.entity.Hammock.RIDER_Y;
            poseStack.translate(0.0F, pivot, 0.0F);
            poseStack.rotateDegrees(Axis.ZP, swing);
            poseStack.translate(0.0F, -pivot, 0.0F);
        }
        float[] lie = state.getData(com.naufraghi.client.pose.Poses.LIE);
        if (lie != null) {
            // tipped about the hips, which sink to the ground
            poseStack.translate(0.0F, lie[1] - lie[2], 0.0F);
            poseStack.rotateDegrees(Axis.XP, lie[0]);
            poseStack.translate(0.0F, -lie[1], 0.0F);
            return;
        }
        poseStack.translate(0.0F, h, 0.0F);
        poseStack.rotateDegrees(Axis.XP, 90.0F);
        poseStack.translate(0.0F, -h, 0.0F);
    }
}
