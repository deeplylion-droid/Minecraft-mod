package com.ondate.client.abyss;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.ondate.Ondate;
import com.ondate.abyss.Abyss;
import com.ondate.abyss.AbyssPhase;
import com.ondate.net.Net;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The state of the house in the world: the cracks on the blocks (on their real shape: a pane too), a mark over each one that
 * is seen through the walls and says how long it has, the sea that pours in from the holes; and on the surface the edges of
 * the space where the house may be built.
 */
final class HullView {
    private HullView() {
    }

    private static final RenderType[] CRACK = {crack(1), crack(2), crack(3)};
    private static final RenderType JET = RenderTypes.beaconBeam(Ondate.id("textures/misc/getto.png"), true);
    private static final RenderType GLOW = RenderTypes.beaconBeam(Ondate.id("textures/misc/alone.png"), true);
    private static final RenderType LINE = RenderTypes.beaconBeam(Ondate.id("textures/misc/bianco.png"), true);
    private static final RenderType MARK = RenderTypes.textSeeThrough(Ondate.id("textures/gui/abisso/crepa.png"));
    private static final RenderType LEAK = RenderTypes.textSeeThrough(Ondate.id("textures/gui/abisso/falla.png"));
    private static final RenderType BAR = RenderTypes.textSeeThrough(Ondate.id("textures/misc/bianco.png"));

    private static RenderType crack(int i) {
        return RenderTypes.beaconBeam(Ondate.id("textures/misc/crepa_" + i + ".png"), true);
    }

    static void submit(LevelRenderContext context) {
        Minecraft mc = Minecraft.getInstance();
        Net.AbyssState s = AbyssClient.state();
        AbyssPhase phase = AbyssClient.phase();
        if (s == null || mc.level == null || !phase.running()) {
            return;
        }
        float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        float time = mc.level.getGameTime() % 72000L + partial;
        Vec3 cam = context.levelState().cameraRenderState.pos;
        PoseStack ps = context.poseStack();
        if ((phase == AbyssPhase.BUILD || phase == AbyssPhase.SIREN) && s.here()) {
            area(context, ps, s, cam, time, phase == AbyssPhase.SIREN);
            return;
        }
        if (!phase.under() || !AbyssClient.inSea()) {
            return;
        }
        if (!AbyssClient.CRACKS.isEmpty()) {
            cracks(context, ps, mc, cam, partial, time);
        }
        if (!AbyssClient.HOLES.isEmpty()) {
            jets(context, ps, mc, cam, time);
        }
    }

    // ------------------------------------------------------------------ cracks

    private record Broken(BlockPos pos, AbyssClient.Crack crack, List<AABB> boxes) {
    }

    private static void cracks(LevelRenderContext context, PoseStack ps, Minecraft mc, Vec3 cam, float partial, float time) {
        List<Broken> all = new ArrayList<>();
        for (Map.Entry<BlockPos, AbyssClient.Crack> e : AbyssClient.CRACKS.entrySet()) {
            BlockPos pos = e.getKey();
            if (cam.distanceToSqr(Vec3.atCenterOf(pos)) > 64.0 * 64.0) {
                continue;
            }
            BlockState state = mc.level.getBlockState(pos);
            VoxelShape shape = state.getShape(mc.level, pos);
            if (!shape.isEmpty()) {
                all.add(new Broken(pos, e.getValue(), shape.toAabbs()));
            }
        }
        for (int stage = 1; stage <= 3; stage++) {
            int st = stage;
            if (all.stream().noneMatch(b -> Abyss.stage(b.crack.progress) == st)) {
                continue;
            }
            context.submitNodeCollector().submitCustomGeometry(ps, CRACK[stage - 1], (pose, buffer) -> {
                for (Broken b : all) {
                    if (Abyss.stage(b.crack.progress) != st) {
                        continue;
                    }
                    float p = Mth.lerp(partial, b.crack.shownO, b.crack.shown);
                    float flash = Mth.clamp(1.0F - b.crack.shock / 8.0F, 0.0F, 1.0F);
                    // about to give way: it glares red
                    float red = p > 0.67F ? 0.5F + 0.5F * Mth.sin(time * (p > 0.85F ? 0.9F : 0.45F)) : 0.0F;
                    float al = Math.min(1.0F, 0.82F + 0.18F * flash);
                    int turn = (int) (Scenery.hash(b.pos.getX() * 31 + b.pos.getY(), b.pos.getZ()) * 4.0F);
                    for (AABB box : b.boxes) {
                        faces(buffer, pose, cam, b.pos, box, turn, 1.0F, Mth.lerp(red, 1.0F, 0.45F), Mth.lerp(red, 1.0F, 0.40F), al);
                    }
                }
            });
        }
        // the mark of each one, through the walls: the nearer it is to give way the redder and the bigger
        float crowd = crowd(all.size() + AbyssClient.HOLES.size());
        context.submitNodeCollector().order(2).submitCustomGeometry(ps, MARK, (pose, buffer) -> {
            for (Broken b : all) {
                float p = Mth.lerp(partial, b.crack.shownO, b.crack.shown);
                Vec3 at = mark(cam, Vec3.atCenterOf(b.pos));
                float far = (float) at.distanceTo(cam);
                float half = (0.10F + 0.026F * far) * crowd * (1.0F + 0.35F * Math.max(0.0F, p - 0.5F));
                if (p > 0.67F) {
                    half *= 1.0F + 0.10F * Mth.sin(time * 0.6F);
                }
                float al = near(far);
                Scenery.billboard(buffer, pose, cam, at.x, at.y + half * 0.35, at.z, half, 1.0F, Mth.lerp(p, 1.0F, 0.55F), Mth.lerp(p, 1.0F, 0.5F), al);
            }
        });
        context.submitNodeCollector().order(3).submitCustomGeometry(ps, BAR, (pose, buffer) -> {
            for (Broken b : all) {
                float p = Mth.lerp(partial, b.crack.shownO, b.crack.shown);
                Vec3 at = mark(cam, Vec3.atCenterOf(b.pos));
                float far = (float) at.distanceTo(cam);
                float half = (0.10F + 0.026F * far) * crowd;
                float al = near(far);
                bar(buffer, pose, cam, at.add(0.0, -half * 1.0, 0.0), half, half * 0.16F, 1.0F, 0.04F, 0.07F, 0.12F, 0.75F * al);
                bar(buffer, pose, cam, at.add(0.0, -half * 1.0, 0.0), half * 0.92F, half * 0.09F, 1.0F - Mth.clamp(p, 0.0F, 1.0F), Mth.lerp(p, 0.45F, 1.0F),
                        Mth.lerp(p, 1.0F, 0.25F), Mth.lerp(p, 0.75F, 0.15F), al);
            }
        });
    }

    /** How big the marks are: smaller when there are many. */
    private static float crowd(int marks) {
        return Mth.clamp(1.0F - (marks - 8) * 0.022F, 0.55F, 1.0F);
    }

    /** The mark is drawn a little nearer than the block, so it is never behind the face it is about. */
    private static Vec3 mark(Vec3 cam, Vec3 at) {
        Vec3 to = at.subtract(cam);
        double far = to.length();
        return far < 1.2 ? at : cam.add(to.scale((far - 0.75) / far));
    }

    /** Close to the eyes a mark would cover the block one is repairing. */
    private static float near(float far) {
        return Mth.clamp((far - 0.7F) / 1.6F, 0.25F, 1.0F);
    }

    private static void bar(VertexConsumer buffer, PoseStack.Pose pose, Vec3 cam, Vec3 at, float half, float high, float full, float r, float g, float b, float al) {
        Vec3 to = at.subtract(cam);
        Vec3 look = to.normalize();
        Vec3 right = Math.abs(look.y) > 0.999 ? new Vec3(1.0, 0.0, 0.0) : look.cross(new Vec3(0.0, 1.0, 0.0)).normalize();
        Vec3 up = right.cross(look).scale(high);
        Vec3 l = right.scale(-half);
        Vec3 e = right.scale(-half + 2.0 * half * full);
        Scenery.both(buffer, pose, to.x + l.x + up.x, to.y + l.y + up.y, to.z + l.z + up.z, to.x + e.x + up.x, to.y + e.y + up.y, to.z + e.z + up.z,
                to.x + e.x - up.x, to.y + e.y - up.y, to.z + e.z - up.z, to.x + l.x - up.x, to.y + l.y - up.y, to.z + l.z - up.z, r, g, b, al, 0.0F, 1.0F);
    }

    /** Every face of a box of the block, just off it, with the picture laid over the whole block (so on a pane it is cut, not squeezed). */
    private static void faces(VertexConsumer v, PoseStack.Pose pose, Vec3 cam, BlockPos pos, AABB box, int turn, float r, float g, float b, float al) {
        double e = 0.004;
        double ox = pos.getX() - cam.x;
        double oy = pos.getY() - cam.y;
        double oz = pos.getZ() - cam.z;
        double x0 = box.minX - e;
        double y0 = box.minY - e;
        double z0 = box.minZ - e;
        double x1 = box.maxX + e;
        double y1 = box.maxY + e;
        double z1 = box.maxZ + e;
        // a side of a pane, two pixels wide, gets nothing: the crack is on its big faces
        boolean wideX = x1 - x0 > 0.3;
        boolean wideY = y1 - y0 > 0.3;
        boolean wideZ = z1 - z0 > 0.3;
        if (wideX && wideY) {
            face(v, pose, ox, oy, oz, x0, y1, z0, x1, y1, z0, x1, y0, z0, x0, y0, z0, Direction.Axis.Z, turn, r, g, b, al);
            face(v, pose, ox, oy, oz, x0, y1, z1, x1, y1, z1, x1, y0, z1, x0, y0, z1, Direction.Axis.Z, turn, r, g, b, al);
        }
        if (wideZ && wideY) {
            face(v, pose, ox, oy, oz, x0, y1, z0, x0, y1, z1, x0, y0, z1, x0, y0, z0, Direction.Axis.X, turn, r, g, b, al);
            face(v, pose, ox, oy, oz, x1, y1, z0, x1, y1, z1, x1, y0, z1, x1, y0, z0, Direction.Axis.X, turn, r, g, b, al);
        }
        if (wideX && wideZ) {
            face(v, pose, ox, oy, oz, x0, y1, z0, x1, y1, z0, x1, y1, z1, x0, y1, z1, Direction.Axis.Y, turn, r, g, b, al);
            face(v, pose, ox, oy, oz, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, Direction.Axis.Y, turn, r, g, b, al);
        }
    }

    private static void face(VertexConsumer v, PoseStack.Pose pose, double ox, double oy, double oz, double ax, double ay, double az, double bx, double by, double bz, double cx, double cy, double cz,
                             double dx, double dy, double dz, Direction.Axis axis, int turn, float r, float g, float b, float al) {
        double[][] c = {{ax, ay, az}, {bx, by, bz}, {cx, cy, cz}, {dx, dy, dz}};
        float[] us = new float[4];
        float[] vs = new float[4];
        for (int i = 0; i < 4; i++) {
            double p = axis == Direction.Axis.X ? c[i][2] : c[i][0];
            double q = axis == Direction.Axis.Y ? c[i][2] : 1.0 - c[i][1];
            float u = (float) Mth.clamp(p, 0.0, 1.0);
            float w = (float) Mth.clamp(q, 0.0, 1.0);
            // a quarter of a turn more or less, so two cracks side by side are not the same
            us[i] = turn == 0 ? u : turn == 1 ? w : turn == 2 ? 1.0F - u : 1.0F - w;
            vs[i] = turn == 0 ? w : turn == 1 ? 1.0F - u : turn == 2 ? 1.0F - w : u;
        }
        for (int i = 0; i < 4; i++) {
            Scenery.vertex(v, pose, ox + c[i][0], oy + c[i][1], oz + c[i][2], r, g, b, al, us[i], vs[i]);
        }
        for (int i = 3; i >= 0; i--) {
            Scenery.vertex(v, pose, ox + c[i][0], oy + c[i][1], oz + c[i][2], r, g, b, al, us[i], vs[i]);
        }
    }

    // ------------------------------------------------------------------ the sea that comes in

    private static void jets(LevelRenderContext context, PoseStack ps, Minecraft mc, Vec3 cam, float time) {
        long now = mc.level.getGameTime();
        context.submitNodeCollector().submitCustomGeometry(ps, JET, (pose, buffer) -> {
            int n = 0;
            for (AbyssClient.Hole h : AbyssClient.HOLES) {
                Vec3 at = Vec3.atCenterOf(h.pos());
                if (cam.distanceToSqr(at) > 48.0 * 48.0 || n++ > 40) {
                    continue;
                }
                float open = Mth.clamp((now - h.since()) / 8.0F, 0.0F, 1.0F);
                // the water in the room is already over the hole: no more a jet, just a stir
                boolean under = mc.level.getFluidState(h.pos().relative(h.into())).getAmount() >= 7;
                jet(buffer, pose, cam, at, h.into(), time, under ? open * 0.45F : open, under ? 0.22F : 1.0F, Scenery.hash(h.pos().getX() + h.pos().getY() * 17, h.pos().getZ()));
            }
        });
        // seen through the walls: this is the first thing to close
        context.submitNodeCollector().order(2).submitCustomGeometry(ps, LEAK, (pose, buffer) -> {
            // with half the house open the marks would be all one sees
            float crowd = crowd(AbyssClient.HOLES.size());
            for (AbyssClient.Hole h : AbyssClient.HOLES) {
                Vec3 at = mark(cam, Vec3.atCenterOf(h.pos()));
                float far = (float) at.distanceTo(cam);
                float half = (0.11F + 0.026F * far) * crowd * (1.0F + 0.12F * Mth.sin(time * 0.5F));
                Scenery.billboard(buffer, pose, cam, at.x, at.y, at.z, half, 1.0F, 1.0F, 1.0F, near(far));
            }
        });
    }

    /** Two crossed sheets of water, out of the hole and bent down by their weight. */
    private static void jet(VertexConsumer buffer, PoseStack.Pose pose, Vec3 cam, Vec3 at, Direction into, float time, float open, float thick, float seed) {
        Vec3 dir = new Vec3(into.getStepX(), into.getStepY(), into.getStepZ());
        Vec3 side = into.getAxis().isVertical() ? new Vec3(1.0, 0.0, 0.0) : new Vec3(-dir.z, 0.0, dir.x);
        Vec3 up = side.cross(dir);
        int parts = 7;
        double reach = into == Direction.DOWN ? 3.4 : into == Direction.UP ? 1.5 : 2.6;
        reach *= open;
        float run = time * 0.16F + seed * 7.0F;
        Vec3 start = at.subtract(dir.scale(0.45));
        for (int sheet = 0; sheet < 2; sheet++) {
            Vec3 wide = sheet == 0 ? side : up;
            Vec3 last = start;
            float w0 = 0.42F;
            float a0 = 0.95F * thick;
            for (int i = 1; i <= parts; i++) {
                float t = i / (float) parts;
                double drop = into.getAxis().isVertical() ? into == Direction.UP ? -0.0 : 0.0 : 1.7 * t * t * open;
                Vec3 p = start.add(dir.scale(reach * t)).add(0.0, -drop, 0.0);
                float w1 = 0.42F + 0.34F * t + 0.03F * Mth.sin(time * 0.7F + i);
                float a1 = 0.95F * thick * (1.0F - t * t * t);
                float v0 = (i - 1) / (float) parts * 1.4F - run;
                float v1 = i / (float) parts * 1.4F - run;
                strip(buffer, pose, cam, last, p, wide, w0, w1, a0, a1, v0, v1);
                last = p;
                w0 = w1;
                a0 = a1;
            }
        }
    }

    private static void strip(VertexConsumer b, PoseStack.Pose pose, Vec3 cam, Vec3 p, Vec3 q, Vec3 wide, float w0, float w1, float a0, float a1, float v0, float v1) {
        double px = p.x - cam.x;
        double py = p.y - cam.y;
        double pz = p.z - cam.z;
        double qx = q.x - cam.x;
        double qy = q.y - cam.y;
        double qz = q.z - cam.z;
        float r = 0.88F;
        float g = 0.97F;
        float bl = 1.0F;
        Scenery.vertex(b, pose, px - wide.x * w0, py - wide.y * w0, pz - wide.z * w0, r, g, bl, a0, 0.0F, v0);
        Scenery.vertex(b, pose, px + wide.x * w0, py + wide.y * w0, pz + wide.z * w0, r, g, bl, a0, 1.0F, v0);
        Scenery.vertex(b, pose, qx + wide.x * w1, qy + wide.y * w1, qz + wide.z * w1, r, g, bl, a1, 1.0F, v1);
        Scenery.vertex(b, pose, qx - wide.x * w1, qy - wide.y * w1, qz - wide.z * w1, r, g, bl, a1, 0.0F, v1);
        Scenery.vertex(b, pose, qx - wide.x * w1, qy - wide.y * w1, qz - wide.z * w1, r, g, bl, a1, 0.0F, v1);
        Scenery.vertex(b, pose, qx + wide.x * w1, qy + wide.y * w1, qz + wide.z * w1, r, g, bl, a1, 1.0F, v1);
        Scenery.vertex(b, pose, px + wide.x * w0, py + wide.y * w0, pz + wide.z * w0, r, g, bl, a0, 1.0F, v0);
        Scenery.vertex(b, pose, px - wide.x * w0, py - wide.y * w0, pz - wide.z * w0, r, g, bl, a0, 0.0F, v0);
    }

    // ------------------------------------------------------------------ the space for the house

    /** Twelve edges of light and four faint walls: what is inside goes down with the house. */
    private static void area(LevelRenderContext context, PoseStack ps, Net.AbyssState s, Vec3 cam, float time, boolean alarm) {
        double x0 = s.origin().getX();
        double y0 = s.origin().getY() + 1.0;
        double z0 = s.origin().getZ();
        double x1 = x0 + s.width();
        double y1 = s.origin().getY() + s.height() + 1.0;
        double z1 = z0 + s.width();
        if (cam.distanceToSqr((x0 + x1) * 0.5, y0, (z0 + z1) * 0.5) > 160.0 * 160.0) {
            return;
        }
        float r = alarm ? 1.0F : 0.35F;
        float g = alarm ? 0.30F : 0.92F;
        float b = alarm ? 0.22F : 1.0F;
        float pulse = alarm ? 0.6F + 0.4F * Mth.sin(time * 0.45F) : 0.85F + 0.15F * Mth.sin(time * 0.08F);
        context.submitNodeCollector().submitCustomGeometry(ps, LINE, (pose, buffer) -> {
            double[][] c = {{x0, z0}, {x1, z0}, {x1, z1}, {x0, z1}};
            for (int i = 0; i < 4; i++) {
                double[] p = c[i];
                double[] q = c[(i + 1) % 4];
                // a wall that fades upwards, with a line of light that climbs it
                double sweep = y0 + (time * 0.05 % 1.0) * (y1 - y0);
                sheet(buffer, pose, cam, p[0], p[1], q[0], q[1], y0, y1, r, g, b, 0.13F * pulse, 0.02F);
                sheet(buffer, pose, cam, p[0], p[1], q[0], q[1], sweep - 0.5, sweep, r, g, b, 0.0F, 0.16F * pulse);
                edge(buffer, pose, cam, new Vec3(p[0], y0 + 0.02, p[1]), new Vec3(q[0], y0 + 0.02, q[1]), r, g, b, 0.95F * pulse);
                edge(buffer, pose, cam, new Vec3(p[0], y1, p[1]), new Vec3(q[0], y1, q[1]), r, g, b, 0.80F * pulse);
                edge(buffer, pose, cam, new Vec3(p[0], y0, p[1]), new Vec3(p[0], y1, p[1]), r, g, b, 0.85F * pulse);
            }
        });
        context.submitNodeCollector().submitCustomGeometry(ps, GLOW, (pose, buffer) -> {
            for (int i = 0; i < 8; i++) {
                double x = (i & 1) == 0 ? x0 : x1;
                double z = (i & 2) == 0 ? z0 : z1;
                double y = (i & 4) == 0 ? y0 : y1;
                Scenery.billboard(buffer, pose, cam, x, y, z, 0.42F, r, g, b, 0.7F * pulse);
            }
        });
    }

    private static void sheet(VertexConsumer b, PoseStack.Pose pose, Vec3 cam, double ax, double az, double bx, double bz, double low, double high, float r, float g, float bl, float a0, float a1) {
        for (int k = 0; k < 2; k++) {
            boolean back = k == 1;
            double px = back ? bx : ax;
            double pz = back ? bz : az;
            double qx = back ? ax : bx;
            double qz = back ? az : bz;
            Scenery.vertex(b, pose, px - cam.x, high - cam.y, pz - cam.z, r, g, bl, a1, 0.0F, 0.0F);
            Scenery.vertex(b, pose, px - cam.x, low - cam.y, pz - cam.z, r, g, bl, a0, 0.0F, 1.0F);
            Scenery.vertex(b, pose, qx - cam.x, low - cam.y, qz - cam.z, r, g, bl, a0, 1.0F, 1.0F);
            Scenery.vertex(b, pose, qx - cam.x, high - cam.y, qz - cam.z, r, g, bl, a1, 1.0F, 0.0F);
        }
    }

    /** A line of light turned to the camera, wider from far away so it does not vanish. */
    private static void edge(VertexConsumer buffer, PoseStack.Pose pose, Vec3 cam, Vec3 p, Vec3 q, float r, float g, float b, float al) {
        Vec3 mid = p.add(q).scale(0.5).subtract(cam);
        Vec3 along = q.subtract(p).normalize();
        Vec3 wide = along.cross(mid);
        wide = wide.lengthSqr() < 1.0E-8 ? new Vec3(0.0, 1.0, 0.0) : wide.normalize();
        double w = 0.030 + 0.0011 * mid.length();
        Vec3 o = wide.scale(w);
        Vec3 a = p.subtract(cam);
        Vec3 c = q.subtract(cam);
        Scenery.both(buffer, pose, a.x + o.x, a.y + o.y, a.z + o.z, c.x + o.x, c.y + o.y, c.z + o.z, c.x - o.x, c.y - o.y, c.z - o.z, a.x - o.x, a.y - o.y, a.z - o.z, r, g, b, al, 0.0F, 1.0F);
    }
}
