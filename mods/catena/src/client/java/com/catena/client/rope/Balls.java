package com.catena.client.rope;

import com.catena.client.render.ShackleLayer;
import com.catena.data.ModData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.HashMap;
import java.util.Map;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/** The iron balls: each follows an ankle on a short chain, rolling on the ground (every client moves its own copy). */
public final class Balls {
    private Balls() {
    }

    /** Set by the layer that loads the models. */
    public static @Nullable ModelPart model;
    /** Blocks between the ankle and the ball before it is dragged. */
    private static final double LEASH = 1.05;
    private static final double RADIUS = 0.3125;
    /** The ring above the centre of the ball, and how much it leans (degrees). */
    private static final double RING = 0.406;
    private static final float LEAN = 24.0F;

    private static final class Ball {
        double x, y, z, xo, yo, zo, vy;
        float roll, rollO;
        long seen;
        ChainRope rope = new ChainRope(1.2);
        double ux = 1.0, uy, uz;
    }

    private record Spot(Vec3 pos, long frame) {
    }

    private static final Map<Integer, Ball> BALLS = new HashMap<>();
    private static final Map<Integer, Spot> ANKLES = new HashMap<>();
    private static long frame;

    public static void reset() {
        BALLS.clear();
        ANKLES.clear();
    }

    public static void ankle(int entity, Vec3 pos) {
        ANKLES.put(entity, new Spot(pos, frame));
    }

    public static void tick(Minecraft mc) {
        ClientLevel level = mc.level;
        if (level == null) {
            return;
        }
        long now = level.getGameTime();
        for (Player p : level.players()) {
            if (!ModData.state(p).ball() || !p.isAlive()) {
                continue;
            }
            Ball b = BALLS.computeIfAbsent(p.getId(), k -> new Ball());
            Vec3 at = p.position();
            if (b.seen == 0L || at.distanceToSqr(b.x, b.y, b.z) > 36.0) {
                Vec3 back = Vec3.directionFromRotation(0.0F, p.yBodyRot).scale(-0.8);
                b.x = b.xo = at.x + back.x;
                b.y = b.yo = at.y + 1.2;
                b.z = b.zo = at.z + back.z;
                b.vy = 0.0;
            }
            b.seen = now;
            b.xo = b.x;
            b.yo = b.y;
            b.zo = b.z;
            b.rollO = b.roll;
            double dx = at.x - b.x;
            double dz = at.z - b.z;
            double d = Math.sqrt(dx * dx + dz * dz);
            if (d > LEASH) {
                double k = (d - LEASH) / d;
                b.x += dx * k;
                b.z += dz * k;
                b.roll += (float) ((d - LEASH) / RADIUS * Mth.RAD_TO_DEG);
            }
            b.vy -= 0.08;
            b.y += b.vy;
            double floor = floor(level, b.x, Math.max(b.yo, at.y) + 0.7, b.z);
            if (b.y <= floor) {
                b.y = floor;
                b.vy = 0.0;
            }
            if (at.y - b.y > LEASH + 0.5) {
                // he hangs or climbs: the ball hangs from the foot
                b.y = at.y - LEASH - 0.5;
                b.vy = 0.0;
            }
        }
        BALLS.values().removeIf(b -> b.seen < now - 2);
    }

    private static double floor(ClientLevel level, double x, double y, double z) {
        int bx = Mth.floor(x);
        int bz = Mth.floor(z);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int by = Mth.floor(y); by > Mth.floor(y) - 6; by--) {
            pos.set(bx, by, bz);
            BlockState s = level.getBlockState(pos);
            VoxelShape shape = s.getCollisionShape(level, pos);
            if (!shape.isEmpty()) {
                double top = by + shape.max(Direction.Axis.Y, x - bx, z - bz);
                if (top <= y && !Double.isInfinite(top)) {
                    return top;
                }
            }
        }
        return y - 6.0;
    }

    public static void submit(LevelRenderContext context) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        frame++;
        if (level == null || model == null || BALLS.isEmpty()) {
            return;
        }
        float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        Vec3 cam = context.levelState().cameraRenderState.pos;
        PoseStack ps = context.poseStack();
        long now = level.getGameTime();
        for (Map.Entry<Integer, Ball> e : BALLS.entrySet()) {
            if (!(level.getEntity(e.getKey()) instanceof Player p)) {
                continue;
            }
            Ball b = e.getValue();
            double x = Mth.lerp(partial, b.xo, b.x);
            double y = Mth.lerp(partial, b.yo, b.y);
            double z = Mth.lerp(partial, b.zo, b.z);
            int light = LightCoordsUtil.getLightCoords(level, BlockPos.containing(x, y + 0.4, z));
            float roll = Mth.lerp(partial, b.rollO, b.roll);
            // the short chain from the foot to the ring on the ball
            Spot s = ANKLES.get(e.getKey());
            Vec3 foot = s != null && s.frame >= frame - 2 ? s.pos
                    : p.getPosition(partial).add(Vec3.directionFromRotation(0.0F, p.yBodyRot).scale(-0.2)).add(0.0, 0.18, 0.0);
            Vec3 toFoot = foot.subtract(x, y + RADIUS, z);
            Vec3 flat = new Vec3(toFoot.x, 0.0, toFoot.z);
            flat = flat.lengthSqr() < 1.0E-6 ? new Vec3(0.0, 0.0, 1.0) : flat.normalize();
            // it wobbles as it is dragged: the ring on top leans towards the foot, the writing is on the two sides
            float lean = LEAN + Mth.sin(roll * Mth.DEG_TO_RAD) * 14.0F;
            ps.pushPose();
            ps.translate(x - cam.x, y - cam.y + RADIUS, z - cam.z);
            ps.rotateDegrees(Axis.YP, (float) (Mth.atan2(-flat.z, flat.x) * Mth.RAD_TO_DEG));
            ps.rotateDegrees(Axis.ZP, -lean);
            ps.scale(-1.0F, -1.0F, 1.0F);
            context.submitNodeCollector().submitModelPart(model, ps, ShackleLayer.BALL, light, OverlayTexture.NO_OVERLAY, null);
            ps.popPose();
            Vec3 ring = new Vec3(x, y + RADIUS, z).add(flat.scale(RING * Mth.sin(lean * Mth.DEG_TO_RAD))).add(0.0, RING * Mth.cos(lean * Mth.DEG_TO_RAD), 0.0);
            b.rope.update(level, now + (double) partial, now, foot.x, foot.y, foot.z, ring.x, ring.y, ring.z);
            chain(context, b, cam, light);
        }
    }

    private static void chain(LevelRenderContext context, Ball b, Vec3 cam, int light) {
        double total = b.rope.measure();
        float scale = 0.72F;
        double pitch = ChainMesh.PITCH * scale;
        int n = (int) (total / pitch);
        float[] c = new float[n * 9];
        double[] p = new double[3];
        double[] q = new double[3];
        double ux = b.ux, uy = b.uy, uz = b.uz;
        for (int i = 0; i < n; i++) {
            double s = (i + 0.5) * pitch;
            b.rope.at(Math.max(0.0, s - pitch * 0.5), p);
            b.rope.at(Math.min(total, s + pitch * 0.5), q);
            Vec3 t = new Vec3(q[0] - p[0], q[1] - p[1], q[2] - p[2]);
            t = t.lengthSqr() < 1.0E-9 ? new Vec3(0.0, 1.0, 0.0) : t.normalize();
            Vec3 u = new Vec3(ux, uy, uz);
            u = u.subtract(t.scale(u.dot(t)));
            u = u.lengthSqr() < 0.01 ? t.cross(new Vec3(0.3, 0.2, 0.9)).normalize() : u.normalize();
            ux = u.x;
            uy = u.y;
            uz = u.z;
            Vec3 w = t.cross(u);
            Vec3 side = (i & 1) == 0 ? u.add(w).normalize() : u.subtract(w).normalize();
            int k = i * 9;
            c[k] = (float) ((p[0] + q[0]) * 0.5 - cam.x);
            c[k + 1] = (float) ((p[1] + q[1]) * 0.5 - cam.y);
            c[k + 2] = (float) ((p[2] + q[2]) * 0.5 - cam.z);
            c[k + 3] = (float) t.x;
            c[k + 4] = (float) t.y;
            c[k + 5] = (float) t.z;
            c[k + 6] = (float) side.x;
            c[k + 7] = (float) side.y;
            c[k + 8] = (float) side.z;
        }
        PoseStack ps = context.poseStack();
        ps.pushPose();
        context.submitNodeCollector().submitCustomGeometry(ps, ChainMesh.TYPE, (pose, buffer) -> {
            for (int i = 0; i < n; i++) {
                int k = i * 9;
                ChainMesh.small(buffer, pose, c, k, scale, (int) (ChainMesh.hash(i, 3) * 3.99F), light);
            }
        });
        ps.popPose();
    }
}
