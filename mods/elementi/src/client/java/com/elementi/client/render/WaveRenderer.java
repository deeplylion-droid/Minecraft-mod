package com.elementi.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.elementi.Elementi;
import com.elementi.entity.WaveEntity;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;

/**
 * Water's wave: a curling sheet of water as wide as the wave, its crest highest in the middle,
 * that rises in the first ticks, curls forward as it runs and collapses at the end.
 */
public class WaveRenderer extends EntityRenderer<WaveEntity, WaveRenderer.State> {
    private static final Identifier TEXTURE = Elementi.id("textures/entity/onda.png");
    private static final RenderType TYPE = RenderTypes.entityTranslucent(TEXTURE);
    /** The wave's profile, (forward, up) as fractions of its height: from the back foot up the face, over the lip. */
    private static final float[][] PROFILE = {
            {-1.05F, 0.0F}, {-0.8F, 0.28F}, {-0.5F, 0.62F}, {-0.2F, 0.88F}, {0.1F, 1.0F}, {0.38F, 0.97F}, {0.6F, 0.84F}, {0.74F, 0.64F},
            {0.78F, 0.44F}};
    /** Columns across the wave. */
    private static final int COLUMNS = 12;

    public static class State extends EntityRenderState {
        public float yaw;
        public float grow;
        public float age;
        public float life = 18.0F;
    }

    public WaveRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.0F;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(WaveEntity e, State s, float partial) {
        super.extractRenderState(e, s, partial);
        s.yaw = e.getYRot();
        s.grow = e.grow(partial);
        s.age = e.tickCount + partial;
        s.life = e.life();
    }

    @Override
    public void submit(State s, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        if (s.grow <= 0.01F) {
            return;
        }
        poseStack.pushPose();
        // +z is the way it runs
        poseStack.rotateDegrees(Axis.YP, -s.yaw);
        float h = (float) WaveEntity.HEIGHT * s.grow;
        float w = (float) WaveEntity.HALF_WIDTH;
        // it leans forward more and more as it rolls
        float roll = Mth.clamp(s.age / Math.max(1.0F, s.life), 0.0F, 1.0F);
        int light = LightCoordsUtil.pack(Math.max(10, LightCoordsUtil.block(s.lightCoords)), LightCoordsUtil.sky(s.lightCoords));
        int alpha = (int) (200 * Math.min(1.0F, s.grow * 1.4F));
        collector.submitCustomGeometry(poseStack, TYPE, (pose, buffer) -> {
            for (int c = 0; c < COLUMNS; c++) {
                float t0 = -1.0F + 2.0F * c / COLUMNS;
                float t1 = -1.0F + 2.0F * (c + 1) / COLUMNS;
                float c0 = crest(t0);
                float c1 = crest(t1);
                for (int j = 0; j < PROFILE.length - 1; j++) {
                    float[] a = PROFILE[j];
                    float[] b = PROFILE[j + 1];
                    float va = (1.0F - (float) j / (PROFILE.length - 1)) * 20.0F / 32.0F;
                    float vb = (1.0F - (float) (j + 1) / (PROFILE.length - 1)) * 20.0F / 32.0F;
                    quad(buffer, pose, light, alpha, w, h, roll, t0, t1, c0, c1, a, b, va, vb);
                }
                // the foam on the crest and at the foot
                foam(buffer, pose, light, alpha, w, h, roll, t0, t1, c0, c1, PROFILE[3], PROFILE[4], 0.34F);
                foam(buffer, pose, light, alpha, w, h, roll, t0, t1, c0, c1, PROFILE[PROFILE.length - 2], PROFILE[PROFILE.length - 1], 0.3F);
                foam(buffer, pose, light, alpha, w, h, roll, t0, t1, c0, c1, new float[]{0.5F, 0.0F}, new float[]{0.62F, 0.0F}, 0.42F);
            }
        });
        poseStack.popPose();
        super.submit(s, poseStack, collector, camera);
    }

    /** How tall the wave is across its width (t from -1 to 1): flat in the middle, falling at the ends. */
    private static float crest(float t) {
        return 1.0F - (float) Math.pow(Math.abs(t), 4.0);
    }

    private static void quad(VertexConsumer buffer, PoseStack.Pose pose, int light, int alpha, float w, float h, float roll,
                             float t0, float t1, float c0, float c1, float[] a, float[] b, float va, float vb) {
        float u0 = t0 * 1.25F + roll * 0.7F;
        float u1 = t1 * 1.25F + roll * 0.7F;
        vertex(buffer, pose, light, alpha, w * t0, h * c0, roll, a, u0, va);
        vertex(buffer, pose, light, alpha, w * t1, h * c1, roll, a, u1, va);
        vertex(buffer, pose, light, alpha, w * t1, h * c1, roll, b, u1, vb);
        vertex(buffer, pose, light, alpha, w * t0, h * c0, roll, b, u0, vb);
    }

    /** A strip of foam, {@code high} blocks tall, standing on the middle of a piece of the profile. */
    private static void foam(VertexConsumer buffer, PoseStack.Pose pose, int light, int alpha, float w, float h, float roll, float t0, float t1, float c0, float c1,
                             float[] a, float[] b, float high) {
        float u0 = t0 * 1.5F - roll;
        float u1 = t1 * 1.5F - roll;
        float[] m = {(a[0] + b[0]) * 0.5F, (a[1] + b[1]) * 0.5F};
        float v0 = 31.6F / 32.0F;
        float v1 = 20.2F / 32.0F;
        float[] low = place(m, h * c0, roll);
        float[] low1 = place(m, h * c1, roll);
        int light2 = light;
        put(buffer, pose, light2, alpha, w * t0, low[1] - high * 0.4F, low[0] + 0.03F, u0, v0);
        put(buffer, pose, light2, alpha, w * t1, low1[1] - high * 0.4F, low1[0] + 0.03F, u1, v0);
        put(buffer, pose, light2, alpha, w * t1, low1[1] + high * 0.6F, low1[0] + 0.12F, u1, v1);
        put(buffer, pose, light2, alpha, w * t0, low[1] + high * 0.6F, low[0] + 0.12F, u0, v1);
    }

    /** Forward and up of a point of the profile. */
    private static float[] place(float[] p, float height, float roll) {
        return new float[]{p[0] * (0.9F + 0.35F * roll * p[1]) * Math.max(0.6F, height), p[1] * height};
    }

    private static void put(VertexConsumer buffer, PoseStack.Pose pose, int light, int alpha, float x, float y, float z, float u, float v) {
        buffer.addVertex(pose, x, y, z).setColor(255, 255, 255, alpha).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0.0F, 0.6F, -0.8F);
    }

    private static void vertex(VertexConsumer buffer, PoseStack.Pose pose, int light, int alpha, float x, float height, float roll, float[] p,
                               float u, float v) {
        // the lip curls further forward as it rolls
        float forward = p[0] * (0.9F + 0.35F * roll * p[1]) * Math.max(0.6F, height);
        float up = p[1] * height;
        int edge = (int) (alpha * Mth.clamp(height * 2.5F, 0.0F, 1.0F));
        buffer.addVertex(pose, x, up, forward).setColor(255, 255, 255, edge).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
                .setNormal(pose, 0.0F, 0.6F, -0.8F);
    }
}
