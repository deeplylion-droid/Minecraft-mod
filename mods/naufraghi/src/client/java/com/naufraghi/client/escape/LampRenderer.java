package com.naufraghi.client.escape;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.naufraghi.block.LampBlockEntity;
import com.naufraghi.block.LighthouseLampBlock;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BeaconRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The lighthouse lamp, lit: two beams of warm light, opposite each other, that sweep round the horizon
 * once every {@link #TURN_TICKS} and widen as they go, as far as {@link #LENGTH} blocks.
 */
public class LampRenderer implements BlockEntityRenderer<LampBlockEntity, LampRenderer.State> {
    public static final int TURN_TICKS = 180;
    public static final float LENGTH = 96.0F;
    /** Half the beam's width at the lamp and how much it grows per block. */
    public static final float START = 0.32F, SPREAD = 0.055F;
    /** It looks a little down, towards the sea. */
    public static final float TILT = 2.5F;
    private static final RenderType TYPE = RenderTypes.beaconBeam(BeaconRenderer.BEAM_LOCATION, true);
    private static final int SEGMENTS = 4;

    public static class State extends BlockEntityRenderState {
        public boolean lit;
        public float angle;
    }

    public LampRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(LampBlockEntity lamp, State s, float partial, Vec3 camera, ModelFeatureRenderer.@Nullable CrumblingOverlay breaking) {
        BlockEntityRenderer.super.extractRenderState(lamp, s, partial, camera, breaking);
        s.lit = lamp.getBlockState().hasProperty(LighthouseLampBlock.LIT) && lamp.getBlockState().getValue(LighthouseLampBlock.LIT);
        long time = lamp.getLevel() != null ? lamp.getLevel().getGameTime() : 0L;
        s.angle = (Math.floorMod(time, TURN_TICKS) + partial) / TURN_TICKS * 360.0F;
    }

    @Override
    public void submit(State s, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        if (!s.lit) {
            return;
        }
        for (int beam = 0; beam < 2; beam++) {
            poseStack.pushPose();
            poseStack.translate(0.5F, 0.5F, 0.5F);
            poseStack.rotateDegrees(Axis.YP, s.angle + beam * 180.0F);
            poseStack.rotateDegrees(Axis.XP, TILT);
            collector.submitCustomGeometry(poseStack, TYPE, (pose, buffer) -> {
                for (int i = 0; i < SEGMENTS; i++) {
                    float z0 = LENGTH * i / SEGMENTS;
                    float z1 = LENGTH * (i + 1) / SEGMENTS;
                    prism(buffer, pose, z0, z1, alpha(z0), alpha(z1));
                }
            });
            poseStack.popPose();
        }
    }

    /** Strong at the lamp, gone at the end. */
    private static int alpha(float z) {
        float k = 1.0F - z / LENGTH;
        return (int) (95.0F * k * Mth.sqrt(k));
    }

    private static void prism(VertexConsumer buffer, PoseStack.Pose pose, float z0, float z1, int a0, int a1) {
        float r0 = START + SPREAD * z0;
        float r1 = START + SPREAD * z1;
        // the four sides, each drawn from both sides so the beam looks full from anywhere
        float[][] corners = {{-1, -1}, {1, -1}, {1, 1}, {-1, 1}};
        for (int k = 0; k < 4; k++) {
            float[] c = corners[k];
            float[] d = corners[(k + 1) % 4];
            side(buffer, pose, c[0] * r0, c[1] * r0 * 0.6F, d[0] * r0, d[1] * r0 * 0.6F, z0, c[0] * r1, c[1] * r1 * 0.6F, d[0] * r1,
                    d[1] * r1 * 0.6F, z1, a0, a1);
        }
    }

    private static void side(VertexConsumer buffer, PoseStack.Pose pose, float ax, float ay, float bx, float by, float z0, float cx, float cy,
                             float dx, float dy, float z1, int a0, int a1) {
        float v0 = z0 / 16.0F;
        float v1 = z1 / 16.0F;
        vertex(buffer, pose, ax, ay, z0, 0.0F, v0, a0);
        vertex(buffer, pose, bx, by, z0, 1.0F, v0, a0);
        vertex(buffer, pose, dx, dy, z1, 1.0F, v1, a1);
        vertex(buffer, pose, cx, cy, z1, 0.0F, v1, a1);
        vertex(buffer, pose, cx, cy, z1, 0.0F, v1, a1);
        vertex(buffer, pose, dx, dy, z1, 1.0F, v1, a1);
        vertex(buffer, pose, bx, by, z0, 1.0F, v0, a0);
        vertex(buffer, pose, ax, ay, z0, 0.0F, v0, a0);
    }

    private static void vertex(VertexConsumer buffer, PoseStack.Pose pose, float x, float y, float z, float u, float v, int alpha) {
        buffer.addVertex(pose, x, y, z).setColor(255, 238, 190, alpha).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(15728880)
                .setNormal(pose, 0.0F, 1.0F, 0.0F);
    }

    @Override
    public boolean shouldRenderOffScreen() {
        return true;
    }

    @Override
    public int getViewDistance() {
        return 256;
    }
}
