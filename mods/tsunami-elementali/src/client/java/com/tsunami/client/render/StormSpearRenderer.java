package com.tsunami.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.tsunami.entity.StormSpearEntity;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.AABB;

/**
 * The thrown storm spear: its 3D item model pointing where it flies (crackling with light), quivering when it
 * sticks in.
 */
public class StormSpearRenderer extends EntityRenderer<StormSpearEntity, StormSpearRenderer.State> {
    /** The model's size, about as long as in the hand. */
    static final float SCALE = 1.6F;
    /**
     * How the item's model lies: its tip points along the model's (TIP_X, TIP_Y) diagonal in the item's
     * square; turned so that it points along +X (the direction of flight after the yaw and pitch).
     */
    static final float TIP_ANGLE = -45.0F;
    /**
     * From the model's centre to its tip, in blocks once scaled (the tip ends 0.3 blocks ahead of the
     * entity): the tip is at (18.18, 18.18) px of the model, 14.4 px from the centre along the diagonal.
     */
    static final float HALF = 14.4F / 16.0F * SCALE;
    private final ItemModelResolver items;

    public static class State extends EntityRenderState {
        public final ItemStackRenderState item = new ItemStackRenderState();
        public float yRot;
        public float xRot;
        public float shake;
    }

    public StormSpearRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.items = context.getItemModelResolver();
        this.shadowRadius = 0.15F;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(StormSpearEntity e, State s, float partial) {
        super.extractRenderState(e, s, partial);
        s.yRot = e.getYRot(partial);
        s.xRot = e.getXRot(partial);
        s.shake = e.shakeTime - partial;
        this.items.updateForNonLiving(s.item, e.getPickupItemStackOrigin(), ItemDisplayContext.NONE, e);
    }

    @Override
    protected AABB getBoundingBoxForCulling(StormSpearEntity e, float partialTicks) {
        return e.getBoundingBox().inflate(2.0);
    }

    @Override
    public void submit(State s, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        poseStack.pushPose();
        poseStack.rotateDegrees(Axis.YP, s.yRot - 90.0F);
        poseStack.rotateDegrees(Axis.ZP, s.xRot);
        if (s.shake > 0.0F) {
            poseStack.rotateDegrees(Axis.ZP, -Mth.sin(s.shake * 3.0F) * s.shake * 0.8F);
        }
        poseStack.translate(-(HALF - 0.3F), 0.0F, 0.0F);
        poseStack.rotateDegrees(Axis.ZP, TIP_ANGLE);
        poseStack.scale(SCALE, SCALE, SCALE);
        s.item.submit(poseStack, collector, Beams.FULL, OverlayTexture.NO_OVERLAY, s.outlineColor);
        poseStack.popPose();
        // a little halo of light at the tip
        poseStack.pushPose();
        poseStack.translate(0.0F, 0.0F, 0.0F);
        Beams.billboard(poseStack, collector, BoltRenderer.GLOW, camera.orientation, 0.55F + 0.1F * Mth.sin(s.ageInTicks * 1.7F), 0x707FDBFF,
                s.ageInTicks * 0.3F, false);
        poseStack.popPose();
        super.submit(s, poseStack, collector, camera);
    }
}
