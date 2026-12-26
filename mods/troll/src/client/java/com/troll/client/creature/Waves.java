package com.troll.client.creature;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.troll.net.Net;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** The creature's wave: a ring of water that runs outwards, curling at the top, with foam and bubbles. */
public final class Waves {
    private Waves() {
    }

    /** As on the server. */
    private static final float SPEED = 0.9F;
    private static final int PARTS = 48;

    private record One(Vec3 at, float radius, long since) {
    }

    private static final List<One> ALL = new ArrayList<>();

    public static void start(Net.Wave w) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null) {
            ALL.add(new One(new Vec3(w.x(), w.y(), w.z()), w.radius(), mc.level.getGameTime()));
        }
    }

    public static void reset() {
        ALL.clear();
    }

    public static void tick(Minecraft mc) {
        ClientLevel level = mc.level;
        if (level == null) {
            ALL.clear();
            return;
        }
        ALL.removeIf(w -> (level.getGameTime() - w.since) * SPEED > w.radius + 3.0F || level.getGameTime() < w.since);
        for (One w : ALL) {
            float front = (level.getGameTime() - w.since) * SPEED;
            for (int i = 0; i < 22; i++) {
                float a = level.getRandom().nextFloat() * Mth.TWO_PI;
                double x = w.at.x + Mth.cos(a) * front;
                double z = w.at.z + Mth.sin(a) * front;
                double y = w.at.y + (level.getRandom().nextFloat() - 0.4) * 2.0;
                if (mc.gameRenderer.mainCamera().position().distanceToSqr(x, y, z) < 2.5) {
                    // never right in front of the eyes
                    continue;
                }
                boolean wet = level.getFluidState(BlockPos.containing(x, y, z)).is(FluidTags.WATER);
                level.addParticle(wet ? ParticleTypes.BUBBLE : ParticleTypes.SPLASH, x, y, z, Mth.cos(a) * 0.35, 0.1, Mth.sin(a) * 0.35);
                if (wet && i % 6 == 0) {
                    level.addParticle(ParticleTypes.CLOUD, x, y + 0.6, z, Mth.cos(a) * 0.1, 0.02, Mth.sin(a) * 0.1);
                }
            }
        }
    }

    public static void submit(LevelRenderContext context) {
        Minecraft mc = Minecraft.getInstance();
        if (ALL.isEmpty() || mc.level == null) {
            return;
        }
        Vec3 cam = context.levelState().cameraRenderState.pos;
        float now = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        List<One> list = List.copyOf(ALL);
        long time = mc.level.getGameTime();
        context.submitNodeCollector().submitCustomGeometry(context.poseStack(), RenderTypes.debugQuads(), (pose, buffer) -> {
            for (One w : list) {
                float front = (time - w.since + now) * SPEED;
                float k = Mth.clamp(front / w.radius, 0.0F, 1.0F);
                float alpha = Mth.clamp((1.0F - k) * 2.6F, 0.0F, 1.0F) * Mth.clamp(front, 0.0F, 1.0F);
                float tall = 1.3F + 2.4F * Mth.sin(Math.min(1.0F, k * 1.15F) * Mth.PI);
                ring(pose, buffer, w.at.subtract(cam), front, tall, alpha);
            }
        });
    }

    /** Three bands: the slope, the wall, the curl that falls forward; white where it breaks. */
    private static void ring(PoseStack.Pose pose, VertexConsumer buffer, Vec3 c, float r, float tall, float alpha) {
        float[][] profile = {{-3.2F, -0.9F, 0.0F, 0}, {-1.1F, -0.1F, 0.6F, 0}, {-0.1F, 0.75F, 0.8F, 1}, {0.45F, 1.0F, 1.0F, 2}, {0.95F, 0.72F, 0.95F, 2}, {0.8F, 0.35F, 0.1F, 2}};
        for (int i = 0; i < PARTS; i++) {
            float a0 = Mth.TWO_PI * i / PARTS;
            float a1 = Mth.TWO_PI * (i + 1) / PARTS;
            for (int j = 0; j < profile.length - 1; j++) {
                float[] p = profile[j];
                float[] q = profile[j + 1];
                float rp = Math.max(0.0F, r + p[0]);
                float rq = Math.max(0.0F, r + q[0]);
                int cp = colour(p, alpha);
                int cq = colour(q, alpha);
                put(pose, buffer, c, a0, rp, p[1] * tall, cp);
                put(pose, buffer, c, a1, rp, p[1] * tall, cp);
                put(pose, buffer, c, a1, rq, q[1] * tall, cq);
                put(pose, buffer, c, a0, rq, q[1] * tall, cq);
            }
        }
    }

    private static int colour(float[] p, float alpha) {
        int rgb = p[3] >= 2.0F ? 0xF4FEFF : p[3] >= 1.0F ? 0x9BE8FA : 0x4FAEE8;
        return (int) (Mth.clamp(p[2] * alpha, 0.0F, 1.0F) * 255.0F) << 24 | rgb;
    }

    private static void put(PoseStack.Pose pose, VertexConsumer buffer, Vec3 c, float a, float r, float y, int colour) {
        buffer.addVertex(pose, (float) c.x + Mth.cos(a) * r, (float) c.y + y, (float) c.z + Mth.sin(a) * r).setColor(colour);
    }
}
