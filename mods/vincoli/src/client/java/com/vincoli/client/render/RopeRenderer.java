package com.vincoli.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.vincoli.Vincoli;
import com.vincoli.client.ClientGame;
import java.util.List;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/** The rope between two waists: it hangs when they are near, lies on the ground when it is long, is straight when it is tight. */
public final class RopeRenderer {
    private RopeRenderer() {
    }

    private static final RenderType TYPE = RenderTypes.entityCutout(Vincoli.id("textures/entity/corda.png"));
    private static final int PARTS = 22;
    private static final float WIDTH = 0.11F;

    public static void submit(LevelRenderContext context) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        List<ClientGame.Tie> ties = ClientGame.ties();
        if (level == null || ties.isEmpty()) {
            return;
        }
        float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        Vec3 camera = context.levelState().cameraRenderState.pos;
        PoseStack ps = context.poseStack();
        for (ClientGame.Tie t : ties) {
            Vec3 a = end(t.a(), t.b(), partial);
            Vec3 b = end(t.b(), t.a(), partial);
            if (a.distanceToSqr(camera) > 96.0 * 96.0 && b.distanceToSqr(camera) > 96.0 * 96.0) {
                continue;
            }
            Vec3[] pts = shape(level, a, b, ClientGame.rope());
            int[] light = new int[pts.length];
            for (int i = 0; i < pts.length; i++) {
                light[i] = LightCoordsUtil.getLightCoords(level, BlockPos.containing(pts[i].x, pts[i].y + 0.15, pts[i].z));
            }
            context.submitNodeCollector().submitCustomGeometry(ps, TYPE, (pose, buffer) -> strip(pose, buffer, pts, light, camera));
        }
    }

    /** The waist; but who looks at his own rope going up holds it at his side, or it would pass right in front of his eyes. */
    private static Vec3 end(Player p, Player other, float partial) {
        Vec3 waist = waist(p, partial);
        Minecraft mc = Minecraft.getInstance();
        if (p != mc.player || !mc.options.getCameraType().isFirstPerson()) {
            return waist;
        }
        Vec3 to = waist(other, partial).subtract(waist);
        double k = Mth.clamp((to.y / Math.max(0.01, to.length()) - 0.3) / 0.4, 0.0, 1.0);
        if (k <= 0.0) {
            return waist;
        }
        float yaw = p.getViewYRot(partial) * Mth.DEG_TO_RAD;
        float s = p.getScale();
        double ahead = 0.42 * s;
        double right = 0.4 * s;
        Vec3 hand = p.getEyePosition(partial).add(-Mth.sin(yaw) * ahead - Mth.cos(yaw) * right, -0.7 * s, Mth.cos(yaw) * ahead - Mth.sin(yaw) * right);
        return waist.lerp(hand, k);
    }

    private static Vec3 waist(Player p, float partial) {
        float s = p.getScale();
        float yaw = Mth.rotLerp(partial, p.yBodyRotO, p.yBodyRot) * Mth.DEG_TO_RAD;
        double ahead = 0.16 * s;
        return p.getPosition(partial).add(-Mth.sin(yaw) * ahead, 0.86 * s * (p.isCrouching() ? 0.85 : 1.0), Mth.cos(yaw) * ahead);
    }

    /** Hanging like a rope of that length would, and never under the ground. */
    private static Vec3[] shape(ClientLevel level, Vec3 a, Vec3 b, double length) {
        double d = a.distanceTo(b);
        double spare = Math.max(0.0, length * length - d * d);
        double sag = Math.min(3.5, 0.42 * Math.sqrt(spare));
        Vec3[] pts = new Vec3[PARTS + 1];
        for (int i = 0; i <= PARTS; i++) {
            double k = i / (double) PARTS;
            Vec3 line = a.lerp(b, k);
            Vec3 p = line.add(0.0, -sag * 4.0 * k * (1.0 - k), 0.0);
            // the slack that lies on the ground goes this way and that
            double floor = floor(level, p.x, line.y, p.y - 0.1, p.z);
            if (p.y < floor + 0.05) {
                double loose = Math.min(1.0, (floor + 0.05 - p.y) * 0.8) * Math.min(1.0, sag);
                Vec3 along = b.subtract(a);
                double l = Math.max(0.3, along.horizontalDistance());
                double side = Math.sin(k * 17.0) * 0.3 * loose;
                p = new Vec3(p.x - along.z / l * side, floor + 0.05, p.z + along.x / l * side);
            }
            pts[i] = i == 0 || i == PARTS ? p : outside(level, p);
        }
        return pts;
    }

    /** Around the corner of a ledge and not through it: a point inside a block comes out by the nearest free side. */
    private static Vec3 outside(ClientLevel level, Vec3 p) {
        BlockPos at = BlockPos.containing(p);
        if (!solid(level, at)) {
            return p;
        }
        Vec3 best = p;
        double least = Double.MAX_VALUE;
        for (Direction dir : Direction.values()) {
            if (solid(level, at.relative(dir))) {
                continue;
            }
            double in = switch (dir) {
                case UP -> at.getY() + 1 - p.y;
                case DOWN -> p.y - at.getY();
                case EAST -> at.getX() + 1 - p.x;
                case WEST -> p.x - at.getX();
                case SOUTH -> at.getZ() + 1 - p.z;
                case NORTH -> p.z - at.getZ();
            };
            if (in < least) {
                least = in;
                best = p.add(new Vec3(dir.getStepX(), dir.getStepY(), dir.getStepZ()).scale(in + 0.05));
            }
        }
        return best;
    }

    private static boolean solid(ClientLevel level, BlockPos at) {
        return level.getBlockState(at).isCollisionShapeFullBlock(level, at);
    }

    /** The top of the first thing under {@code from}, down to {@code to}. */
    private static double floor(ClientLevel level, double x, double from, double to, double z) {
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int y = Mth.floor(from); y >= Mth.floor(to) - 1; y--) {
            at.set(Mth.floor(x), y, Mth.floor(z));
            VoxelShape s = level.getBlockState(at).getCollisionShape(level, at);
            if (!s.isEmpty()) {
                double top = y + s.max(Direction.Axis.Y);
                if (top <= from + 0.2) {
                    return top;
                }
            }
        }
        return -1.0E6;
    }

    private static void strip(PoseStack.Pose pose, VertexConsumer buffer, Vec3[] pts, int[] light, Vec3 camera) {
        float v = 0.0F;
        for (int i = 0; i + 1 < pts.length; i++) {
            Vec3 p0 = pts[i];
            Vec3 p1 = pts[i + 1];
            Vec3 dir = p1.subtract(p0);
            double len = dir.length();
            if (len < 1.0E-5) {
                continue;
            }
            Vec3 s0 = side(pts, i, camera);
            Vec3 s1 = side(pts, i + 1, camera);
            float v1 = v + (float) (len / (WIDTH * 4.0F));
            Vec3 a = p0.subtract(camera);
            Vec3 b = p1.subtract(camera);
            vertex(buffer, pose, a.subtract(s0), 0.0F, v, light[i]);
            vertex(buffer, pose, b.subtract(s1), 0.0F, v1, light[i + 1]);
            vertex(buffer, pose, b.add(s1), 1.0F, v1, light[i + 1]);
            vertex(buffer, pose, a.add(s0), 1.0F, v, light[i]);
            v = v1;
        }
    }

    private static Vec3 side(Vec3[] pts, int i, Vec3 camera) {
        Vec3 dir = pts[Math.min(i + 1, pts.length - 1)].subtract(pts[Math.max(0, i - 1)]);
        Vec3 s = dir.cross(camera.subtract(pts[i]));
        double l = s.length();
        if (l < 1.0E-6) {
            s = dir.cross(new Vec3(0.0, 1.0, 0.0));
            l = Math.max(1.0E-6, s.length());
        }
        return s.scale(WIDTH * 0.5 / l);
    }

    private static void vertex(VertexConsumer buffer, PoseStack.Pose pose, Vec3 p, float u, float v, int light) {
        // the normal straight up: the same light all along, whichever way it is seen from
        buffer.addVertex(pose, (float) p.x, (float) p.y, (float) p.z).setColor(0xFFFFFFFF).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
                .setNormal(pose, 0.0F, 1.0F, 0.0F);
    }
}
