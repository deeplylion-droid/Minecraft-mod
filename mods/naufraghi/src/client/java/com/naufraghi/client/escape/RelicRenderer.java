package com.naufraghi.client.escape;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.naufraghi.entity.Relic;
import com.naufraghi.item.ModItems;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/** The tide blade over its pedestal: it hangs point down, turns slowly and rises and falls in the water. */
public class RelicRenderer extends EntityRenderer<Relic, RelicRenderer.State> {
    public static class State extends EntityRenderState {
        public final ItemStackRenderState blade = new ItemStackRenderState();
        public float age;
    }

    private static @Nullable ItemStack blade;
    private final ItemModelResolver items;

    public RelicRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.items = context.getItemModelResolver();
        this.shadowRadius = 0.0F;
    }

    private static ItemStack blade() {
        if (blade == null) {
            blade = new ItemStack(ModItems.TIDE_BLADE);
        }
        return blade;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(Relic e, State s, float partial) {
        super.extractRenderState(e, s, partial);
        s.age = e.tickCount + partial;
        // NONE: the 3D model without the hand's turns
        this.items.updateForNonLiving(s.blade, blade(), ItemDisplayContext.NONE, e);
    }

    @Override
    public void submit(State s, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        poseStack.pushPose();
        poseStack.translate(0.0F, 0.95F + Mth.sin(s.age * 0.06F) * 0.08F, 0.0F);
        poseStack.rotateDegrees(Axis.YP, s.age * 1.6F);
        poseStack.rotateDegrees(Axis.ZP, 180.0F);
        poseStack.scale(1.1F, 1.1F, 1.1F);
        // the runes glow by themselves; the rest is lit a little more than the dark around it
        int light = LightCoordsUtil.pack(Math.max(9, LightCoordsUtil.block(s.lightCoords)), LightCoordsUtil.sky(s.lightCoords));
        s.blade.submit(poseStack, collector, light, OverlayTexture.NO_OVERLAY, s.outlineColor);
        poseStack.popPose();
        super.submit(s, poseStack, collector, camera);
    }
}
