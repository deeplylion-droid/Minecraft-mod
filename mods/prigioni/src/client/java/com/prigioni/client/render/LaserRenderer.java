package com.prigioni.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.prigioni.Prigioni;
import com.prigioni.block.LaserEmitterBlockEntity;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The laser barrier: three red beams from a post to its partner (the server burns whoever crosses between y+0.1 and
 * y+0.9 of the post), with a soft halo, flickering a little and running along.
 */
public class LaserRenderer implements BlockEntityRenderer<LaserEmitterBlockEntity, LaserRenderer.State> {
    public static final Identifier BEAM = Prigioni.id("textures/entity/beam.png");
    /** The heights of the three beams in the post's block. */
    public static final float[] HEIGHTS = {0.22F, 0.5F, 0.78F};
    public static final float CORE = 0.05F;
    public static final float HALO = 0.22F;

    public static class State extends BlockEntityRenderState {
        public @Nullable Vec3 to;
        public @Nullable Vec3 cam;
        public float time;
    }

    public LaserRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(LaserEmitterBlockEntity be, State s, float partial, Vec3 camera, ModelFeatureRenderer.@Nullable CrumblingOverlay breaking) {
        BlockEntityRenderer.super.extractRenderState(be, s, partial, camera, breaking);
        BlockPos p = be.partner();
        BlockPos here = be.getBlockPos();
        s.to = p == null ? null : new Vec3(p.getX() - here.getX(), p.getY() - here.getY(), p.getZ() - here.getZ());
        s.cam = camera.subtract(here.getX(), here.getY(), here.getZ());
        long time = be.getLevel() != null ? be.getLevel().getGameTime() : 0L;
        s.time = (time % 24000L) + partial;
    }

    @Override
    public boolean shouldRenderOffScreen() {
        return true;
    }

    @Override
    public int getViewDistance() {
        return 96;
    }

    @Override
    public void submit(State s, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        if (s.to == null || s.cam == null) {
            return;
        }
        Vec3 dir = s.to.normalize();
        // the beams leave from the lens, on the side of the post that faces the partner
        Vec3 start = new Vec3(0.5, 0.0, 0.5).add(dir.scale(0.2));
        Vec3 end = s.to.add(0.5, 0.0, 0.5).subtract(dir.scale(0.2));
        for (int i = 0; i < HEIGHTS.length; i++) {
            float flicker = 0.85F + 0.15F * Mth.sin(s.time * 1.7F + i * 2.1F) * Mth.sin(s.time * 0.37F + i);
            Vec3 a = start.add(0.0, HEIGHTS[i], 0.0);
            Vec3 b = end.add(0.0, HEIGHTS[i], 0.0);
            int halo = rgb(0.55F * flicker, 0.02F, 0.02F);
            int core = rgb(1.0F, 0.25F * flicker, 0.2F * flicker);
            Beams.ribbon(poseStack, collector, BEAM, a, b, s.cam, HALO * flicker, halo, s.time * 0.05F);
            Beams.ribbon(poseStack, collector, BEAM, a, b, s.cam, CORE, core, s.time * 0.12F);
        }
    }

    private static int rgb(float r, float g, float b) {
        return (Mth.clamp((int) (r * 255), 0, 255) << 16) | (Mth.clamp((int) (g * 255), 0, 255) << 8) | Mth.clamp((int) (b * 255), 0, 255);
    }
}
