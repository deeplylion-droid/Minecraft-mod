package com.poliziotti.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.poliziotti.Poliziotti;
import com.poliziotti.entity.Graffiti;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;

/**
 * A graffiti: a 2 x 2 picture flat on the wall, revealed from left to right while the crook sprays it
 * (the edge being sprayed is a little lighter and ragged), and faded by the water pistol.
 */
public class GraffitiRenderer extends EntityRenderer<Graffiti, GraffitiRenderer.State> {
    public static class State extends EntityRenderState {
        int design;
        float yRot;
        float progress;
        float paint;
    }

    /** Columns of the reveal: the sprayed edge is ragged row by row. */
    private static final int ROWS = 8;

    private final RenderType[] types = new RenderType[Graffiti.DESIGNS];

    public GraffitiRenderer(EntityRendererProvider.Context context) {
        super(context);
        for (int i = 0; i < Graffiti.DESIGNS; i++) {
            this.types[i] = RenderTypes.entityTranslucent(Poliziotti.id("textures/entity/graffiti/graffiti_" + i + ".png"));
        }
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(Graffiti g, State s, float partial) {
        super.extractRenderState(g, s, partial);
        s.design = Mth.clamp(g.design(), 0, Graffiti.DESIGNS - 1);
        s.yRot = g.face().toYRot();
        s.progress = g.progress(partial);
        s.paint = g.paint();
    }

    @Override
    protected boolean affectedByCulling(Graffiti g) {
        return true;
    }

    @Override
    public void submit(State s, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        if (s.progress <= 0.0F || s.paint <= 0.0F) {
            return;
        }
        poseStack.pushPose();
        // +z out of the wall, +x to the right of who looks at the wall
        poseStack.rotate(Axis.YP.rotationDegrees(-s.yRot));
        float half = Graffiti.SIZE / 2.0F;
        int alpha = Mth.clamp((int) (255 * (0.25F + 0.75F * s.paint)), 0, 255);
        int light = s.lightCoords;
        float p = s.progress;
        int design = s.design;
        collector.submitCustomGeometry(poseStack, this.types[design], (pose, buffer) -> {
            for (int row = 0; row < ROWS; row++) {
                // each row is a little ahead or behind: a ragged, sprayed edge
                float jitter = p >= 1.0F ? 0.0F : (hash(design, row) - 0.5F) * 0.12F;
                float reach = Mth.clamp(p * 1.08F + jitter, 0.0F, 1.0F);
                if (reach <= 0.0F) {
                    continue;
                }
                float v0 = (float) row / ROWS;
                float v1 = (float) (row + 1) / ROWS;
                float y0 = half - v0 * Graffiti.SIZE;
                float y1 = half - v1 * Graffiti.SIZE;
                float x0 = -half;
                float x1 = -half + reach * Graffiti.SIZE;
                quad(buffer, pose, x0, x1, y0, y1, 0.0F, reach, v0, v1, ARGB.color(alpha, 255, 255, 255), light);
            }
        });
        poseStack.popPose();
        super.submit(s, poseStack, collector, camera);
    }

    private static float hash(int a, int b) {
        int h = a * 73856093 ^ b * 19349663;
        h ^= h >>> 13;
        h *= 0x5bd1e995;
        h ^= h >>> 15;
        return (h & 0xFFFF) / 65535.0F;
    }

    private static void quad(VertexConsumer buffer, PoseStack.Pose pose, float x0, float x1, float y0, float y1, float u0, float u1, float v0,
                             float v1, int color, int light) {
        vertex(buffer, pose, x0, y1, u0, v1, color, light);
        vertex(buffer, pose, x1, y1, u1, v1, color, light);
        vertex(buffer, pose, x1, y0, u1, v0, color, light);
        vertex(buffer, pose, x0, y0, u0, v0, color, light);
    }

    private static void vertex(VertexConsumer buffer, PoseStack.Pose pose, float x, float y, float u, float v, int color, int light) {
        buffer.addVertex(pose, x, y, 0.0F).setColor(color).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
                .setNormal(pose, 0.0F, 0.0F, 1.0F);
    }
}
