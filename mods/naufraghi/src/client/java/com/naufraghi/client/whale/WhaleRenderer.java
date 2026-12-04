package com.naufraghi.client.whale;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.naufraghi.Naufraghi;
import com.naufraghi.client.render.BbModel;
import com.naufraghi.entity.Whale;
import com.naufraghi.whale.WhaleMotion;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;

/**
 * The humpback whale. The entity only travels along the sea: how high the body is, its pitch and
 * its roll come from {@link WhaleMotion} (the same numbers that place its riders), and the Blockbench
 * model plays its own animations on top (the swim always, at the pace of the way it makes; the
 * breach, the flukes, the flipper slap, the gulp).
 */
public class WhaleRenderer extends EntityRenderer<Whale, WhaleRenderer.State> {
    private static final Identifier TEXTURE = Naufraghi.id("textures/entity/whale.png");
    /** The acts' animations come in and go out over this long (seconds). */
    private static final float BLEND = 0.25F;

    public static class State extends EntityRenderState {
        public float yaw;
        public int act;
        public float age;
        public float time;
        public float scale = 1.0F;
        public float swim;
    }

    private final Model model;

    public WhaleRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.model = new Model(BbModel.load(context.getResourceManager(), Naufraghi.id("geometry/whale.bbmodel")));
        this.shadowRadius = 0.0F;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    protected AABB getBoundingBoxForCulling(Whale e, float partialTicks) {
        // the whole body, wherever the act throws it
        float k = e.scale();
        return e.getBoundingBox().inflate(11.0 * k, 9.0 * k, 11.0 * k);
    }

    @Override
    public void extractRenderState(Whale e, State s, float partial) {
        super.extractRenderState(e, s, partial);
        s.yaw = Mth.rotLerp(partial, e.yRotO, e.getYRot());
        s.act = e.act();
        s.age = e.actAge(partial);
        s.time = e.level().getGameTime() + partial;
        s.scale = e.scale();
        s.swim = Mth.lerp(partial, e.swimClockO, e.swimClock);
        // lit where its back is: at the surface by the sky, in the deep by the dark water
        float c = (WhaleMotion.centre(s.act, s.age) + WhaleMotion.HEIGHT * 0.5F) * s.scale;
        double surface = e.level().getSeaLevel() - Whale.SURFACE;
        BlockPos p = BlockPos.containing(s.x, c > -2.0F ? Math.max(surface + c, surface + 0.6) : surface + c, s.z);
        s.lightCoords = LightCoordsUtil.pack(e.level().getBrightness(LightLayer.BLOCK, p), e.level().getBrightness(LightLayer.SKY, p));
    }

    @Override
    public void submit(State s, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        poseStack.pushPose();
        float c = WhaleMotion.centre(s.act, s.age) + WhaleMotion.bob(s.time);
        float half = WhaleMotion.HEIGHT * 0.5F * s.scale;
        // after this: +x its right, +y up, -z its snout
        poseStack.rotateDegrees(Axis.YP, 180.0F - s.yaw);
        poseStack.translate(0.0F, (c - WhaleMotion.CRUISE) * s.scale + half, 0.0F);
        poseStack.rotateDegrees(Axis.XP, WhaleMotion.pitch(s.act, s.age));
        poseStack.rotateDegrees(Axis.ZP, -WhaleMotion.roll(s.act, s.age));
        poseStack.translate(0.0F, -half, 0.0F);
        poseStack.scale(s.scale, s.scale, s.scale);
        poseStack.scale(-1.0F, -1.0F, 1.0F);
        poseStack.translate(0.0F, -1.501F, 0.0F);
        collector.submitModel(this.model, s, poseStack, RenderTypes.entityCutout(TEXTURE), s.lightCoords, OverlayTexture.NO_OVERLAY, -1, null,
                s.outlineColor);
        poseStack.popPose();
        super.submit(s, poseStack, collector, camera);
    }

    static final class Model extends EntityModel<State> {
        private final BbModel bb;
        private final @Nullable ModelPart jaw;

        Model(BbModel bb) {
            super(bb.root, RenderTypes::entityCutout);
            this.bb = bb;
            this.jaw = bb.find("jaw");
        }

        private float play(String name, float seconds, float weight) {
            BbModel.Animation a = this.bb.animations.get(name);
            if (a == null || weight <= 0.001F) {
                return 0.0F;
            }
            a.apply(a.loop ? seconds % a.length : Mth.clamp(seconds, 0.0F, a.length), weight);
            return weight;
        }

        /** In at the start of the act, out at its end. */
        private static float fade(float seconds, float length) {
            return Mth.clamp(Math.min(seconds / BLEND, (length - seconds) / BLEND), 0.0F, 1.0F);
        }

        @Override
        public void setupAnim(State s) {
            super.setupAnim(s);
            float t = s.age / 20.0F;
            float acting = 0.0F;
            switch (s.act) {
                case WhaleMotion.BREACH -> {
                    float len = WhaleMotion.BREACH_TICKS / 20.0F;
                    acting = this.play("breach", WhaleMotion.breachClip(s.age), fade(t, len));
                }
                case WhaleMotion.FLUKE -> acting = this.play("fluke", t, Mth.clamp(t / BLEND, 0.0F, 1.0F));
                case WhaleMotion.SLAP -> acting = this.play("slap", t, fade(t, WhaleMotion.SLAP_TICKS / 20.0F));
                case WhaleMotion.RISE -> {
                    // it comes up with its mouth open, and shuts it as it breaks the surface
                    BbModel.Animation gulp = this.bb.animations.get("gulp");
                    float len = WhaleMotion.RISE_TICKS / 20.0F;
                    if (gulp != null) {
                        this.play("gulp", t / len * gulp.length, fade(t, len));
                    }
                }
                default -> {
                }
            }
            // the swim under everything: the breach has its own tail beats
            float swim = s.act == WhaleMotion.BREACH ? 1.0F - acting : 1.0F - acting * 0.6F;
            this.play("swim", s.swim, swim);
            if (this.jaw != null && s.act == WhaleMotion.BLOW) {
                // a breath: the jaw gives a little
                this.jaw.xRot += 0.05F * WhaleMotion.bell(s.age, 14.0F, 30.0F, 50.0F);
            }
        }
    }
}
