package com.ondate.client.abyss;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.ondate.Ondate;
import com.ondate.abyss.AbyssPhase;
import com.ondate.net.Net;
import java.util.List;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * What runs past the windows: the house does not move, the trench does. Two walls of rock (one on each side) that go up while
 * the house goes down, reef at the top, bare rock, black basalt; near the surface the light of the sea from below and the
 * rays of the sun; far away shapes that pass, and in the dark two eyes that look and shut.
 */
final class Scenery {
    private Scenery() {
    }

    private static final RenderType[] ROCK = {rock(1), rock(2), rock(3)};
    private static final RenderType SURFACE = RenderTypes.beaconBeam(Ondate.id("textures/misc/superficie.png"), true);
    private static final RenderType RAYS = RenderTypes.beaconBeam(Ondate.id("textures/misc/raggi.png"), true);
    private static final RenderType GLOW = RenderTypes.beaconBeam(Ondate.id("textures/misc/alone.png"), true);
    private static final RenderType[] SHAPES = {shape(1), shape(2), shape(3), shape(4)};
    private static final RenderType[] SNOW = {bit("neve_marina_0"), bit("neve_marina_1"), bit("neve_marina_2"), bit("neve_marina_3")};
    private static final RenderType[] PLANKTON = {bit("plancton_0"), bit("plancton_1"), bit("plancton_2")};
    private static final RenderType[] BUBBLES = {bit("bolla_0"), bit("bolla_1")};

    private static RenderType bit(String name) {
        return RenderTypes.beaconBeam(Ondate.id("textures/particle/" + name + ".png"), true);
    }

    private static RenderType rock(int i) {
        return RenderTypes.beaconBeam(Ondate.id("textures/misc/parete_" + i + ".png"), false);
    }

    private static RenderType shape(int i) {
        return RenderTypes.beaconBeam(Ondate.id("textures/misc/sagoma_" + i + ".png"), true);
    }

    /** From the edge of the platform to the rock, blocks (the monsters swim in between). */
    private static final float AWAY = 17.0F;
    /** A patch of rock, blocks: one block is 8 pixels, a texture is 16 blocks. */
    private static final int STEP = 4;
    private static final int WIDE = 56;
    private static final int UP = 44;

    static void submit(LevelRenderContext context) {
        Net.AbyssState s = AbyssClient.state();
        AbyssPhase phase = AbyssClient.phase();
        Minecraft mc = Minecraft.getInstance();
        if (s == null || !phase.deep() || !AbyssClient.inSea() || mc.level == null) {
            return;
        }
        float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        Vec3 cam = context.levelState().cameraRenderState.pos;
        Vec3 c = new Vec3(s.origin().getX() + s.width() * 0.5, s.origin().getY() + s.height() * 0.5, s.origin().getZ() + s.width() * 0.5);
        if (cam.distanceToSqr(c) > 120.0 * 120.0) {
            return;
        }
        float time = mc.level.getGameTime() % 72000L + partial;
        float scroll = AbyssClient.scroll(partial);
        float day = AbyssClient.daylight(partial);
        float depth = AbyssClient.depth(partial);
        float land = AbyssClient.landing(partial);
        PoseStack ps = context.poseStack();
        if (land < 1.0F) {
            walls(context, ps, s, c, cam, scroll, partial, land);
        }
        if (depth < 420.0F && s.stop() <= 1) {
            above(context, ps, c, cam, scroll, day, time);
        }
        shapes(context, ps, s, c, cam, time, day, depth);
        float speed = AbyssClient.speed();
        float lamps = 0.62F * (1.0F - 0.4F * land);
        bits(context, ps, mc, SNOW, 440, 0, c, cam, time, scroll, speed, new float[]{0.030F, 0.040F}, -0.010F, day, lamps, 0.72F);
        bits(context, ps, mc, PLANKTON, 90, 1, c, cam, time, scroll, speed, new float[]{0.030F, 0.050F}, 0.004F, 1.0F, 0.0F, 0.42F);
        int foam = (int) (170 * Mth.clamp(speed * 1.6F, 0.0F, 1.0F)) + (depth < 260.0F ? 26 : 8);
        bits(context, ps, mc, BUBBLES, foam, 2, c, cam, time, scroll, speed, new float[]{0.045F, 0.10F}, 0.075F, day, lamps, 0.80F);
    }

    // ------------------------------------------------------------------ what floats in the water

    /** Half side and height of the box of water around the house that is filled. */
    private static final float BITS_OUT = 21.0F;
    private static final float BITS_HIGH = 34.0F;

    /**
     * Crumbs in the water: always the same ones, going round in a tall box; while the house goes down they rush up past the
     * windows and stretch into lines. Only where there is water, and lit by the lamps when they are near the house.
     */
    private static void bits(LevelRenderContext context, PoseStack ps, Minecraft mc, RenderType[] kinds, int count, int salt, Vec3 c, Vec3 cam, float time,
                             float scroll, float speed, float[] size, float drift, float day, float lamps, float alpha) {
        float stretch = Math.min(speed * 0.55F, 0.8F);
        for (int k = 0; k < kinds.length; k++) {
            int kind = k;
            java.util.List<float[]> now = new java.util.ArrayList<>();
            for (int i = k; i < count; i += kinds.length) {
                int h = i * 7 + salt * 10007;
                double x = c.x + (hash(h, 1) * 2.0 - 1.0) * BITS_OUT + Math.sin(time * 0.011 + i) * 0.5;
                double z = c.z + (hash(h, 2) * 2.0 - 1.0) * BITS_OUT + Math.cos(time * 0.009 + i * 1.7) * 0.5;
                // near the walls of the trench they go up at its pace
                double y = hash(h, 3) * BITS_HIGH + scroll * (0.8 + 0.4 * hash(h, 4)) + time * drift * (0.6 + 0.8 * hash(h, 5));
                y = c.y - BITS_HIGH * 0.5 + (y - Math.floor(y / BITS_HIGH) * BITS_HIGH);
                double dx = x - cam.x;
                double dy = y - cam.y;
                double dz = z - cam.z;
                double far = dx * dx + dy * dy + dz * dz;
                if (far < 0.5 || !mc.level.getFluidState(net.minecraft.core.BlockPos.containing(x, y, z)).is(net.minecraft.tags.FluidTags.WATER)) {
                    continue;
                }
                double d2 = (x - c.x) * (x - c.x) + (y - c.y) * (y - c.y) + (z - c.z) * (z - c.z);
                float light = Math.min(1.0F, day * 0.9F + lamps * (float) Math.exp(-d2 / 190.0));
                float al = alpha * Mth.clamp((float) (Math.sqrt(far) - 0.7) / 1.4F, 0.0F, 1.0F) * Mth.clamp(light * 1.4F, 0.0F, 1.0F);
                if (al < 0.02F) {
                    continue;
                }
                float half = Mth.lerp(hash(h, 6), size[0], size[1]);
                now.add(new float[]{(float) dx, (float) dy, (float) dz, half, light, al});
            }
            if (now.isEmpty()) {
                continue;
            }
            context.submitNodeCollector().submitCustomGeometry(ps, kinds[k], (pose, buffer) -> {
                for (float[] b : now) {
                    float shade = Mth.lerp(Mth.clamp(b[4], 0.0F, 1.0F), 0.45F, 1.0F);
                    upright(buffer, pose, b[0], b[1], b[2], b[3], b[3] + stretch * (0.7F + 4.0F * b[3]), shade, shade, shade, b[5]);
                }
            });
        }
    }

    /** A quad turned to the camera around the vertical (so that it can be stretched up and down). */
    private static void upright(VertexConsumer buffer, PoseStack.Pose pose, float x, float y, float z, float half, float high, float r, float g, float b, float al) {
        float d = (float) Math.sqrt(x * x + z * z);
        if (d < 0.05F) {
            return;
        }
        // seen from above or below it would be a line: it lies down a little
        float rx = -z / d * half;
        float rz = x / d * half;
        float len = (float) Math.sqrt(d * d + y * y);
        float up = high * d / len + half * (1.0F - d / len);
        float bx = -x / d * y / len * half;
        float bz = -z / d * y / len * half;
        both(buffer, pose, x - rx + bx, y + up, z - rz + bz, x + rx + bx, y + up, z + rz + bz, x + rx - bx, y - up, z + rz - bz, x - rx - bx, y - up, z - rz - bz,
                r, g, b, al, 0.0F, 1.0F);
    }

    // ------------------------------------------------------------------ the walls

    /** Which rock belongs to a height of the wall: what the house finds at that depth. */
    private static int rockAt(List<Integer> depths, float along) {
        int stop = Mth.clamp(Mth.floor(along / AbyssClient.SCROLL), 0, depths.size() - 1);
        int metres = depths.get(stop);
        return metres <= 300 ? 0 : metres <= 4500 ? 1 : 2;
    }

    private static void walls(LevelRenderContext context, PoseStack ps, Net.AbyssState s, Vec3 c, Vec3 cam, float scroll, float partial, float land) {
        Vector3f fog = AbyssClient.fog(partial);
        float day = AbyssClient.daylight(partial);
        float half = s.width() * 0.5F + AWAY;
        // the rock is lit by the day from above and by the lamps of the house, the nearer the more
        float lamps = 0.30F * (1.0F - land);
        for (int kind = 0; kind < ROCK.length; kind++) {
            int k = kind;
            float first = scroll - UP;
            boolean any = false;
            for (float a = first; a <= scroll + UP + STEP; a += STEP * 2) {
                any |= rockAt(s.depths(), a) == k;
            }
            if (!any) {
                continue;
            }
            context.submitNodeCollector().submitCustomGeometry(ps, ROCK[kind], (pose, buffer) -> {
                // rows counted down the trench: the row r is r * STEP blocks under the surface
                int r0 = Mth.floor((scroll - UP) / STEP);
                int r1 = Mth.ceil((scroll + UP) / STEP);
                for (int r = r0; r < r1; r++) {
                    if (r < -3 || rockAt(s.depths(), r * STEP + STEP * 0.5F) != k) {
                        continue;
                    }
                    double y0 = c.y + scroll - r * STEP;
                    double y1 = y0 - STEP;
                    for (int x = -WIDE; x < WIDE; x += STEP) {
                        for (int side = -1; side <= 1; side += 2) {
                            wall(buffer, pose, c, cam, half, side, x, r, y0, y1, day, lamps, fog);
                        }
                    }
                }
            });
        }
    }

    private static void wall(VertexConsumer b, PoseStack.Pose pose, Vec3 c, Vec3 cam, float half, int side, int x, int r, double y0, double y1, float day, float lamps, Vector3f fog) {
        float o00 = bulge(x, r, side);
        float o10 = bulge(x + STEP, r, side);
        float o01 = bulge(x, r + 1, side);
        float o11 = bulge(x + STEP, r + 1, side);
        float u0 = x / 16.0F;
        float u1 = (x + STEP) / 16.0F;
        float v0 = r * STEP / 16.0F;
        float v1 = (r + 1) * STEP / 16.0F;
        double z = c.z + side * half;
        // a patch faces up or down, left or right: some are brighter
        float slope = 0.86F + 0.10F * (o01 - o00) + 0.05F * (o10 - o00);
        slope = Mth.clamp(slope, 0.55F, 1.15F);
        if (side < 0) {
            corner(b, pose, c, cam, c.x + x, y0, z + o00 * side, u0, v0, slope, day, lamps, fog);
            corner(b, pose, c, cam, c.x + x, y1, z + o01 * side, u0, v1, slope, day, lamps, fog);
            corner(b, pose, c, cam, c.x + x + STEP, y1, z + o11 * side, u1, v1, slope, day, lamps, fog);
            corner(b, pose, c, cam, c.x + x + STEP, y0, z + o10 * side, u1, v0, slope, day, lamps, fog);
        } else {
            corner(b, pose, c, cam, c.x + x + STEP, y0, z + o10 * side, u1, v0, slope, day, lamps, fog);
            corner(b, pose, c, cam, c.x + x + STEP, y1, z + o11 * side, u1, v1, slope, day, lamps, fog);
            corner(b, pose, c, cam, c.x + x, y1, z + o01 * side, u0, v1, slope, day, lamps, fog);
            corner(b, pose, c, cam, c.x + x, y0, z + o00 * side, u0, v0, slope, day, lamps, fog);
        }
    }

    private static void corner(VertexConsumer b, PoseStack.Pose pose, Vec3 c, Vec3 cam, double x, double y, double z, float u, float v, float slope, float day, float lamps, Vector3f fog) {
        double dx = x - c.x;
        double dy = y - c.y;
        double dz = z - c.z;
        double d2 = dx * dx + dy * dy + dz * dz;
        float lamp = lamps * (float) Math.exp(-(d2 - 460.0) / 640.0);
        // the edges of the patch of rock that is drawn melt into the water (it is long, but not endless)
        float edge = (float) Mth.clamp(Math.min((WIDE - Math.abs(dx)) / 14.0, (UP - Math.abs(dy)) / 12.0), 0.0, 1.0);
        float r = slope * (day * 0.78F + lamp * 1.05F);
        float g = slope * (day * 0.95F + lamp * 0.98F);
        float bl = slope * (day * 1.0F + lamp * 0.86F);
        r = Mth.lerp(edge, fog.x, r);
        g = Mth.lerp(edge, fog.y, g);
        bl = Mth.lerp(edge, fog.z, bl);
        vertex(b, pose, x - cam.x, y - cam.y, z - cam.z, Mth.clamp(r, 0.0F, 1.0F), Mth.clamp(g, 0.0F, 1.0F), Mth.clamp(bl, 0.0F, 1.0F), 1.0F, u, v);
    }

    /** How much the rock comes out or goes in at a knot of the net (blocks). */
    private static float bulge(int x, int r, int side) {
        float a = noise(x / 14.0F + side * 91.0F, r * STEP / 11.0F);
        float n = noise(x / 5.0F - side * 37.0F, r * STEP / 4.5F);
        return a * 5.0F + n * 1.6F;
    }

    private static float noise(float x, float y) {
        int xi = Mth.floor(x);
        int yi = Mth.floor(y);
        float fx = x - xi;
        float fy = y - yi;
        fx = fx * fx * (3.0F - 2.0F * fx);
        fy = fy * fy * (3.0F - 2.0F * fy);
        return Mth.lerp(fy, Mth.lerp(fx, hash(xi, yi), hash(xi + 1, yi)), Mth.lerp(fx, hash(xi, yi + 1), hash(xi + 1, yi + 1)));
    }

    /** 0 to 1. */
    static float hash(int x, int y) {
        int h = x * 374761393 + y * 668265263;
        h = (h ^ h >>> 13) * 1274126177;
        return ((h ^ h >>> 16) & 0xFFFF) / 65535.0F;
    }

    // ------------------------------------------------------------------ the surface and the sun

    private static void above(LevelRenderContext context, PoseStack ps, Vec3 c, Vec3 cam, float scroll, float day, float time) {
        double y = c.y + 13.0 + scroll;
        float far = Mth.clamp(1.0F - scroll / 95.0F, 0.0F, 1.0F);
        if (far > 0.0F) {
            context.submitNodeCollector().submitCustomGeometry(ps, SURFACE, (pose, buffer) -> {
                // two nets of light that slide one over the other
                for (int l = 0; l < 2; l++) {
                    float size = l == 0 ? 9.0F : 15.0F;
                    float du = time * (l == 0 ? 0.0021F : -0.0013F);
                    float dv = time * (l == 0 ? 0.0011F : 0.0017F);
                    double yy = y + l * 0.3;
                    for (int x = -80; x < 80; x += 16) {
                        for (int z = -80; z < 80; z += 16) {
                            float a00 = sea(x, z, far);
                            float a10 = sea(x + 16, z, far);
                            float a01 = sea(x, z + 16, far);
                            float a11 = sea(x + 16, z + 16, far);
                            float k = l == 0 ? 0.85F : 0.5F;
                            vertex(buffer, pose, c.x + x - cam.x, yy - cam.y, c.z + z - cam.z, 0.85F, 1.0F, 1.0F, a00 * k, x / size + du, z / size + dv);
                            vertex(buffer, pose, c.x + x + 16 - cam.x, yy - cam.y, c.z + z - cam.z, 0.85F, 1.0F, 1.0F, a10 * k, (x + 16) / size + du, z / size + dv);
                            vertex(buffer, pose, c.x + x + 16 - cam.x, yy - cam.y, c.z + z + 16 - cam.z, 0.85F, 1.0F, 1.0F, a11 * k, (x + 16) / size + du, (z + 16) / size + dv);
                            vertex(buffer, pose, c.x + x - cam.x, yy - cam.y, c.z + z + 16 - cam.z, 0.85F, 1.0F, 1.0F, a01 * k, x / size + du, (z + 16) / size + dv);
                        }
                    }
                }
            });
        }
        // the rays come down from a point in the sky, slanted, and sway
        float strong = Mth.clamp(day * 1.1F - 0.12F, 0.0F, 1.0F) * 0.42F;
        if (strong > 0.01F) {
            context.submitNodeCollector().submitCustomGeometry(ps, RAYS, (pose, buffer) -> {
                for (int i = 0; i < 9; i++) {
                    double a = i * 2.399963;
                    double far2 = 11.0 + 15.0 * hash(i, 77);
                    double x = c.x + Math.cos(a) * far2;
                    double z = c.z + Math.sin(a) * far2;
                    float wide = 6.0F + 5.0F * hash(i, 5);
                    float sway = Mth.sin(time * 0.012F + i * 1.7F) * 1.6F;
                    float al = strong * (0.55F + 0.45F * Mth.sin(time * 0.021F + i * 2.3F));
                    // turned to the camera, around the vertical
                    double dx = cam.x - x;
                    double dz = cam.z - z;
                    double d = Math.max(0.01, Math.sqrt(dx * dx + dz * dz));
                    double sx = -dz / d * wide * 0.5;
                    double sz = dx / d * wide * 0.5;
                    double top = Math.min(y, c.y + 30.0);
                    double low = c.y - 22.0;
                    float near = (float) Mth.clamp((d - 3.0) / 6.0, 0.0, 1.0);
                    float u = hash(i, 9);
                    both(buffer, pose, x - sx + 5.0 + sway - cam.x, top - cam.y, z - sz - cam.z, x + sx + 5.0 + sway - cam.x, top - cam.y, z + sz - cam.z,
                            x + sx - 3.0 - cam.x, low - cam.y, z + sz - cam.z, x - sx - 3.0 - cam.x, low - cam.y, z - sz - cam.z, 0.80F, 1.0F, 0.98F, al * near, u, u + 0.6F);
                }
            });
        }
    }

    private static float sea(int x, int z, float far) {
        double d = Math.sqrt(x * (double) x + z * (double) z);
        return far * (float) Mth.clamp(1.0 - d / 78.0, 0.0, 1.0);
    }

    // ------------------------------------------------------------------ what passes far away

    /** Every so many ticks something else, the same for everybody. */
    private static final int EVERY = 420;

    private static void shapes(LevelRenderContext context, PoseStack ps, Net.AbyssState s, Vec3 c, Vec3 cam, float time, float day, float depth) {
        int slot = Mth.floor(time / EVERY);
        float t = time / EVERY - slot;
        float h = hash(slot, 3);
        int end = hash(slot, 11) < 0.5F ? -1 : 1;
        // the two ends of the trench are open: that is where one sees far
        double x = c.x + end * (s.width() * 0.5 + 22.0 + 5.0 * h);
        if (day > 0.02F && depth > 60.0F) {
            int which = (int) (hash(slot, 21) * SHAPES.length) % SHAPES.length;
            int way = hash(slot, 31) < 0.5F ? -1 : 1;
            boolean wreck = which == 1;
            // the wreck lies on a ledge and goes up with the rock; the others swim across
            double z = wreck ? c.z + (h - 0.5) * 18.0 : c.z + way * (t * 2.0 - 1.0) * 26.0;
            double y = wreck ? c.y - 16.0 + 30.0 * t : c.y - 4.0 + 12.0 * hash(slot, 41) + Math.sin(time * 0.02) * 1.2;
            float half = which == 0 ? 11.0F : which == 1 ? 13.0F : 8.0F;
            float al = Mth.clamp(Math.min(t, 1.0F - t) * 7.0F, 0.0F, 1.0F) * Mth.clamp(day * 3.0F, 0.0F, 0.72F);
            // the heads are on the left of the pictures
            float u0 = way > 0 ? 1.0F : 0.0F;
            context.submitNodeCollector().submitCustomGeometry(ps, SHAPES[which], (pose, buffer) ->
                    both(buffer, pose, x - cam.x, y + half * 0.5 - cam.y, z - half - cam.z, x - cam.x, y + half * 0.5 - cam.y, z + half - cam.z,
                            x - cam.x, y - half * 0.5 - cam.y, z + half - cam.z, x - cam.x, y - half * 0.5 - cam.y, z - half - cam.z,
                            1.0F, 1.0F, 1.0F, al, u0, 1.0F - u0));
        }
        if (day < 0.05F && AbyssClient.phase().under()) {
            // two eyes: they open, look, shut
            for (int i = 0; i < 3; i++) {
                float q = time / 260.0F + i * 0.37F;
                int k = Mth.floor(q);
                float a = q - k;
                float open = Mth.clamp(Math.min(a - 0.15F, 0.6F - a) * 14.0F, 0.0F, 1.0F);
                if (Math.abs(a - 0.4F) < 0.012F) {
                    open = 0.0F;
                }
                if (open <= 0.0F || hash(k, i * 13) > 0.7F) {
                    continue;
                }
                double side = hash(k, i * 13 + 1) < 0.5F ? -1.0 : 1.0;
                double ex = c.x + side * (s.width() * 0.5 + 15.0 + 9.0 * hash(k, i * 13 + 2));
                double ez = c.z + (hash(k, i * 13 + 3) - 0.5) * 26.0;
                double ey = c.y - 3.0 + 11.0 * hash(k, i * 13 + 4) - 0.3 * a;
                float apart = 0.35F + 0.5F * hash(k, i * 13 + 5);
                float big = 0.22F + 0.16F * hash(k, i * 13 + 6);
                int tint = (int) (hash(k, i * 13 + 7) * 3.0F);
                float al = 0.85F * open;
                context.submitNodeCollector().submitCustomGeometry(ps, GLOW, (pose, buffer) -> {
                    float r = tint == 0 ? 1.0F : tint == 1 ? 0.55F : 0.85F;
                    float g = tint == 0 ? 0.35F : tint == 1 ? 1.0F : 0.95F;
                    float b = tint == 0 ? 0.25F : tint == 1 ? 0.75F : 1.0F;
                    billboard(buffer, pose, cam, ex, ey, ez - apart, big, r, g, b, al);
                    billboard(buffer, pose, cam, ex, ey, ez + apart, big, r, g, b, al);
                });
            }
        }
    }

    // ------------------------------------------------------------------ geometry

    /** A square always turned to the camera, {@code half} its half side. */
    static void billboard(VertexConsumer buffer, PoseStack.Pose pose, Vec3 cam, double x, double y, double z, float half, float r, float g, float b, float al) {
        Vec3 to = new Vec3(x - cam.x, y - cam.y, z - cam.z);
        Vec3 look = to.lengthSqr() < 1.0E-6 ? new Vec3(0.0, 0.0, 1.0) : to.normalize();
        Vec3 right = Math.abs(look.y) > 0.999 ? new Vec3(1.0, 0.0, 0.0) : look.cross(new Vec3(0.0, 1.0, 0.0)).normalize();
        Vec3 up = right.cross(look);
        Vec3 a = right.scale(half);
        Vec3 c = up.scale(half);
        both(buffer, pose, to.x - a.x + c.x, to.y - a.y + c.y, to.z - a.z + c.z, to.x + a.x + c.x, to.y + a.y + c.y, to.z + a.z + c.z,
                to.x + a.x - c.x, to.y + a.y - c.y, to.z + a.z - c.z, to.x - a.x - c.x, to.y - a.y - c.y, to.z - a.z - c.z, r, g, b, al, 0.0F, 1.0F);
    }

    /** A quad seen from the two sides: top left, top right, bottom right, bottom left. */
    static void both(VertexConsumer buffer, PoseStack.Pose pose, double ax, double ay, double az, double bx, double by, double bz, double cx, double cy, double cz,
                     double dx, double dy, double dz, float r, float g, float b, float al, float u0, float u1) {
        vertex(buffer, pose, ax, ay, az, r, g, b, al, u0, 0.0F);
        vertex(buffer, pose, bx, by, bz, r, g, b, al, u1, 0.0F);
        vertex(buffer, pose, cx, cy, cz, r, g, b, al, u1, 1.0F);
        vertex(buffer, pose, dx, dy, dz, r, g, b, al, u0, 1.0F);
        vertex(buffer, pose, dx, dy, dz, r, g, b, al, u0, 1.0F);
        vertex(buffer, pose, cx, cy, cz, r, g, b, al, u1, 1.0F);
        vertex(buffer, pose, bx, by, bz, r, g, b, al, u1, 0.0F);
        vertex(buffer, pose, ax, ay, az, r, g, b, al, u0, 0.0F);
    }

    static void vertex(VertexConsumer buffer, PoseStack.Pose pose, double x, double y, double z, float r, float g, float b, float al, float u, float v) {
        buffer.addVertex(pose, (float) x, (float) y, (float) z).setColor(r, g, b, al).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0.0F, 1.0F, 0.0F);
    }
}
