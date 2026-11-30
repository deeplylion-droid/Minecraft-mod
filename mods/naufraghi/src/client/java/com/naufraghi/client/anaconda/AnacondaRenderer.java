package com.naufraghi.client.anaconda;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.naufraghi.Naufraghi;
import com.naufraghi.client.render.BbModel;
import com.naufraghi.entity.Anaconda;
import com.naufraghi.entity.BodyTrail;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The anaconda: the head is a Blockbench model (jaws, tongue, glowing eyes), the body is a chain of
 * boxes laid along the path the head has taken, thick in the middle, a thin tail, alternately a little
 * bigger and smaller (like scale rings, and so overlapping boxes never share a face). Where the prey
 * is, the body swells; when the prey fights inside, the lump shakes.
 */
public class AnacondaRenderer extends EntityRenderer<Anaconda, AnacondaRenderer.State> {
    public static final Identifier HEAD = Naufraghi.id("textures/entity/anaconda_head.png");
    public static final Identifier GLOW = Naufraghi.id("textures/entity/anaconda_head_glow.png");
    public static final Identifier BODY = Naufraghi.id("textures/entity/anaconda_body.png");
    public static final int SEGMENTS = 36;
    /** Each box reaches this far into its neighbours (blocks), so bends never open gaps. */
    private static final double OVERLAP = 0.05;
    /**
     * In the water the body lies this much lower (blocks): only the top of the back breaks the surface,
     * while the head keeps its eyes just above it.
     */
    private static final double WATER_SINK = 0.36;

    public static class State extends EntityRenderState {
        public float yaw;
        public float pitch;
        public int mode;
        public float age;
        public float tongue;
        public float time;
        public float roll;
        public boolean hurt;
        public int prey;
        /** Per segment: tail end x y z, head end x y z (relative to the entity), radius. */
        public final float[] seg = new float[SEGMENTS * 7];
        /** Light at each segment (a long body crosses shadows; the head may be in a block). */
        public final int[] light = new int[SEGMENTS];
    }

    private final AnacondaHeadModel head;

    public AnacondaRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.head = new AnacondaHeadModel(BbModel.load(context.getResourceManager(), Naufraghi.id("geometry/anaconda_head.bbmodel")));
        this.shadowRadius = 0.6F;
        this.shadowStrength = 0.4F;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    protected AABB getBoundingBoxForCulling(Anaconda e, float partialTicks) {
        return e.getBoundingBox().inflate(Anaconda.LENGTH + 1.0, 3.0, Anaconda.LENGTH + 1.0);
    }

    @Override
    public void extractRenderState(Anaconda e, State s, float partial) {
        super.extractRenderState(e, s, partial);
        s.yaw = Mth.rotLerp(partial, e.yRotO, e.getYRot());
        s.pitch = Mth.lerp(partial, e.xRotO, e.getXRot());
        s.mode = e.mode();
        s.age = e.modeAge(partial);
        s.tongue = Mth.lerp(partial, e.tongueO, e.tongue);
        s.time = e.tickCount + partial;
        s.hurt = e.hurtTime > 0 || e.deathTime > 0;
        s.roll = e.deathTime > 0 ? Math.min(1.0F, (e.deathTime + partial) / 18.0F) : 0.0F;
        s.prey = e.preySize();
        Vec3 origin = e.getPosition(partial);
        double bulge = s.prey > 0 ? e.bulgeAt(partial) : -10.0;
        double amp = Anaconda.bulgeFactor(s.prey);
        float struggle = Math.max(0.0F, 1.0F - (e.tickCount + partial - e.struggleAt) / 10.0F);
        double step = Anaconda.LENGTH / SEGMENTS;
        net.minecraft.world.level.Level lv = e.level();
        // how far each joint between two boxes sinks (water or not, smoothed so the shore has no step)
        double[] wet = new double[SEGMENTS + 1];
        for (int k = 0; k <= SEGMENTS; k++) {
            Vec3 p = e.trail.at(origin, k * step);
            wet[k] = lv.getFluidState(net.minecraft.core.BlockPos.containing(p.x, p.y + 0.1, p.z)).is(net.minecraft.tags.FluidTags.WATER) ? WATER_SINK : 0.0;
        }
        double[] sink = new double[SEGMENTS + 1];
        for (int k = 0; k <= SEGMENTS; k++) {
            sink[k] = (wet[Math.max(0, k - 1)] + 2.0 * wet[k] + wet[Math.min(SEGMENTS, k + 1)]) / 4.0;
        }
        for (int i = 0; i < SEGMENTS; i++) {
            double s0 = Math.max(0.0, i * step - OVERLAP);
            double s1 = (i + 1) * step + OVERLAP;
            double mid = (i + 0.5) * step;
            double r = BodyTrail.radius(mid, Anaconda.LENGTH) * (i % 2 == 0 ? 1.0 : 1.045);
            if (amp > 0.0) {
                double g = Math.exp(-Math.pow((mid - bulge) / 0.9, 2));
                r *= 1.0 + amp * g * (1.0 + 0.12 * struggle * Mth.sin(s.time * 2.7F + i));
            }
            // breathing, very slow
            r *= 1.0 + 0.015 * Mth.sin(s.time * 0.08F - i * 0.3F);
            Vec3 head = e.trail.at(origin, s0);
            Vec3 tail = e.trail.at(origin, s1);
            int o = i * 7;
            float lift = (float) r;
            s.seg[o] = (float) (tail.x - origin.x);
            s.seg[o + 1] = (float) (tail.y - origin.y - sink[i + 1]) + lift;
            s.seg[o + 2] = (float) (tail.z - origin.z);
            s.seg[o + 3] = (float) (head.x - origin.x);
            s.seg[o + 4] = (float) (head.y - origin.y - sink[i]) + lift;
            s.seg[o + 5] = (float) (head.z - origin.z);
            s.seg[o + 6] = (float) r;
            net.minecraft.core.BlockPos bp = net.minecraft.core.BlockPos.containing((head.x + tail.x) / 2, (head.y + tail.y) / 2 + r, (head.z + tail.z) / 2);
            int block = Math.max(lv.getBrightness(net.minecraft.world.level.LightLayer.BLOCK, bp), lv.getBrightness(net.minecraft.world.level.LightLayer.BLOCK, bp.above()));
            int sky = Math.max(lv.getBrightness(net.minecraft.world.level.LightLayer.SKY, bp), lv.getBrightness(net.minecraft.world.level.LightLayer.SKY, bp.above()));
            s.light[i] = net.minecraft.util.LightCoordsUtil.pack(block, sky);
        }
    }

    @Override
    public void submit(State s, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        int light = s.lightCoords;
        int overlay = OverlayTexture.pack(OverlayTexture.u(0.0F), OverlayTexture.v(s.hurt));
        collector.submitCustomGeometry(poseStack, RenderTypes.entityCutoutCull(BODY), (pose, buffer) -> {
            for (int i = SEGMENTS - 1; i >= 0; i--) {
                segment(pose, buffer, s, i, s.light[i], overlay);
            }
        });
        // the head, on the neck
        poseStack.pushPose();
        poseStack.translate(0.0F, (float) Anaconda.AXIS, 0.0F);
        poseStack.rotateDegrees(Axis.YP, 180.0F - s.yaw);
        poseStack.rotateDegrees(Axis.XP, -s.pitch);
        if (s.roll > 0.0F) {
            poseStack.rotateDegrees(Axis.ZP, 180.0F * smooth(s.roll));
        }
        poseStack.translate(0.0F, (float) -Anaconda.AXIS, 0.0F);
        poseStack.scale(-1.0F, -1.0F, 1.0F);
        poseStack.translate(0.0F, -1.501F, 0.0F);
        collector.submitModel(this.head, s, poseStack, RenderTypes.entityCutoutCull(HEAD), light, overlay, -1, null, s.outlineColor);
        collector.submitModel(this.head, s, poseStack, RenderTypes.eyes(GLOW), light, OverlayTexture.NO_OVERLAY, -1, null, s.outlineColor);
        poseStack.popPose();
        super.submit(s, poseStack, collector, camera);
    }

    private static float smooth(float t) {
        t = Mth.clamp(t, 0.0F, 1.0F);
        return t * t * (3.0F - 2.0F * t);
    }

    /** One box of the body, from its tail end A to its head end B. */
    private static void segment(PoseStack.Pose pose, VertexConsumer buffer, State s, int i, int light, int overlay) {
        int o = i * 7;
        float ax = s.seg[o], ay = s.seg[o + 1], az = s.seg[o + 2];
        float bx = s.seg[o + 3], by = s.seg[o + 4], bz = s.seg[o + 5];
        float r = s.seg[o + 6];
        float h = r * 0.86F;
        float dx = bx - ax, dy = by - ay, dz = bz - az;
        float len = Mth.sqrt(dx * dx + dy * dy + dz * dz);
        if (len < 1.0E-4F) {
            return;
        }
        dx /= len;
        dy /= len;
        dz /= len;
        // right = d x up; if the body goes straight up, any right will do
        float sx = -dz, sy = 0.0F, sz = dx;
        float sl = Mth.sqrt(sx * sx + sz * sz);
        if (sl < 1.0E-3F) {
            sx = 1.0F;
            sz = 0.0F;
            sl = 1.0F;
        }
        sx /= sl;
        sz /= sl;
        // up = right x d
        float ux = sy * dz - sz * dy, uy = sz * dx - sx * dz, uz = sx * dy - sy * dx;
        if (s.roll > 0.0F) {
            // dead: rolls belly up
            float a = Mth.PI * smooth(s.roll);
            float c = Mth.cos(a), n = Mth.sin(a);
            float rx = sx * c + ux * n, ry = sy * c + uy * n, rz = sz * c + uz * n;
            float vx = ux * c - sx * n, vy = uy * c - sy * n, vz = uz * c - sz * n;
            sx = rx;
            sy = ry;
            sz = rz;
            ux = vx;
            uy = vy;
            uz = vz;
        }
        // the eight corners: A/B, right/left (p/m), up/down (p/m)
        float[] app = {ax + sx * r + ux * h, ay + sy * r + uy * h, az + sz * r + uz * h};
        float[] apm = {ax + sx * r - ux * h, ay + sy * r - uy * h, az + sz * r - uz * h};
        float[] amp = {ax - sx * r + ux * h, ay - sy * r + uy * h, az - sz * r + uz * h};
        float[] amm = {ax - sx * r - ux * h, ay - sy * r - uy * h, az - sz * r - uz * h};
        float[] bpp = {bx + sx * r + ux * h, by + sy * r + uy * h, bz + sz * r + uz * h};
        float[] bpm = {bx + sx * r - ux * h, by + sy * r - uy * h, bz + sz * r - uz * h};
        float[] bmp = {bx - sx * r + ux * h, by - sy * r + uy * h, bz - sz * r + uz * h};
        float[] bmm = {bx - sx * r - ux * h, by - sy * r - uy * h, bz - sz * r - uz * h};
        // each tile of the atlas covers two segments along the body (so the spots keep their shape)
        int v = (i / 2) % 4;
        int half = 1 - i % 2;
        float t = 1.0F / 64.0F;
        float u0 = v * 16.0F * t;
        float u1 = u0 + 16.0F * t;
        float la = (half * 8.0F + 8.0F) * t;
        float lb = half * 8.0F * t;
        // back (tile rows 0-16, the length along v)
        quad(pose, buffer, amp, app, bpp, bmp, u0, la, u1, la, u1, lb, u0, lb, ux, uy, uz, light, overlay);
        // belly (rows 32-48)
        quad(pose, buffer, apm, amm, bmm, bpm, u0, 32.0F * t + la, u1, 32.0F * t + la, u1, 32.0F * t + lb, u0, 32.0F * t + lb, -ux, -uy, -uz,
                light, overlay);
        // sides (rows 16-32, the length along u)
        float sa = u0 + (8.0F - half * 8.0F) * t;
        float sb = sa + 8.0F * t;
        quad(pose, buffer, apm, bpm, bpp, app, sa, 32.0F * t, sb, 32.0F * t, sb, 16.0F * t, sa, 16.0F * t, sx, sy, sz, light, overlay);
        quad(pose, buffer, amp, bmp, bmm, amm, sa, 16.0F * t, sb, 16.0F * t, sb, 32.0F * t, sa, 32.0F * t, -sx, -sy, -sz, light, overlay);
        if (i == SEGMENTS - 1) {
            // the tip of the tail
            quad(pose, buffer, amp, amm, apm, app, 0.0F, 48.0F / 64.0F, 0.0F, 64.0F / 64.0F, 0.25F, 64.0F / 64.0F, 0.25F, 48.0F / 64.0F,
                    -dx, -dy, -dz, light, overlay);
        }
    }

    private static void quad(PoseStack.Pose pose, VertexConsumer buffer, float[] a, float[] b, float[] c, float[] d,
                             float ua, float va, float ub, float vb, float uc, float vc, float ud, float vd,
                             float nx, float ny, float nz, int light, int overlay) {
        vertex(pose, buffer, a, ua, va, nx, ny, nz, light, overlay);
        vertex(pose, buffer, b, ub, vb, nx, ny, nz, light, overlay);
        vertex(pose, buffer, c, uc, vc, nx, ny, nz, light, overlay);
        vertex(pose, buffer, d, ud, vd, nx, ny, nz, light, overlay);
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, float[] p, float u, float v, float nx, float ny, float nz, int light,
                               int overlay) {
        buffer.addVertex(pose, p[0], p[1], p[2]).setColor(-1).setUv(u, v).setOverlay(overlay).setLight(light).setNormal(pose, nx, ny, nz);
    }
}
