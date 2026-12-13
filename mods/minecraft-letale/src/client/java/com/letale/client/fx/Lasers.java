package com.letale.client.fx;

import com.letale.data.Aim;
import com.letale.data.ModData;
import com.letale.mob.SniperGoal;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Lines of light in the world: the red laser of a sniper skeleton on its target (it thickens and
 * flickers just before the shot, everybody sees it), and the white streak of every shot.
 */
public final class Lasers {
    private Lasers() {
    }

    private record Tracer(Vec3 from, Vec3 to, long start) {
    }

    private static final List<Tracer> TRACERS = new ArrayList<>();

    public static void tracer(Vec3 from, Vec3 to) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null) {
            TRACERS.add(new Tracer(from, to, mc.level.getGameTime()));
        }
    }

    public static void reset() {
        TRACERS.clear();
    }

    /** Where a sniper's laser starts: the muzzle of its rifle, in front of the right shoulder. */
    public static Vec3 muzzle(LivingEntity mob, float partial) {
        Vec3 eye = mob.getEyePosition(partial);
        float yaw = Mth.rotLerp(partial, mob.yHeadRotO, mob.yHeadRot) * Mth.DEG_TO_RAD;
        float pitch = Mth.lerp(partial, mob.xRotO, mob.getXRot()) * Mth.DEG_TO_RAD;
        Vec3 look = new Vec3(-Mth.sin(yaw) * Mth.cos(pitch), -Mth.sin(pitch), Mth.cos(yaw) * Mth.cos(pitch));
        Vec3 right = new Vec3(-Mth.cos(yaw), 0.0, -Mth.sin(yaw));
        return eye.add(look.scale(0.95)).add(right.scale(0.18)).add(0.0, -0.22, 0.0);
    }

    public static void submit(LevelRenderContext context) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null) {
            return;
        }
        float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        Vec3 cam = context.levelState().cameraRenderState.pos;
        long now = level.getGameTime();
        PoseStack ps = context.poseStack();
        List<float[]> quads = new ArrayList<>();
        for (Entity e : level.entitiesForRendering()) {
            Aim aim = e.getAttached(ModData.AIM);
            if (aim == null || !(e instanceof LivingEntity mob)) {
                continue;
            }
            Entity target = level.getEntity(aim.target());
            if (target == null) {
                continue;
            }
            float k = Mth.clamp((now - aim.since() + partial) / SniperGoal.AIM_TICKS, 0.0F, 1.0F);
            Vec3 from = muzzle(mob, partial);
            Vec3 to = target.getPosition(partial).add(0.0, target.getBbHeight() * 0.62, 0.0);
            // the dot wanders a little, steadier as the shot comes
            float wobble = (1.0F - k) * 0.25F;
            float t = (now + partial) * 0.3F;
            to = to.add(Mth.sin(t * 1.3F) * wobble, Mth.cos(t * 1.7F) * wobble * 0.6F, Mth.sin(t * 0.9F + 1.0F) * wobble);
            float flicker = k > 0.8F ? 0.6F + 0.4F * Mth.sin((now + partial) * 3.0F) : 1.0F;
            float width = Mth.lerp(k, 0.018F, 0.045F);
            int alpha = (int) (Mth.lerp(k, 110.0F, 230.0F) * flicker);
            ribbon(quads, from, to, cam, width, alpha, 255, 30, 20);
            // the dot where it points
            ribbon(quads, to.add(0, -0.06, 0), to.add(0, 0.06, 0), cam, 0.12F, alpha, 255, 60, 40);
        }
        for (Iterator<Tracer> it = TRACERS.iterator(); it.hasNext(); ) {
            Tracer tr = it.next();
            float age = now - tr.start + partial;
            if (age > 5.0F) {
                it.remove();
                continue;
            }
            float a = 1.0F - age / 5.0F;
            ribbon(quads, tr.from, tr.to, cam, 0.06F * a + 0.02F, (int) (230 * a), 255, 240, 200);
        }
        if (quads.isEmpty()) {
            return;
        }
        context.submitNodeCollector().submitCustomGeometry(ps, RenderTypes.lightning(), (pose, buffer) -> {
            for (float[] q : quads) {
                emit(pose, buffer, q);
            }
        });
    }

    /** A flat strip from {@code a} to {@code b} turned towards the camera; positions relative to the camera. */
    private static void ribbon(List<float[]> out, Vec3 a, Vec3 b, Vec3 cam, float width, int alpha, int r, int g, int bl) {
        Vec3 d = b.subtract(a);
        if (d.lengthSqr() < 1.0E-6) {
            return;
        }
        Vec3 mid = a.add(b).scale(0.5);
        Vec3 side = d.cross(cam.subtract(mid));
        if (side.lengthSqr() < 1.0E-8) {
            side = d.cross(new Vec3(0, 1, 0));
            if (side.lengthSqr() < 1.0E-8) {
                side = new Vec3(1, 0, 0);
            }
        }
        side = side.normalize().scale(width / 2.0);
        Vec3 ra = a.subtract(cam);
        Vec3 rb = b.subtract(cam);
        out.add(new float[]{
                (float) (ra.x - side.x), (float) (ra.y - side.y), (float) (ra.z - side.z),
                (float) (ra.x + side.x), (float) (ra.y + side.y), (float) (ra.z + side.z),
                (float) (rb.x + side.x), (float) (rb.y + side.y), (float) (rb.z + side.z),
                (float) (rb.x - side.x), (float) (rb.y - side.y), (float) (rb.z - side.z),
                alpha, r, g, bl});
    }

    private static void emit(PoseStack.Pose pose, VertexConsumer buffer, float[] q) {
        int color = ((int) q[12] << 24) | ((int) q[13] << 16) | ((int) q[14] << 8) | (int) q[15];
        for (int i = 0; i < 4; i++) {
            buffer.addVertex(pose, q[i * 3], q[i * 3 + 1], q[i * 3 + 2]).setColor(color);
        }
        // and the back, so it shows from both sides
        for (int i = 3; i >= 0; i--) {
            buffer.addVertex(pose, q[i * 3], q[i * 3 + 1], q[i * 3 + 2]).setColor(color);
        }
    }
}
