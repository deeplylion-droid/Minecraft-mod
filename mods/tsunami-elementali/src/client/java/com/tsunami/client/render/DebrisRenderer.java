package com.tsunami.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.tsunami.entity.Debris;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.FallingBlockRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.RenderShape;

/** A block torn away by the wave: it tumbles slowly while the element carries it. */
public class DebrisRenderer extends EntityRenderer<Debris, DebrisRenderer.State> {
    public static class State extends FallingBlockRenderState {
        public float spinX;
        public float spinZ;
    }

    public DebrisRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.0F;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(Debris e, State s, float partial) {
        super.extractRenderState(e, s, partial);
        BlockPos pos = BlockPos.containing(e.getX(), e.getBoundingBox().maxY, e.getZ());
        s.movingBlockRenderState.randomSeedPos = BlockPos.ZERO;
        s.movingBlockRenderState.blockPos = pos;
        s.movingBlockRenderState.blockState = e.state();
        if (e.level() instanceof ClientLevel level) {
            s.movingBlockRenderState.biome = level.getBiome(pos);
            s.movingBlockRenderState.cardinalLighting = level.cardinalLighting();
            s.movingBlockRenderState.lightEngine = level.getLightEngine();
        }
        float t = e.tickCount + partial;
        int seed = e.getId() * 31;
        s.spinX = t * (2.0F + (seed % 5)) + seed;
        s.spinZ = t * (1.5F + (seed % 3)) + seed * 0.7F;
    }

    @Override
    public void submit(State s, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        if (s.movingBlockRenderState.blockState.getRenderShape() != RenderShape.MODEL) {
            return;
        }
        poseStack.pushPose();
        poseStack.translate(0.0F, 0.5F, 0.0F);
        poseStack.rotateDegrees(Axis.XP, s.spinX);
        poseStack.rotateDegrees(Axis.ZP, s.spinZ);
        poseStack.translate(-0.5F, -0.5F, -0.5F);
        collector.submitMovingBlock(poseStack, s.movingBlockRenderState, s.outlineColor);
        poseStack.popPose();
        super.submit(s, poseStack, collector, camera);
    }
}
