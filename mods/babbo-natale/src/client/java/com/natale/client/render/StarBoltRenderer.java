package com.natale.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.natale.Natale;
import com.natale.entity.StarBolt;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;

/** The star wand's bolt: a spinning golden star that glows in the dark, always facing the camera. */
public class StarBoltRenderer extends EntityRenderer<StarBolt, EntityRenderState> {
    public static final Identifier TEXTURE = Natale.id("textures/entity/star_bolt.png");
    private static final RenderType TYPE = RenderTypes.eyes(TEXTURE);
    private static final float SIZE = 0.9F;

    public StarBoltRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    protected int getBlockLightLevel(StarBolt entity, BlockPos pos) {
        return 15;
    }

    @Override
    public EntityRenderState createRenderState() {
        return new EntityRenderState();
    }

    @Override
    public void submit(EntityRenderState s, PoseStack ps, SubmitNodeCollector collector, CameraRenderState camera) {
        ps.pushPose();
        ps.translate(0.0F, 0.25F, 0.0F);
        ps.rotate(camera.orientation);
        ps.rotateDegrees(Axis.ZP, s.ageInTicks * 24.0F);
        float pulse = SIZE * (1.0F + 0.12F * (float) Math.sin(s.ageInTicks * 0.9F));
        ps.scale(pulse, pulse, pulse);
        collector.submitCustomGeometry(ps, TYPE, (pose, buffer) -> {
            vertex(buffer, pose, -0.5F, -0.5F, 0.0F, 1.0F);
            vertex(buffer, pose, 0.5F, -0.5F, 1.0F, 1.0F);
            vertex(buffer, pose, 0.5F, 0.5F, 1.0F, 0.0F);
            vertex(buffer, pose, -0.5F, 0.5F, 0.0F, 0.0F);
        });
        ps.popPose();
        super.submit(s, ps, collector, camera);
    }

    private static void vertex(VertexConsumer buffer, PoseStack.Pose pose, float x, float y, float u, float v) {
        buffer.addVertex(pose, x, y, 0.0F).setColor(-1).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(pose, 0.0F, 1.0F, 0.0F);
    }
}
