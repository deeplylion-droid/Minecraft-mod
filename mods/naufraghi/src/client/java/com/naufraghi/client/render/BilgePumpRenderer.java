package com.naufraghi.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.naufraghi.Naufraghi;
import com.naufraghi.entity.BilgePump;
import com.naufraghi.wreck.Wreck;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;

/**
 * The wreck's bilge pump: the lever rocks down and up at every stroke, the rod goes in and out of
 * the barrel, and the long handle is there only once it has been found and fitted.
 */
public class BilgePumpRenderer extends EntityRenderer<BilgePump, BilgePumpRenderer.State> {
    private static final Identifier TEXTURE = Naufraghi.id("textures/entity/bilge_pump.png");
    private static final Identifier MODEL = Naufraghi.id("geometry/bilge_pump.bbmodel");
    /** The lever's angle (Blockbench degrees about X) at rest and pushed all the way down. */
    public static float LEVER_REST = 0.0F;
    public static float LEVER_DOWN = 24.0F;
    /** How far the rod goes into the barrel at the bottom of a stroke (model pixels). */
    public static float ROD_TRAVEL = 2.0F;

    public static class State extends EntityRenderState {
        public float yaw;
        public float stroke;
        public boolean handle;
    }

    private @Nullable Model model;
    private boolean failed;

    public BilgePumpRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.5F;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(BilgePump e, State s, float partial) {
        super.extractRenderState(e, s, partial);
        s.yaw = e.getYRot();
        s.stroke = e.sinceStroke(partial);
        s.handle = e.handle();
    }

    private @Nullable Model model() {
        if (this.model == null && !this.failed) {
            try {
                this.model = new Model(BbModel.load(Minecraft.getInstance().getResourceManager(), MODEL));
            } catch (RuntimeException e) {
                this.failed = true;
                Naufraghi.LOGGER.error("The bilge pump's model could not be read", e);
            }
        }
        return this.model;
    }

    @Override
    public void submit(State s, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        Model m = this.model();
        if (m != null) {
            poseStack.pushPose();
            poseStack.rotateDegrees(Axis.YP, -s.yaw);
            poseStack.rotateDegrees(Axis.YP, 180.0F);
            poseStack.scale(-1.0F, -1.0F, 1.0F);
            poseStack.translate(0.0F, -1.501F, 0.0F);
            collector.submitModel(m, s, poseStack, RenderTypes.entityCutout(TEXTURE), s.lightCoords, OverlayTexture.NO_OVERLAY, -1, null,
                    s.outlineColor);
            poseStack.popPose();
        }
        super.submit(s, poseStack, collector, camera);
    }

    /** 0 at rest, 1 at the bottom of a stroke: down quickly, up a little slower. */
    public static float strokeDepth(float since) {
        float len = Wreck.STROKE_TICKS;
        if (since < 0.0F || since >= len) {
            return 0.0F;
        }
        float t = since / len;
        return t < 0.4F ? Mth.sin(t / 0.4F * Mth.HALF_PI) : Mth.cos((t - 0.4F) / 0.6F * Mth.HALF_PI);
    }

    static final class Model extends EntityModel<State> {
        private final @Nullable ModelPart lever, handle, rod;

        Model(BbModel bb) {
            super(bb.root, RenderTypes::entityCutout);
            this.lever = bb.find("lever");
            this.handle = bb.find("handle");
            this.rod = bb.find("rod");
        }

        @Override
        public void setupAnim(State s) {
            super.setupAnim(s);
            float d = s.handle ? strokeDepth(s.stroke) : 0.0F;
            if (this.lever != null) {
                // Blockbench degrees about X become ModelPart radians with the sign flipped (see BbModel)
                this.lever.xRot -= Mth.lerp(d, LEVER_REST, LEVER_DOWN) * Mth.DEG_TO_RAD;
            }
            if (this.rod != null) {
                // ModelPart y points down: the rod is pulled up when the handle goes down
                this.rod.y -= d * ROD_TRAVEL;
            }
            if (this.handle != null) {
                this.handle.visible = s.handle;
            }
        }
    }
}
