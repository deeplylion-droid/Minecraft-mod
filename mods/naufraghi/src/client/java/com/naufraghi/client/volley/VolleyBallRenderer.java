package com.naufraghi.client.volley;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.naufraghi.Naufraghi;
import com.naufraghi.client.render.BbModel;
import com.naufraghi.entity.VolleyBall;
import com.naufraghi.volley.Court;
import net.minecraft.client.model.Model;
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
import net.minecraft.world.phys.AABB;
import org.joml.Quaternionf;

/**
 * Ugo, the rag ball: it turns as it goes, and while it flies a ring on the sand shows where it will
 * come down (in the colour of the court it falls in; it closes in as the ball gets near).
 */
public class VolleyBallRenderer extends EntityRenderer<VolleyBall, VolleyBallRenderer.State> {
    private static final Identifier TEXTURE = Naufraghi.id("textures/entity/volley_ball.png");
    private static final Identifier MARK = Naufraghi.id("textures/entity/volley_mark.png");
    private static final RenderType MARK_TYPE = RenderTypes.entityTranslucentEmissive(MARK);
    /** The mark: its size when the ball lands (blocks, half the side) and how much wider it is for every tick still to go. */
    public static final float MARK_SIZE = 0.42F;
    public static final float MARK_GROW = 0.022F;

    public static class State extends EntityRenderState {
        public final Quaternionf spin = new Quaternionf();
        public boolean mark;
        public float markX;
        public float markY;
        public float markZ;
        public float markIn;
        public int markColour;
        public float time;
    }

    private final BallModel model;

    public VolleyBallRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.model = new BallModel(BbModel.load(context.getResourceManager(), Naufraghi.id("geometry/volley_ball.bbmodel")));
        this.shadowRadius = 0.22F;
        this.shadowStrength = 0.8F;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    protected AABB getBoundingBoxForCulling(VolleyBall e, float partial) {
        // the mark on the sand belongs to it
        return e.landIn >= 0 ? e.getBoundingBox().minmax(new AABB(e.land, e.land).inflate(1.5)) : e.getBoundingBox().inflate(0.2);
    }

    @Override
    public void extractRenderState(VolleyBall e, State s, float partial) {
        super.extractRenderState(e, s, partial);
        e.spinO.slerp(e.spin, partial, s.spin);
        s.time = e.tickCount + partial;
        s.mark = e.landIn >= 0;
        if (s.mark) {
            s.markX = (float) (e.land.x - s.x);
            s.markY = (float) (e.land.y - s.y);
            s.markZ = (float) (e.land.z - s.z);
            s.markIn = Math.max(0.0F, e.landIn - partial);
            int rgb = e.landCourt >= 0 ? Court.COLOURS[e.landCourt] : e.landCourt == -1 ? 0xE04040 : 0xFFFFFF;
            // brighter when a click of yours would reach it
            boolean mine = VolleyClient.inReach == e.getId();
            s.markColour = (mine ? 0xFF000000 : 0xB4000000) | rgb;
        }
    }

    @Override
    public void submit(State s, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        poseStack.pushPose();
        // about its own middle, in the world's axes
        poseStack.translate(0.0F, Court.BALL_RADIUS, 0.0F);
        poseStack.rotate(s.spin);
        poseStack.translate(0.0F, -Court.BALL_RADIUS, 0.0F);
        poseStack.scale(-1.0F, -1.0F, 1.0F);
        poseStack.translate(0.0F, -1.501F, 0.0F);
        collector.submitModel(this.model, s, poseStack, RenderTypes.entityCutout(TEXTURE), s.lightCoords, OverlayTexture.NO_OVERLAY, -1, null, s.outlineColor);
        poseStack.popPose();
        if (s.mark) {
            float half = MARK_SIZE + Math.min(60.0F, s.markIn) * MARK_GROW;
            float turn = s.time * 0.05F;
            float cos = Mth.cos(turn) * half;
            float sin = Mth.sin(turn) * half;
            float x = s.markX;
            float y = s.markY + 0.03F;
            float z = s.markZ;
            int colour = s.markColour;
            collector.submitCustomGeometry(poseStack, MARK_TYPE, (pose, buffer) -> {
                // a square turning slowly, flat on the ground, seen from both sides
                float[][] c = {{-cos + sin, -sin - cos}, {-cos - sin, -sin + cos}, {cos - sin, sin + cos}, {cos + sin, sin - cos}};
                float[][] uv = {{0.0F, 0.0F}, {0.0F, 1.0F}, {1.0F, 1.0F}, {1.0F, 0.0F}};
                for (int i = 0; i < 4; i++) {
                    vertex(buffer, pose, x + c[i][0], y, z + c[i][1], uv[i][0], uv[i][1], colour);
                }
                for (int i = 3; i >= 0; i--) {
                    vertex(buffer, pose, x + c[i][0], y, z + c[i][1], uv[i][0], uv[i][1], colour);
                }
            });
        }
        super.submit(s, poseStack, collector, camera);
    }

    private static void vertex(VertexConsumer buffer, PoseStack.Pose pose, float x, float y, float z, float u, float v, int colour) {
        buffer.addVertex(pose, x, y, z).setColor(colour).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT)
                .setNormal(pose, 0.0F, 1.0F, 0.0F);
    }

    static final class BallModel extends Model<State> {
        BallModel(BbModel bb) {
            super(bb.root, RenderTypes::entityCutout);
        }
    }
}
