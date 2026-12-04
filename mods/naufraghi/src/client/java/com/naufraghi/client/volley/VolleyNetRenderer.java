package com.naufraghi.client.volley;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.naufraghi.Naufraghi;
import com.naufraghi.client.render.BbModel;
import com.naufraghi.client.render.Ropes;
import com.naufraghi.entity.VolleyNet;
import com.naufraghi.item.ModItems;
import com.naufraghi.volley.Court;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The volley net: posts, a mesh that swings when a ball hits it, two pennants; round it the ropes of
 * the two courts lying on the sand (tinted orange and teal) with a peg at each far corner; over it
 * the score, and the words of the match.
 */
public class VolleyNetRenderer extends EntityRenderer<VolleyNet, VolleyNetRenderer.State> {
    private static final Identifier TEXTURE = Naufraghi.id("textures/entity/volley_net.png");
    private static final Identifier MODEL = Naufraghi.id("geometry/volley_net.bbmodel");
    private static final RenderType ROPE = RenderTypes.entityCutout(Ropes.ROPE);
    /** The court ropes: a little of each side's colour. */
    private static final int[] ROPE_TINT = {0xFFFFC79E, 0xFF9FE6E2};
    /** How far the mesh swings for a hard ball (degrees). */
    public static final float SHAKE = 17.0F;

    public static class State extends EntityRenderState {
        public float yaw;
        public float time;
        public float pop = 1.0F;
        public int phase;
        public float age;
        public final int[] score = new int[2];
        public int lastScorer;
        public int lastReason;
        public float shakePush;
        public float shakeAge = 999.0F;
        public final float[][] ground = new float[2][];
        public boolean near;
    }

    private final NetModel net;
    private final PegModel[] pegs = new PegModel[2];

    public VolleyNetRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.net = new NetModel(BbModel.load(context.getResourceManager(), MODEL, "peg_a", "peg_b"));
        this.pegs[Court.ORANGE] = new PegModel(BbModel.load(context.getResourceManager(), MODEL), "peg_a");
        this.pegs[Court.TEAL] = new PegModel(BbModel.load(context.getResourceManager(), MODEL), "peg_b");
        this.shadowRadius = 0.0F;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    protected AABB getBoundingBoxForCulling(VolleyNet e, float partial) {
        // the courts and the words belong to it
        return e.getBoundingBox().inflate(Court.DEPTH + 1.0, 3.5, Court.DEPTH + 1.0);
    }

    @Override
    public void extractRenderState(VolleyNet e, State s, float partial) {
        super.extractRenderState(e, s, partial);
        s.yaw = e.getYRot();
        s.time = e.level().getGameTime() + partial;
        s.pop = e.popScale(partial);
        s.phase = e.state();
        s.age = e.stateAge(partial);
        s.score[Court.ORANGE] = e.score(Court.ORANGE);
        s.score[Court.TEAL] = e.score(Court.TEAL);
        s.lastScorer = Math.min(1, e.lastScorer());
        s.lastReason = Math.min(3, e.lastReason());
        s.shakePush = e.shake().y();
        s.shakeAge = e.shakeAge(partial);
        for (int side = 0; side < 2; side++) {
            if (s.ground[side] == null || s.ground[side].length != e.ground[side].length) {
                s.ground[side] = new float[e.ground[side].length];
            }
            System.arraycopy(e.ground[side], 0, s.ground[side], 0, e.ground[side].length);
        }
        Minecraft mc = Minecraft.getInstance();
        s.near = mc.player != null && mc.player.distanceToSqr(e) < 10.0 * 10.0;
    }

    /** Blocks in the net's own frame (right, forward) to the world's axes. */
    private static float[] world(State s, double right, double forward) {
        float yaw = s.yaw * Mth.DEG_TO_RAD;
        return new float[] {(float) (-Mth.cos(yaw) * right - Mth.sin(yaw) * forward), (float) (-Mth.sin(yaw) * right + Mth.cos(yaw) * forward)};
    }

    @Override
    public void submit(State s, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        poseStack.pushPose();
        // in this frame +x is the net's right, +y up, -z its front (the orange court)
        poseStack.rotateDegrees(Axis.YP, 180.0F - s.yaw);
        poseStack.scale(s.pop, s.pop, s.pop);
        poseStack.pushPose();
        poseStack.scale(-1.0F, -1.0F, 1.0F);
        poseStack.translate(0.0F, -1.501F, 0.0F);
        collector.submitModel(this.net, s, poseStack, RenderTypes.entityCutout(TEXTURE), s.lightCoords, OverlayTexture.NO_OVERLAY, -1, null, s.outlineColor);
        poseStack.popPose();
        // a peg at each far corner, standing on whatever ground is there
        for (int side = 0; side < 2; side++) {
            double[][] line = Court.outline(side);
            float[] ground = s.ground[side];
            for (int i = 0; i < line.length; i++) {
                if (Math.abs(Math.abs(line[i][1]) - Court.DEPTH) > 1.0E-6 || Math.abs(Math.abs(line[i][0]) - Court.NET_HALF) > 1.0E-6) {
                    continue;
                }
                poseStack.pushPose();
                poseStack.translate((float) line[i][0], ground[i], (float) -line[i][1]);
                poseStack.scale(-1.0F, -1.0F, 1.0F);
                poseStack.translate(0.0F, -1.501F, 0.0F);
                collector.submitModel(this.pegs[side], s, poseStack, RenderTypes.entityCutout(TEXTURE), s.lightCoords, OverlayTexture.NO_OVERLAY, -1, null,
                        s.outlineColor);
                poseStack.popPose();
            }
        }
        poseStack.popPose();
        // the ropes of the courts, on the ground
        Vec3 origin = new Vec3(s.x, s.y, s.z);
        for (int side = 0; side < 2; side++) {
            double[][] line = Court.outline(side);
            float[] ground = s.ground[side];
            List<Vec3> pts = new ArrayList<>(line.length);
            for (int i = 0; i < line.length; i++) {
                float[] at = world(s, line[i][0], line[i][1]);
                pts.add(new Vec3(s.x + at[0], s.y + ground[i] + 0.035, s.z + at[1]));
            }
            Ropes.strip(collector, poseStack, origin, camera.pos, pts, 0.075F, ROPE, s.lightCoords, ROPE_TINT[side], 0.3F);
        }
        this.words(s, poseStack, collector, camera);
        super.submit(s, poseStack, collector, camera);
    }

    // ------------------------------------------------------------------ words in the air

    private static void word(PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera, float up, Component text, float size, int colour,
            boolean plate) {
        Font font = Minecraft.getInstance().font;
        poseStack.pushPose();
        poseStack.translate(0.0F, up, 0.0F);
        poseStack.rotate(camera.orientation);
        poseStack.scale(size, -size, size);
        collector.submitText(poseStack, -font.width(text) / 2.0F, -4.0F, text.getVisualOrderText(), true, Font.DisplayMode.NORMAL, LightCoordsUtil.FULL_BRIGHT,
                colour, plate ? 0x55000000 : 0, 0);
        poseStack.popPose();
    }

    private static MutableComponent number(State s, int side) {
        return Component.literal(Integer.toString(s.score[side])).withStyle(st -> st.withColor(Court.COLOURS[side]).withBold(true));
    }

    private void words(State s, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        // the score, each number on the side of its court as you look at the net
        float yaw = s.yaw * Mth.DEG_TO_RAD;
        Vector3f right = new Vector3f(1.0F, 0.0F, 0.0F).rotate(camera.orientation);
        boolean orangeRight = right.x * -Mth.sin(yaw) + right.z * Mth.cos(yaw) > 0.0F;
        int first = orangeRight ? Court.TEAL : Court.ORANGE;
        Component score = Component.empty().append(number(s, first)).append(Component.literal("  -  ").withStyle(st -> st.withColor(0xFFFFFF)))
                .append(number(s, 1 - first));
        float bump = s.phase == VolleyNet.POINT || s.phase == VolleyNet.WON ? Math.max(0.0F, 1.0F - s.age / 8.0F) * 0.5F : 0.0F;
        word(poseStack, collector, camera, (float) Court.NET_TOP + 0.75F, score, 0.065F * (1.0F + bump), 0xFFFFFFFF, true);
        if (s.phase == VolleyNet.POINT) {
            float k = Math.min(1.0F, s.age / 5.0F);
            float out = Mth.clamp((VolleyNet.POINT_TICKS - s.age) / 8.0F, 0.0F, 1.0F);
            float size = 0.08F * (0.6F + 0.4F * k + 0.25F * Mth.sin(k * Mth.PI)) * out;
            if (size > 0.004F) {
                word(poseStack, collector, camera, (float) Court.NET_TOP + 2.3F, Component.translatable("naufraghi.volley.word.point"), size,
                        0xFF000000 | Court.COLOURS[s.lastScorer], false);
                word(poseStack, collector, camera, (float) Court.NET_TOP + 1.6F, Component.translatable("naufraghi.volley.reason." + s.lastReason), 0.028F * out,
                        0xFFFFFFFF, true);
            }
        } else if (s.phase == VolleyNet.WON) {
            float out = Mth.clamp((VolleyNet.WON_TICKS - s.age) / 10.0F, 0.0F, 1.0F);
            float size = 0.055F * (1.0F + 0.1F * Mth.sin(s.age * 0.3F)) * Math.min(1.0F, s.age / 6.0F) * out;
            if (size > 0.004F) {
                word(poseStack, collector, camera, (float) Court.NET_TOP + 2.0F,
                        Component.translatable("naufraghi.volley.word.won." + s.lastScorer), size,
                        0xFF000000 | Court.COLOURS[s.lastScorer], true);
            }
        } else if (s.near && s.score[0] == 0 && s.score[1] == 0) {
            // nobody has scored yet: how it is played
            Minecraft mc = Minecraft.getInstance();
            boolean holding = mc.player != null && mc.player.getMainHandItem().is(ModItems.VOLLEY_BALL);
            if (s.phase == VolleyNet.IDLE && (holding || s.age > 60.0F)) {
                word(poseStack, collector, camera, (float) Court.NET_TOP + 1.5F, Component.translatable("naufraghi.volley.word.serve"), 0.02F, 0xFFFFFFFF, true);
            } else if (s.phase == VolleyNet.RALLY) {
                word(poseStack, collector, camera, (float) Court.NET_TOP + 1.5F, Component.translatable("naufraghi.volley.word.rally"), 0.02F, 0xFFFFFFFF, true);
            }
        }
    }

    // ------------------------------------------------------------------ models

    private static void rot(@Nullable ModelPart p, float rx, float ry, float rz) {
        if (p != null) {
            p.xRot += -rx * Mth.DEG_TO_RAD;
            p.yRot += -ry * Mth.DEG_TO_RAD;
            p.zRot += rz * Mth.DEG_TO_RAD;
        }
    }

    static final class NetModel extends Model<State> {
        private final @Nullable ModelPart mesh;
        private final @Nullable ModelPart flagL;
        private final @Nullable ModelPart flagR;
        private final @Nullable ModelPart tipL;
        private final @Nullable ModelPart tipR;

        NetModel(BbModel bb) {
            super(bb.root, RenderTypes::entityCutout);
            this.mesh = bb.find("net");
            this.flagL = bb.find("flag_l");
            this.flagR = bb.find("flag_r");
            this.tipL = bb.find("flag_l_tip");
            this.tipR = bb.find("flag_r_tip");
        }

        @Override
        public void setupAnim(State s) {
            super.setupAnim(s);
            // it hangs from its top cord: a breath of wind, and a swing away from the ball that hit it
            float swing = Mth.sin(s.time * 0.07F) * 1.3F;
            if (s.shakeAge >= 0.0F && s.shakeAge < 45.0F) {
                swing += s.shakePush * SHAKE * (float) Math.exp(-s.shakeAge / 10.0F) * Mth.cos(s.shakeAge * 0.5F);
            }
            rot(this.mesh, swing, 0.0F, 0.0F);
            rot(this.flagL, 0.0F, Mth.sin(s.time * 0.21F) * 14.0F, Mth.sin(s.time * 0.13F) * 4.0F);
            rot(this.flagR, 0.0F, Mth.sin(s.time * 0.19F + 1.3F) * 14.0F, Mth.sin(s.time * 0.15F + 0.7F) * 4.0F);
            // the end of each pennant flutters after the rest of it
            rot(this.tipL, 0.0F, Mth.sin(s.time * 0.21F - 0.9F) * 16.0F + Mth.sin(s.time * 0.83F) * 9.0F, 0.0F);
            rot(this.tipR, 0.0F, Mth.sin(s.time * 0.19F + 0.4F) * 16.0F + Mth.sin(s.time * 0.79F + 2.0F) * 9.0F, 0.0F);
        }
    }

    /** One of the court's pegs alone: everything else of the model is left undrawn. */
    static final class PegModel extends Model<State> {
        PegModel(BbModel bb, String bone) {
            super(bb.root, RenderTypes::entityCutout);
            for (ModelPart p : bb.root.getAllParts()) {
                p.skipDraw = true;
            }
            ModelPart peg = bb.find(bone);
            if (peg != null) {
                for (ModelPart p : peg.getAllParts()) {
                    p.skipDraw = false;
                }
            }
        }
    }
}
