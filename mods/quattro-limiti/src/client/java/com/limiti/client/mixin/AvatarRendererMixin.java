package com.limiti.client.mixin;

import com.limiti.client.ClientHooks;
import com.limiti.client.render.Visuals;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AvatarRenderer.class)
public abstract class AvatarRendererMixin {
    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V",
            at = @At("TAIL"))
    private void limiti$extract(Avatar entity, AvatarRenderState state, float partial, CallbackInfo ci) {
        ClientHooks.extract(entity, state, partial);
    }

    /** The gesture's big icon, over the name. */
    @Inject(method = "submitNameDisplay(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
            at = @At("TAIL"))
    private void limiti$bubble(AvatarRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera,
                               CallbackInfo ci) {
        Visuals v = state.getData(Visuals.KEY);
        if (v == null || v.bubble == null || state.isInvisible) {
            return;
        }
        Vec3 attachment = state.nameTagAttachment != null ? state.nameTagAttachment : new Vec3(0.0, state.boundingBoxHeight, 0.0);
        int lines = (state.nameTag != null ? 1 : 0) + (state.scoreText != null ? 1 : 0);
        float pop = Math.min(1.0F, v.gestureTime / 3.0F);
        poseStack.pushPose();
        poseStack.translate(0.0F, lines * 9.0F * 1.15F * 0.025F + 0.08F + 0.06F * pop, 0.0F);
        collector.submitNameTag(poseStack, attachment, 0, v.bubble, true, state.lightCoords, camera);
        poseStack.popPose();
    }
}
