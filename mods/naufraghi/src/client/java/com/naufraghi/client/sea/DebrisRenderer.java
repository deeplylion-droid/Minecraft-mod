package com.naufraghi.client.sea;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.naufraghi.block.ModBlocks;
import com.naufraghi.entity.Debris;
import com.naufraghi.item.ModItems;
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
import net.minecraft.world.item.Items;

/** Debris on the water: the thing itself, big, lying on the surface and rocking with the waves. */
public class DebrisRenderer extends EntityRenderer<Debris, DebrisRenderer.State> {
    private final ItemModelResolver items;

    public static class State extends EntityRenderState {
        public final ItemStackRenderState item = new ItemStackRenderState();
        public Debris.Kind kind = Debris.Kind.LEAVES;
        public float yaw;
        public float time;
        public int seed;
    }

    public DebrisRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.items = context.getItemModelResolver();
        this.shadowRadius = 0.0F;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    public static ItemStack look(Debris.Kind k) {
        return switch (k) {
            case LEAVES -> new ItemStack(ModItems.PALM_FROND);
            case PLANKS -> new ItemStack(ModBlocks.PALM_PLANKS.asItem());
            case ROPE -> new ItemStack(ModItems.ROPE);
            case RAGS -> new ItemStack(ModItems.RAGS);
            case COCONUT -> new ItemStack(ModBlocks.COCONUT.asItem());
            case LOG -> new ItemStack(ModBlocks.PALM_LOG.asItem());
            case BARREL -> new ItemStack(Items.BARREL);
            case CRATE -> new ItemStack(Items.CHEST);
            case BOTTLE -> new ItemStack(ModItems.MESSAGE_BOTTLE);
        };
    }

    @Override
    public void extractRenderState(Debris d, State s, float partial) {
        super.extractRenderState(d, s, partial);
        s.kind = d.kind();
        s.yaw = d.getYRot();
        s.time = d.tickCount + partial;
        s.seed = d.getId();
        this.items.updateForNonLiving(s.item, look(s.kind), ItemDisplayContext.FIXED, d);
    }

    @Override
    public void submit(State s, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        poseStack.pushPose();
        float rock = Mth.sin(s.time * 0.07F + s.seed) * 6.0F;
        poseStack.rotateDegrees(Axis.YP, s.yaw + s.time * 0.15F);
        poseStack.rotateDegrees(Axis.ZP, rock);
        boolean block = s.kind == Debris.Kind.BARREL || s.kind == Debris.Kind.CRATE || s.kind == Debris.Kind.PLANKS || s.kind == Debris.Kind.LOG;
        if (block) {
            float sc = s.kind == Debris.Kind.PLANKS ? 0.7F : 0.9F;
            poseStack.translate(0.0F, s.kind == Debris.Kind.BARREL || s.kind == Debris.Kind.CRATE ? 0.18F : 0.05F, 0.0F);
            poseStack.scale(sc, s.kind == Debris.Kind.PLANKS ? 0.3F : sc, sc);
        } else {
            // flat things float lying down
            poseStack.translate(0.0F, 0.1F, 0.0F);
            poseStack.rotateDegrees(Axis.XP, 90.0F);
            poseStack.scale(1.2F, 1.2F, 1.2F);
        }
        s.item.submit(poseStack, collector, s.lightCoords, OverlayTexture.NO_OVERLAY, s.outlineColor);
        poseStack.popPose();
        super.submit(s, poseStack, collector, camera);
    }
}
