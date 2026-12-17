package com.prigioni.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.prigioni.block.PedestalBlockEntity;
import com.prigioni.market.Market;
import com.prigioni.prison.Money;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Tonino's market: over every pedestal its product floats and turns, and when you come near the price and the
 * name show above it (turned to you).
 */
public class PedestalRenderer implements BlockEntityRenderer<PedestalBlockEntity, PedestalRenderer.State> {
    /** The pedestal is 12 px high: the product floats a little above it. */
    public static final float ITEM_Y = 1.08F;
    public static final float ITEM_SCALE = 1.5F;
    /** The labels show within this many blocks. */
    public static final double LABEL_RANGE = 9.0;
    private static final int PRICE = 0xFFFFD84A;
    private static final int NAME = 0xFFFFFFFF;

    public static class State extends BlockEntityRenderState {
        public final ItemStackRenderState item = new ItemStackRenderState();
        public boolean has;
        public float spin;
        public float bob;
        public boolean label;
        public Component price = Component.empty();
        public Component name = Component.empty();
    }

    private final ItemModelResolver items;

    public PedestalRenderer(BlockEntityRendererProvider.Context context) {
        this.items = context.itemModelResolver();
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(PedestalBlockEntity be, State s, float partial, Vec3 camera, ModelFeatureRenderer.@Nullable CrumblingOverlay breaking) {
        BlockEntityRenderer.super.extractRenderState(be, s, partial, camera, breaking);
        int i = be.offer();
        s.has = i >= 0 && i < Market.CATALOGUE.size();
        if (!s.has) {
            s.item.clear();
            return;
        }
        Market.Offer o = Market.CATALOGUE.get(i);
        ItemStack stack = o.stack();
        this.items.updateForTopItem(s.item, stack, ItemDisplayContext.GROUND, be.getLevel(), null, (int) be.getBlockPos().asLong());
        long time = be.getLevel() != null ? be.getLevel().getGameTime() : 0L;
        float t = (time % 7200L) + partial;
        // each pedestal turns a little out of step with the others
        float phase = (be.getBlockPos().getX() * 7 + be.getBlockPos().getZ() * 13) % 40;
        s.spin = (t + phase) * 2.2F;
        s.bob = Mth.sin((t + phase) * 0.08F) * 0.06F;
        Vec3 centre = Vec3.atCenterOf(be.getBlockPos());
        s.label = centre.distanceToSqr(camera) < LABEL_RANGE * LABEL_RANGE;
        if (s.label) {
            s.price = Component.literal(Money.format(o.price()));
            Component n = stack.getHoverName();
            s.name = o.count() > 1 ? Component.literal(o.count() + "× ").append(n) : n;
        }
    }

    @Override
    public void submit(State s, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        if (!s.has) {
            return;
        }
        poseStack.pushPose();
        poseStack.translate(0.5F, ITEM_Y + s.bob, 0.5F);
        poseStack.rotateDegrees(Axis.YP, s.spin);
        poseStack.scale(ITEM_SCALE, ITEM_SCALE, ITEM_SCALE);
        // lit a little more than the room, like a shop window
        s.item.submit(poseStack, collector, LightCoordsUtil.lightCoordsWithEmission(s.lightCoords, 12), OverlayTexture.NO_OVERLAY, 0);
        poseStack.popPose();
        if (!s.label) {
            return;
        }
        Font font = Minecraft.getInstance().font;
        poseStack.pushPose();
        poseStack.translate(0.5F, ITEM_Y + 0.72F, 0.5F);
        poseStack.rotate(camera.orientation);
        float k = 0.018F;
        poseStack.scale(k, -k, k);
        int light = LightCoordsUtil.FULL_BRIGHT;
        collector.submitText(poseStack, -font.width(s.price) / 2.0F, -10.0F, s.price.getVisualOrderText(), false, Font.DisplayMode.NORMAL, light, PRICE,
                0x90000000, 0);
        poseStack.scale(0.7F, 0.7F, 0.7F);
        collector.submitText(poseStack, -font.width(s.name) / 2.0F, 2.0F, s.name.getVisualOrderText(), false, Font.DisplayMode.NORMAL, light, NAME,
                0x70000000, 0);
        poseStack.popPose();
    }
}
