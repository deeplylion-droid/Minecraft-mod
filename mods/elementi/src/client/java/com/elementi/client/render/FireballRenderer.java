package com.elementi.client.render;

import com.elementi.Elementi;
import com.elementi.entity.FireballEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.LightCoordsUtil;

/** The ball of fire: four frames that turn towards whoever looks. */
public class FireballRenderer extends EntityRenderer<FireballEntity, FireballRenderer.State> {
    private static final RenderType TYPE = RenderTypes.eyes(Elementi.id("textures/entity/palla_di_fuoco.png"));

    public static class State extends EntityRenderState {
        public float age;
    }

    public FireballRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.0F;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(FireballEntity e, State s, float partial) {
        super.extractRenderState(e, s, partial);
        s.age = e.tickCount + partial;
    }

    @Override
    public void submit(State s, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        poseStack.pushPose();
        poseStack.translate(0.0F, 0.25F, 0.0F);
        poseStack.rotate(camera.orientation);
        poseStack.last().rotate(new org.joml.Quaternionf().rotationZ(s.age * 0.35F));
        float size = 0.62F * (0.9F + 0.1F * net.minecraft.util.Mth.sin(s.age * 1.3F));
        float u = Math.floorMod((int) (s.age / 2.0F), 4) / 4.0F;
        collector.submitCustomGeometry(poseStack, TYPE, (pose, buffer) -> {
            vertex(buffer, pose, -size, -size, u, 1.0F);
            vertex(buffer, pose, size, -size, u + 0.25F, 1.0F);
            vertex(buffer, pose, size, size, u + 0.25F, 0.0F);
            vertex(buffer, pose, -size, size, u, 0.0F);
        });
        poseStack.popPose();
        super.submit(s, poseStack, collector, camera);
    }

    private static void vertex(VertexConsumer buffer, PoseStack.Pose pose, float x, float y, float u, float v) {
        buffer.addVertex(pose, x, y, 0.0F).setColor(255, 255, 255, 255).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT)
                .setNormal(pose, 0.0F, 1.0F, 0.0F);
    }
}
