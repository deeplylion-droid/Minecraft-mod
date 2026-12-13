package com.naufraghi.client.escape;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.naufraghi.Naufraghi;
import com.naufraghi.client.render.BbModel;
import com.naufraghi.entity.PirateCannon;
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
 * A cannon on the pirates' deck: the barrel turns up and down to its aim and jumps back on its carriage
 * when it fires; spiked (hit five times) it droops on its trunnions.
 */
public class CannonRenderer extends EntityRenderer<PirateCannon, CannonRenderer.State> {
    private static final Identifier TEXTURE = Naufraghi.id("textures/entity/cannon.png");
    private static final Identifier MODEL = Naufraghi.id("geometry/cannon.bbmodel");
    /** How far the barrel slides back when it fires (model pixels). */
    public static final float RECOIL = 3.0F;
    /** How far the drawn barrel turns (degrees): up to the lid of the gun port, down to the carriage's transom. */
    public static final float MAX_PITCH = 2.5F, MIN_PITCH = -13.0F;

    public static class State extends EntityRenderState {
        public float yaw;
        public float pitch;
        public float sinceFired;
        public boolean spiked;
    }

    private @Nullable Model model;
    private boolean failed;

    public CannonRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.6F;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(PirateCannon e, State s, float partial) {
        super.extractRenderState(e, s, partial);
        s.yaw = e.getYRot(partial);
        s.pitch = e.barrelPitch();
        s.sinceFired = e.sinceFired(partial);
        s.spiked = e.damage() >= PirateCannon.HITS;
    }

    private @Nullable Model model() {
        if (this.model == null && !this.failed) {
            try {
                this.model = new Model(BbModel.load(Minecraft.getInstance().getResourceManager(), MODEL));
            } catch (RuntimeException e) {
                this.failed = true;
                Naufraghi.LOGGER.error("The cannon's model could not be read", e);
            }
        }
        return this.model;
    }

    /** 0..1: back fast in two ticks, then rolled forward again slowly. */
    public static float recoil(float since) {
        if (since < 0.0F || since >= PirateCannon.RECOIL_TICKS) {
            return 0.0F;
        }
        if (since < 2.0F) {
            return since / 2.0F;
        }
        float u = (since - 2.0F) / (PirateCannon.RECOIL_TICKS - 2.0F);
        return 1.0F - u * u * (3.0F - 2.0F * u);
    }

    @Override
    public void submit(State s, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        Model m = this.model();
        if (m != null) {
            poseStack.pushPose();
            poseStack.rotateDegrees(Axis.YP, 180.0F - s.yaw);
            poseStack.scale(-1.0F, -1.0F, 1.0F);
            poseStack.translate(0.0F, -1.501F, 0.0F);
            collector.submitModel(m, s, poseStack, RenderTypes.entityCutout(TEXTURE), s.lightCoords, OverlayTexture.NO_OVERLAY, -1, null,
                    s.outlineColor);
            poseStack.popPose();
        }
        super.submit(s, poseStack, collector, camera);
    }

    static final class Model extends EntityModel<State> {
        private final @Nullable ModelPart barrel;

        Model(BbModel bb) {
            super(bb.root, RenderTypes::entityCutout);
            this.barrel = bb.find("barrel");
        }

        @Override
        public void setupAnim(State s) {
            super.setupAnim(s);
            if (this.barrel == null) {
                return;
            }
            // ModelPart xRot > 0 lowers the muzzle (it points to -Z): the aim raises it
            // the shot flies at its own angle; the drawn barrel stops before it enters the carriage or the port's lid
            float pitch = s.spiked ? -12.0F : Mth.clamp(s.pitch, MIN_PITCH, MAX_PITCH);
            this.barrel.xRot -= pitch * Mth.DEG_TO_RAD;
            // ModelPart z points away from the muzzle: the recoil pushes it there
            this.barrel.z += recoil(s.sinceFired) * RECOIL;
        }
    }
}
