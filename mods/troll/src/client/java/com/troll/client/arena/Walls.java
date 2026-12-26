package com.troll.client.arena;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.troll.Troll;
import com.troll.arena.ArenaData;
import com.troll.net.Net;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * The edges of the one-chunk arena: four walls of light from the bottom of the world to the sky (brighter near you,
 * with a slow wave that climbs them), four pillars at the corners, a glowing line where they touch the ground. They
 * replace Minecraft's striped border.
 */
public final class Walls {
    private Walls() {
    }

    private static final RenderType WALL = RenderTypes.beaconBeam(Troll.id("textures/misc/arena_bordo.png"), true);
    private static final RenderType PILLAR = RenderTypes.beaconBeam(Troll.id("textures/misc/arena_luce.png"), true);
    private static final RenderType GROUND = RenderTypes.beaconBeam(Troll.id("textures/misc/arena_terra.png"), true);
    /** The walls stand this much outside the last blocks: the water's own side does not flicker with them. */
    private static final float OUT = 0.03F;
    private static final int S = ArenaData.SIZE;
    private static final int COL = 2;
    private static final int ROW = 4;

    /** Ground heights along the four sides, near the camera's height (NaN = none). */
    private static final float[][] GROUND_AT = new float[4][S];
    private static int refreshIn;

    /** The walls come up in this many ticks, faster and faster (the sound slams at 1.5 seconds). */
    private static final int CLOSING = 30;
    private static long closedAt = -1000L;
    /** While they come up: the height of their top edge, very bright. */
    private static float top = Float.MAX_VALUE;
    private static float flash;

    static void changed() {
        refreshIn = 0;
    }

    static void closing(long now) {
        closedAt = now;
    }

    public static void tick(Minecraft mc) {
        Net.Arena a = ArenaClient.here();
        if (a == null || mc.level == null || --refreshIn > 0) {
            return;
        }
        refreshIn = 10;
        double camY = mc.gameRenderer.mainCamera().position().y;
        for (int side = 0; side < 4; side++) {
            for (int i = 0; i < S; i++) {
                int x = a.minX() + switch (side) {
                    case 0, 1 -> i;
                    case 2 -> 0;
                    default -> S - 1;
                };
                int z = a.minZ() + switch (side) {
                    case 0 -> 0;
                    case 1 -> S - 1;
                    default -> i;
                };
                GROUND_AT[side][i] = ground(mc.level, x, z, camY);
            }
        }
    }

    /** The first floor under the camera's height (a little above it, on a slope), or NaN. */
    private static float ground(ClientLevel level, int x, int z, double camY) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(x, Mth.floor(camY) + 10, z);
        boolean open = false;
        for (int i = 0; i < 40; i++) {
            BlockState s = level.getBlockState(p);
            boolean solid = !s.getCollisionShape(level, p).isEmpty();
            if (solid && open) {
                return p.getY() + 1.0F;
            }
            open |= !solid;
            p.move(0, -1, 0);
        }
        return Float.NaN;
    }

    public static void submit(LevelRenderContext context) {
        Net.Arena a = ArenaClient.here();
        Minecraft mc = Minecraft.getInstance();
        if (a == null || mc.level == null) {
            return;
        }
        Vec3 cam = context.levelState().cameraRenderState.pos;
        double x0 = a.minX() - OUT;
        double z0 = a.minZ() - OUT;
        double x1 = a.minX() + S + OUT;
        double z1 = a.minZ() + S + OUT;
        // from very far there is nothing to see
        double away = Math.max(Math.max(x0 - cam.x, cam.x - x1), Math.max(z0 - cam.z, cam.z - z1));
        if (away > 220.0) {
            return;
        }
        float t = mc.level.getGameTime() % 24000 + mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        float near = away > 0.0 ? (float) Mth.clamp(1.0 - away / 220.0, 0.0, 1.0) : 1.0F;
        // far away the whole wall shows, close up only what is around you
        int up = (int) Mth.clamp(56.0 + Math.max(0.0, away), 56.0, 180.0);
        int low = Math.max(mc.level.getMinY(), Mth.floor((cam.y - up) / ROW) * ROW);
        int high = Math.min(mc.level.getMaxY() + 1, Mth.floor((cam.y + up) / ROW) * ROW);
        float since = mc.level.getGameTime() - closedAt + mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        if (since >= 0.0F && since < CLOSING) {
            float k = since / CLOSING;
            top = (float) (cam.y - 9.0 + 65.0 * k * k);
            flash = 0.0F;
        } else {
            top = Float.MAX_VALUE;
            flash = since >= CLOSING ? Mth.clamp(1.0F - (since - CLOSING) / 16.0F, 0.0F, 1.0F) : 0.0F;
        }
        PoseStack ps = context.poseStack();
        float r = (a.colour() >> 16 & 255) / 255.0F;
        float g = (a.colour() >> 8 & 255) / 255.0F;
        float b = (a.colour() & 255) / 255.0F;
        float outside = away > 0.0 ? 0.30F : 0.0F;
        context.submitNodeCollector().submitCustomGeometry(ps, WALL, (pose, buffer) -> {
            for (int side = 0; side < 4; side++) {
                for (int i = 0; i < S; i += COL) {
                    for (int y = low; y < high; y += ROW) {
                        double ax = side < 2 ? a.minX() + i : side == 2 ? x0 : x1;
                        double az = side < 2 ? side == 0 ? z0 : z1 : a.minZ() + i;
                        double bx = side < 2 ? ax + COL : ax;
                        double bz = side < 2 ? az : az + COL;
                        float u0 = i / 4.0F;
                        float u1 = (i + COL) / 4.0F;
                        float v0 = -y / 4.0F + t * 0.004F;
                        float v1 = -(y + ROW) / 4.0F + t * 0.004F;
                        float a00 = alpha(ax, y, az, cam, t, up, outside) * near;
                        float a10 = alpha(bx, y, bz, cam, t, up, outside) * near;
                        float a01 = alpha(ax, y + ROW, az, cam, t, up, outside) * near;
                        float a11 = alpha(bx, y + ROW, bz, cam, t, up, outside) * near;
                        if (a00 + a10 + a01 + a11 < 0.02F) {
                            continue;
                        }
                        vertex(buffer, pose, ax - cam.x, y - cam.y, az - cam.z, r, g, b, a00, u0, v0);
                        vertex(buffer, pose, bx - cam.x, y - cam.y, bz - cam.z, r, g, b, a10, u1, v0);
                        vertex(buffer, pose, bx - cam.x, y + ROW - cam.y, bz - cam.z, r, g, b, a11, u1, v1);
                        vertex(buffer, pose, ax - cam.x, y + ROW - cam.y, az - cam.z, r, g, b, a01, u0, v1);
                        // and its back
                        vertex(buffer, pose, ax - cam.x, y + ROW - cam.y, az - cam.z, r, g, b, a01, u0, v1);
                        vertex(buffer, pose, bx - cam.x, y + ROW - cam.y, bz - cam.z, r, g, b, a11, u1, v1);
                        vertex(buffer, pose, bx - cam.x, y - cam.y, bz - cam.z, r, g, b, a10, u1, v0);
                        vertex(buffer, pose, ax - cam.x, y - cam.y, az - cam.z, r, g, b, a00, u0, v0);
                    }
                }
            }
        });
        context.submitNodeCollector().submitCustomGeometry(ps, PILLAR, (pose, buffer) -> {
            for (int c = 0; c < 4; c++) {
                double cx = (c & 1) == 0 ? x0 : x1;
                double cz = (c & 2) == 0 ? z0 : z1;
                double dx = cam.x - cx;
                double dz = cam.z - cz;
                double d = Math.max(0.01, Math.sqrt(dx * dx + dz * dz));
                // turned towards the camera, wider from far away so it does not vanish
                float half = (float) (0.42 + d * 0.004);
                double sx = -dz / d * half;
                double sz = dx / d * half;
                float al = 0.85F * near * (float) Mth.clamp(d / 2.5, 0.15, 1.0);
                for (int y = low; y < high; y += 8) {
                    float v0 = -y / 8.0F + t * 0.01F;
                    float v1 = v0 - 1.0F;
                    float f0 = fade(y, cam.y, up) * al;
                    float f1 = fade(y + 8, cam.y, up) * al;
                    vertex(buffer, pose, cx - sx - cam.x, y - cam.y, cz - sz - cam.z, r, g, b, f0, 0.0F, v0);
                    vertex(buffer, pose, cx + sx - cam.x, y - cam.y, cz + sz - cam.z, r, g, b, f0, 1.0F, v0);
                    vertex(buffer, pose, cx + sx - cam.x, y + 8 - cam.y, cz + sz - cam.z, r, g, b, f1, 1.0F, v1);
                    vertex(buffer, pose, cx - sx - cam.x, y + 8 - cam.y, cz - sz - cam.z, r, g, b, f1, 0.0F, v1);
                    vertex(buffer, pose, cx - sx - cam.x, y + 8 - cam.y, cz - sz - cam.z, r, g, b, f1, 0.0F, v1);
                    vertex(buffer, pose, cx + sx - cam.x, y + 8 - cam.y, cz + sz - cam.z, r, g, b, f1, 1.0F, v1);
                    vertex(buffer, pose, cx + sx - cam.x, y - cam.y, cz + sz - cam.z, r, g, b, f0, 1.0F, v0);
                    vertex(buffer, pose, cx - sx - cam.x, y - cam.y, cz - sz - cam.z, r, g, b, f0, 0.0F, v0);
                }
            }
        });
        if (top != Float.MAX_VALUE) {
            // the line on the ground when they are up
            return;
        }
        float pulse = 0.75F + 0.25F * Mth.sin(t * 0.08F) + 0.4F * flash;
        context.submitNodeCollector().submitCustomGeometry(ps, GROUND, (pose, buffer) -> {
            for (int side = 0; side < 4; side++) {
                for (int i = 0; i < S; i++) {
                    float gy = GROUND_AT[side][i];
                    if (Float.isNaN(gy)) {
                        continue;
                    }
                    double ax = side < 2 ? a.minX() + i : side == 2 ? x0 : x1;
                    double az = side < 2 ? side == 0 ? z0 : z1 : a.minZ() + i;
                    double bx = side < 2 ? ax + 1 : ax;
                    double bz = side < 2 ? az : az + 1;
                    double ix = side == 2 ? 0.7 : side == 3 ? -0.7 : 0.0;
                    double iz = side == 0 ? 0.7 : side == 1 ? -0.7 : 0.0;
                    double y = gy + 0.02 - cam.y;
                    float al = Math.min(1.0F, 0.9F * pulse) * near;
                    // flat on the ground, fading inwards; and a low band standing on the wall
                    quad(buffer, pose, ax - cam.x, y, az - cam.z, bx - cam.x, y, bz - cam.z, bx + ix - cam.x, y, bz + iz - cam.z, ax + ix - cam.x, y, az + iz - cam.z, r, g, b, al);
                    quad(buffer, pose, ax - cam.x, y, az - cam.z, bx - cam.x, y, bz - cam.z, bx - cam.x, y + 0.6, bz - cam.z, ax - cam.x, y + 0.6, az - cam.z, r, g, b, al);
                }
            }
        });
    }

    /** Bright near the camera, faint elsewhere, with a wave of light that climbs. */
    private static float alpha(double x, double y, double z, Vec3 cam, float t, int up, float outside) {
        if (y > top) {
            return 0.0F;
        }
        double dx = x - cam.x;
        double dy = y - cam.y;
        double dz = z - cam.z;
        double d2 = dx * dx + dy * dy * 0.7 + dz * dz;
        float close = (float) Math.exp(-d2 / 42.0);
        float wave = Mth.sin((float) (y * 0.11 - t * 0.035));
        wave = wave > 0.0F ? (float) Math.pow(wave, 10.0) : 0.0F;
        float rim = top == Float.MAX_VALUE ? 0.55F * flash : 0.9F * (float) Math.exp(-(top - y) / 5.0);
        return Mth.clamp((0.13F + outside + 0.62F * close + 0.22F * wave + rim) * fade(y, cam.y, up), 0.0F, 0.95F);
    }

    private static float fade(double y, double camY, int up) {
        if (y > top) {
            return 0.0F;
        }
        return (float) Mth.clamp((up - Math.abs(y - camY)) / 22.0, 0.0, 1.0);
    }

    private static void quad(VertexConsumer buffer, PoseStack.Pose pose, double ax, double ay, double az, double bx, double by, double bz, double cx, double cy, double cz,
                             double dx, double dy, double dz, float r, float g, float b, float al) {
        vertex(buffer, pose, ax, ay, az, r, g, b, al, 0.0F, 0.0F);
        vertex(buffer, pose, bx, by, bz, r, g, b, al, 1.0F, 0.0F);
        vertex(buffer, pose, cx, cy, cz, r, g, b, al, 1.0F, 1.0F);
        vertex(buffer, pose, dx, dy, dz, r, g, b, al, 0.0F, 1.0F);
        vertex(buffer, pose, dx, dy, dz, r, g, b, al, 0.0F, 1.0F);
        vertex(buffer, pose, cx, cy, cz, r, g, b, al, 1.0F, 1.0F);
        vertex(buffer, pose, bx, by, bz, r, g, b, al, 1.0F, 0.0F);
        vertex(buffer, pose, ax, ay, az, r, g, b, al, 0.0F, 0.0F);
    }

    private static void vertex(VertexConsumer buffer, PoseStack.Pose pose, double x, double y, double z, float r, float g, float b, float al, float u, float v) {
        buffer.addVertex(pose, (float) x, (float) y, (float) z).setColor(r, g, b, al).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0.0F, 1.0F, 0.0F);
    }
}
