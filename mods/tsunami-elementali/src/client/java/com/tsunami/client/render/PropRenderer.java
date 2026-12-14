package com.tsunami.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.tsunami.Tsunami;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;

/** A machine of the bunker drawn from its Blockbench model (opaque, gel and glow passes, like the creatures). */
public abstract class PropRenderer<T extends Entity> extends EntityRenderer<T, AnimState> {
    protected final AnimModel model;
    protected final AnimModel gel;
    protected final AnimModel glow;
    protected final Identifier texture;
    protected final Identifier glowTexture;

    protected PropRenderer(EntityRendererProvider.Context context, AnimModel.Spec spec, float shadow) {
        super(context);
        this.shadowRadius = shadow;
        this.model = AnimModel.load(context.getResourceManager(), spec, AnimModel.Pass.OPAQUE);
        AnimModel g = AnimModel.load(context.getResourceManager(), spec, AnimModel.Pass.GEL);
        this.gel = g.hasGel() ? g : null;
        this.texture = Tsunami.id("textures/entity/" + spec.name() + ".png");
        Identifier glowId = Tsunami.id("textures/entity/" + spec.name() + "_glow.png");
        this.glowTexture = context.getResourceManager().getResource(glowId).isPresent() ? glowId : null;
        this.glow = this.glowTexture != null ? AnimModel.load(context.getResourceManager(), spec, AnimModel.Pass.ALL) : null;
    }

    /** The same code pose for every pass. */
    protected void setPoser(java.util.function.BiConsumer<AnimModel, AnimState> poser) {
        this.model.poser = poser;
        if (this.gel != null) {
            this.gel.poser = poser;
        }
        if (this.glow != null) {
            this.glow.poser = poser;
        }
    }

    @Override
    public AnimState createRenderState() {
        return new AnimState();
    }

    @Override
    public void extractRenderState(T e, AnimState s, float partial) {
        super.extractRenderState(e, s, partial);
        s.bodyRot = e.getYRot(partial);
        s.yRot = 0.0F;
        s.xRot = 0.0F;
        s.dying = -1.0F;
        s.action = 0;
        s.forced = null;
    }

    @Override
    public void submit(AnimState s, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        poseStack.pushPose();
        poseStack.rotateDegrees(Axis.YP, 180.0F - s.bodyRot);
        poseStack.scale(-1.0F, -1.0F, 1.0F);
        poseStack.translate(0.0F, -1.501F, 0.0F);
        collector.submitModel(this.model, s, poseStack, RenderTypes.entityCutout(this.texture), s.lightCoords, OverlayTexture.NO_OVERLAY, s.outlineColor);
        if (this.gel != null) {
            collector.order(1).submitModel(this.gel, s, poseStack, RenderTypes.entityTranslucent(this.texture), s.lightCoords, OverlayTexture.NO_OVERLAY,
                    s.outlineColor);
        }
        if (this.glow != null) {
            collector.order(2).submitModel(this.glow, s, poseStack, RenderTypes.eyes(this.glowTexture), s.lightCoords, OverlayTexture.NO_OVERLAY,
                    s.outlineColor);
        }
        poseStack.popPose();
        this.extra(s, poseStack, collector, camera);
        super.submit(s, poseStack, collector, camera);
    }

    /** More drawing at the entity's position (world axes). */
    protected void extra(AnimState s, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
    }
}
