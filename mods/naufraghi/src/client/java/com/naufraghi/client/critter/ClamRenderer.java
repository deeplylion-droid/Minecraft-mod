package com.naufraghi.client.critter;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.naufraghi.Naufraghi;
import com.naufraghi.client.render.BbModel;
import com.naufraghi.entity.GiantClam;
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
 * The giant clam: the upper shell opens on its hinge and snaps shut, the coloured mantle ripples
 * along the lips, the pearl shines inside while it is there.
 */
public class ClamRenderer extends EntityRenderer<GiantClam, ClamRenderer.State> {
    private static final Identifier TEXTURE = Naufraghi.id("textures/entity/giant_clam.png");
    private static final Identifier GLOW = Naufraghi.id("textures/entity/giant_clam_glow.png");

    public static class State extends EntityRenderState {
        public float yaw;
        public float open;
        public float time;
        public boolean pearl;
        public boolean holding;
    }

    private final Model model;
    private final boolean glow;

    public ClamRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.model = new Model(BbModel.load(context.getResourceManager(), Naufraghi.id("geometry/giant_clam.bbmodel")));
        this.glow = context.getResourceManager().getResource(GLOW).isPresent();
        this.shadowRadius = 0.0F;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(GiantClam e, State s, float partial) {
        super.extractRenderState(e, s, partial);
        s.yaw = e.getYRot();
        s.open = e.open(partial);
        s.time = e.tickCount + partial + e.getId() * 7;
        s.pearl = e.pearl();
        s.holding = e.trappedId() >= 0;
    }

    @Override
    public void submit(State s, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        poseStack.pushPose();
        poseStack.rotateDegrees(Axis.YP, 180.0F - s.yaw);
        poseStack.scale(-1.0F, -1.0F, 1.0F);
        poseStack.translate(0.0F, -1.501F, 0.0F);
        collector.submitModel(this.model, s, poseStack, RenderTypes.entityCutout(TEXTURE), s.lightCoords, OverlayTexture.NO_OVERLAY, -1, null,
                s.outlineColor);
        if (this.glow && s.open > 0.1F) {
            collector.submitModel(this.model, s, poseStack, RenderTypes.eyes(GLOW), s.lightCoords, OverlayTexture.NO_OVERLAY, -1, null, s.outlineColor);
        }
        poseStack.popPose();
        super.submit(s, poseStack, collector, camera);
    }

    static final class Model extends EntityModel<State> {
        private final @Nullable ModelPart upper, mantle, pearl;

        Model(BbModel bb) {
            super(bb.root, RenderTypes::entityCutout);
            this.upper = bb.find("upper");
            this.mantle = bb.find("mantle");
            this.pearl = bb.find("pearl");
        }

        @Override
        public void setupAnim(State s) {
            super.setupAnim(s);
            if (this.upper != null) {
                // the hinge is at the back: the front lip rises
                this.upper.xRot += s.open * GiantClam.OPEN_ANGLE * Mth.DEG_TO_RAD * HINGE;
            }
            if (this.mantle != null) {
                // the flesh swells a little when it is open and draws in when it shuts
                float k = Mth.clamp(s.open * 1.4F, 0.0F, 1.0F);
                this.mantle.yScale = 0.55F + 0.45F * k + 0.04F * Mth.sin(s.time * 0.13F) * k;
                this.mantle.xScale = 0.97F + 0.03F * k;
                this.mantle.zScale = 0.97F + 0.03F * k;
            }
            if (this.pearl != null) {
                this.pearl.visible = s.pearl && s.open > 0.04F;
            }
        }
    }

    /** Which way the upper shell turns on its hinge (the model's back is +Z). */
    public static final float HINGE = -1.0F;
}
