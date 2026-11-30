package com.naufraghi.client.weapon;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.naufraghi.entity.Boomerang;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

import java.util.HashSet;
import java.util.Set;

/**
 * The boomerang in flight: flat, spinning fast around its own middle, a little tilted like a real one;
 * what it is bringing back rides on it.
 */
public class BoomerangRenderer extends EntityRenderer<Boomerang, BoomerangRenderer.State> {
    /** Degrees per tick. */
    private static final float SPIN = 47.0F;
    /** The middle of the V in the model (pixels): it spins around there. */
    private static final float MID_X = 9.0F;
    private static final float MID_Y = 7.4F;
    private static final Set<Integer> PLAYING = new HashSet<>();
    private final ItemModelResolver items;

    public static class State extends EntityRenderState {
        public final ItemStackRenderState item = new ItemStackRenderState();
        public final ItemStackRenderState carried = new ItemStackRenderState();
        public boolean hasCarried;
        public float spin;
        public float yaw;
    }

    public BoomerangRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.items = context.getItemModelResolver();
        this.shadowRadius = 0.2F;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(Boomerang e, State s, float partial) {
        super.extractRenderState(e, s, partial);
        s.spin = (e.tickCount + partial) * SPIN;
        s.yaw = e.getYRot();
        this.items.updateForNonLiving(s.item, e.item(), ItemDisplayContext.NONE, e);
        ItemStack c = e.carried();
        s.hasCarried = !c.isEmpty();
        if (s.hasCarried) {
            this.items.updateForNonLiving(s.carried, c, ItemDisplayContext.GROUND, e);
        }
        // the whirr follows each boomerang while it flies
        if (PLAYING.add(e.getId())) {
            Minecraft.getInstance().getSoundManager().play(new BoomerangSound(e, PLAYING));
        }
    }

    @Override
    public void submit(State s, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        poseStack.pushPose();
        poseStack.rotateDegrees(Axis.YP, -s.yaw);
        // tilted like a real boomerang in flight
        poseStack.rotateDegrees(Axis.ZP, 18.0F);
        poseStack.rotateDegrees(Axis.YP, -s.spin);
        // lay the model (drawn in the XY plane) flat and spin it around the middle of its V
        poseStack.rotateDegrees(Axis.XP, 90.0F);
        poseStack.translate(-(MID_X - 8.0F) / 16.0F, -(MID_Y - 8.0F) / 16.0F, 0.0F);
        poseStack.scale(1.25F, 1.25F, 1.25F);
        s.item.submit(poseStack, collector, s.lightCoords, OverlayTexture.NO_OVERLAY, s.outlineColor);
        poseStack.popPose();
        if (s.hasCarried) {
            poseStack.pushPose();
            poseStack.translate(0.0F, -0.15F, 0.0F);
            poseStack.rotateDegrees(Axis.YP, -s.spin * 0.25F);
            poseStack.scale(0.7F, 0.7F, 0.7F);
            s.carried.submit(poseStack, collector, s.lightCoords, OverlayTexture.NO_OVERLAY, s.outlineColor);
            poseStack.popPose();
        }
        super.submit(s, poseStack, collector, camera);
    }
}
