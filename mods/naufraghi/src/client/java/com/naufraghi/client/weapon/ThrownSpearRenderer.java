package com.naufraghi.client.weapon;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.naufraghi.entity.ThrownSpear;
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
 * The thrown spear: the same 3D model as in the hand, as long as it looks there (x1.7), pointing where
 * it flies, the tip a little into whatever it stuck in.
 */
public class ThrownSpearRenderer extends EntityRenderer<ThrownSpear, ThrownSpearRenderer.State> {
    /** The model's scale in the hand (the vanilla spear's): the spear is about 2.3 blocks long. */
    private static final float SCALE = 1.7F;
    /** From the model's centre to its tip, in blocks once scaled. */
    private static final float HALF = 15.0F * Mth.SQRT_OF_TWO / 2.0F / 16.0F * SCALE;
    private final ItemModelResolver items;

    public static class State extends EntityRenderState {
        public final ItemStackRenderState item = new ItemStackRenderState();
        public float yRot;
        public float xRot;
        public float shake;
    }

    public ThrownSpearRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.items = context.getItemModelResolver();
        this.shadowRadius = 0.15F;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(ThrownSpear e, State s, float partial) {
        super.extractRenderState(e, s, partial);
        s.yRot = e.getYRot(partial);
        s.xRot = e.renderPitch(partial);
        s.shake = e.shakeTime - partial;
        this.items.updateForNonLiving(s.item, e.getPickupItemStackOrigin(), ItemDisplayContext.NONE, e);
    }

    @Override
    protected AABB getBoundingBoxForCulling(ThrownSpear e, float partialTicks) {
        return e.getBoundingBox().inflate(2.0);
    }

    @Override
    public void submit(State s, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        poseStack.pushPose();
        poseStack.rotateDegrees(Axis.YP, s.yRot - 90.0F);
        poseStack.rotateDegrees(Axis.ZP, s.xRot);
        if (s.shake > 0.0F) {
            // it quivers after sticking in
            poseStack.rotateDegrees(Axis.ZP, -Mth.sin(s.shake * 3.0F) * s.shake * 0.8F);
        }
        // the tip 0.3 blocks ahead of the entity's position
        poseStack.translate(-(HALF - 0.3F), 0.0F, 0.0F);
        // the model's tip (top left) along +X
        poseStack.rotateDegrees(Axis.ZP, -135.0F);
        poseStack.scale(SCALE, SCALE, SCALE);
        s.item.submit(poseStack, collector, s.lightCoords, OverlayTexture.NO_OVERLAY, s.outlineColor);
        poseStack.popPose();
        super.submit(s, poseStack, collector, camera);
    }
}
