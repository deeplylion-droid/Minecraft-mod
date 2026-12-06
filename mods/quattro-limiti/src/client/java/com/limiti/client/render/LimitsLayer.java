package com.limiti.client.render;

import com.limiti.limit.Limit;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.world.entity.Pose;

/** Draws the sign of each limit on the player: blindfold, ear muffs, tape on the mouth, rope on the wrists. */
public class LimitsLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    public LimitsLayer(RenderLayerParent<AvatarRenderState, PlayerModel> renderer) {
        super(renderer);
    }

    @Override
    public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, AvatarRenderState state, float yRot, float xRot) {
        Visuals v = state.getData(Visuals.KEY);
        if (v == null || v.limit == null || state.isInvisible || state.isSpectator) {
            return;
        }
        int overlay = LivingEntityRenderer.getOverlayCoords(state, 0.0F);
        PlayerModel model = this.getParentModel();
        switch (v.limit) {
            case BLIND, DEAF, MUTE -> {
                poseStack.pushPose();
                model.root().translateAndRotate(poseStack);
                model.getHead().translateAndRotate(poseStack);
                draw(v.limit == Limit.BLIND ? Accessories.BLINDFOLD : v.limit == Limit.DEAF ? Accessories.EARMUFFS : Accessories.TAPE,
                        poseStack, collector, light, overlay, state);
                poseStack.popPose();
            }
            case TIED -> {
                if (state.pose == Pose.SLEEPING) {
                    return;
                }
                poseStack.pushPose();
                model.root().translateAndRotate(poseStack);
                model.rightArm.translateAndRotate(poseStack);
                draw(Accessories.ROPE_RIGHT, poseStack, collector, light, overlay, state);
                poseStack.popPose();
                poseStack.pushPose();
                model.root().translateAndRotate(poseStack);
                model.leftArm.translateAndRotate(poseStack);
                draw(Accessories.ROPE_LEFT, poseStack, collector, light, overlay, state);
                poseStack.popPose();
            }
        }
    }

    private static void draw(String name, PoseStack poseStack, SubmitNodeCollector collector, int light, int overlay, AvatarRenderState state) {
        AccessoryModel model = Accessories.get(name);
        if (model == null) {
            return;
        }
        collector.submitModel(model, state, poseStack, RenderTypes.entityCutout(model.texture), light, overlay, -1, null,
                state.outlineColor);
    }
}
