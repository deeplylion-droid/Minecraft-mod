package com.tsunami.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.tsunami.element.Element;
import com.tsunami.entity.EssenceOrb;
import com.tsunami.item.ModItems;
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
import net.minecraft.world.item.ItemStack;

/** A drop of essence: the essence turning in a halo of its colour, bigger when it is worth more. */
public class OrbRenderer extends EntityRenderer<EssenceOrb, OrbRenderer.State> {
    public static class State extends EntityRenderState {
        public final ItemStackRenderState item = new ItemStackRenderState();
        public int colour;
        public float size;
    }

    private final ItemModelResolver items;
    private final ItemStack[] stacks = new ItemStack[Element.ALL.length];

    public OrbRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.items = context.getItemModelResolver();
        this.shadowRadius = 0.15F;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    private ItemStack stack(Element e) {
        if (this.stacks[e.ordinal()] == null) {
            this.stacks[e.ordinal()] = new ItemStack(ModItems.essenceOf(e));
        }
        return this.stacks[e.ordinal()];
    }

    @Override
    public void extractRenderState(EssenceOrb e, State s, float partial) {
        super.extractRenderState(e, s, partial);
        Element el = e.element();
        s.colour = el.colour;
        s.size = 0.45F + 0.12F * Mth.sqrt(Math.max(1, e.amount()));
        this.items.updateForNonLiving(s.item, this.stack(el), ItemDisplayContext.GROUND, e);
    }

    @Override
    protected int getBlockLightLevel(EssenceOrb e, net.minecraft.core.BlockPos pos) {
        return 15;
    }

    @Override
    public void submit(State s, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        float bob = Mth.sin(s.ageInTicks * 0.15F) * 0.06F;
        poseStack.pushPose();
        poseStack.translate(0.0F, 0.18F + bob, 0.0F);
        Beams.billboard(poseStack, collector, BoltRenderer.GLOW, camera.orientation, s.size * (1.0F + 0.12F * Mth.sin(s.ageInTicks * 0.4F)),
                0xB0000000 | s.colour, s.ageInTicks * 0.05F, false);
        poseStack.rotateDegrees(Axis.YP, s.ageInTicks * 6.0F);
        poseStack.scale(s.size * 1.3F, s.size * 1.3F, s.size * 1.3F);
        poseStack.translate(0.0F, -0.15F, 0.0F);
        s.item.submit(poseStack, collector, s.lightCoords, OverlayTexture.NO_OVERLAY, s.outlineColor);
        poseStack.popPose();
        super.submit(s, poseStack, collector, camera);
    }
}
