package com.tsunami.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Glowing strips of light: beams that face the camera, and round columns. Always full bright. */
public final class Beams {
    private Beams() {
    }

    public static final int FULL = 15728880;

    /**
     * A strip from {@code from} to {@code to} (in the pose's space) turned to the camera at {@code cam} (same
     * space), {@code width} blocks wide; the texture's v runs along it and scrolls by {@code scroll}.
     */
    public static void ribbon(PoseStack poseStack, SubmitNodeCollector collector, Identifier texture, Vec3 from, Vec3 to, Vec3 cam, float width,
            int rgb, float scroll) {
        if (width <= 0.001F) {
            return;
        }
        Vec3 axis = to.subtract(from);
        double len = axis.length();
        if (len < 1.0E-3) {
            return;
        }
        Vec3 mid = from.add(to).scale(0.5);
        Vec3 side = axis.cross(cam.subtract(mid));
        if (side.lengthSqr() < 1.0E-8) {
            side = axis.cross(new Vec3(0, 1, 0));
            if (side.lengthSqr() < 1.0E-8) {
                side = new Vec3(1, 0, 0);
            }
        }
        side = side.normalize().scale(width * 0.5);
        Vec3 a = from.add(side);
        Vec3 b = from.subtract(side);
        Vec3 c = to.subtract(side);
        Vec3 d = to.add(side);
        int colour = 0xFF000000 | rgb;
        float v0 = -scroll;
        float v1 = (float) (len / Math.max(0.2, width * 2.0)) - scroll;
        collector.submitCustomGeometry(poseStack, RenderTypes.beaconBeam(texture, true), (pose, buffer) -> {
            vertex(buffer, pose, a, colour, 0.0F, v0);
            vertex(buffer, pose, b, colour, 1.0F, v0);
            vertex(buffer, pose, c, colour, 1.0F, v1);
            vertex(buffer, pose, d, colour, 0.0F, v1);
            // the back, so it shows from every side
            vertex(buffer, pose, d, colour, 0.0F, v1);
            vertex(buffer, pose, c, colour, 1.0F, v1);
            vertex(buffer, pose, b, colour, 1.0F, v0);
            vertex(buffer, pose, a, colour, 0.0F, v0);
        });
    }

    /** The same strip with its own alpha (it can fade). */
    public static void ribbonA(PoseStack poseStack, SubmitNodeCollector collector, Identifier texture, Vec3 from, Vec3 to, Vec3 cam, float width,
            int argb, float scroll) {
        if (width <= 0.001F || (argb >>> 24) == 0) {
            return;
        }
        Vec3 axis = to.subtract(from);
        double len = axis.length();
        if (len < 1.0E-3) {
            return;
        }
        Vec3 mid = from.add(to).scale(0.5);
        Vec3 side = axis.cross(cam.subtract(mid));
        if (side.lengthSqr() < 1.0E-8) {
            side = axis.cross(new Vec3(0, 1, 0));
            if (side.lengthSqr() < 1.0E-8) {
                side = new Vec3(1, 0, 0);
            }
        }
        side = side.normalize().scale(width * 0.5);
        Vec3 a = from.add(side);
        Vec3 b = from.subtract(side);
        Vec3 c = to.subtract(side);
        Vec3 d = to.add(side);
        float v0 = -scroll;
        float v1 = (float) (len / Math.max(0.2, width * 2.0)) - scroll;
        collector.submitCustomGeometry(poseStack, RenderTypes.beaconBeam(texture, true), (pose, buffer) -> {
            vertex(buffer, pose, a, argb, 0.0F, v0);
            vertex(buffer, pose, b, argb, 1.0F, v0);
            vertex(buffer, pose, c, argb, 1.0F, v1);
            vertex(buffer, pose, d, argb, 0.0F, v1);
            vertex(buffer, pose, d, argb, 0.0F, v1);
            vertex(buffer, pose, c, argb, 1.0F, v1);
            vertex(buffer, pose, b, argb, 1.0F, v0);
            vertex(buffer, pose, a, argb, 0.0F, v0);
        });
    }

    /**
     * A round cone of light (a frustum, sides only, seen from both sides) from radius r0 at y0 to r1 at y1 around
     * the pose's origin: the tornado's funnel, the cone of the Midas touch.
     */
    public static void frustum(PoseStack poseStack, SubmitNodeCollector collector, Identifier texture, float y0, float y1, float r0, float r1,
            int argb, float scroll, int sides) {
        if (y1 <= y0 || r0 < 0.0F || r1 < 0.0F || (argb >>> 24) == 0) {
            return;
        }
        float vTop = (y1 - y0) / Math.max(0.5F, (float) (Math.PI * (r0 + r1))) - scroll;
        float vBottom = -scroll;
        collector.submitCustomGeometry(poseStack, RenderTypes.beaconBeam(texture, true), (pose, buffer) -> {
            for (int i = 0; i < sides; i++) {
                float a0 = (float) (i * Math.PI * 2 / sides);
                float a1 = (float) ((i + 1) * Math.PI * 2 / sides);
                float c0 = Mth.cos(a0);
                float s0 = Mth.sin(a0);
                float c1 = Mth.cos(a1);
                float s1 = Mth.sin(a1);
                float u0 = (float) i / sides;
                float u1 = (float) (i + 1) / sides;
                vertex(buffer, pose, c0 * r1, y1, s0 * r1, argb, u0, vTop);
                vertex(buffer, pose, c0 * r0, y0, s0 * r0, argb, u0, vBottom);
                vertex(buffer, pose, c1 * r0, y0, s1 * r0, argb, u1, vBottom);
                vertex(buffer, pose, c1 * r1, y1, s1 * r1, argb, u1, vTop);
                vertex(buffer, pose, c1 * r1, y1, s1 * r1, argb, u1, vTop);
                vertex(buffer, pose, c1 * r0, y0, s1 * r0, argb, u1, vBottom);
                vertex(buffer, pose, c0 * r0, y0, s0 * r0, argb, u0, vBottom);
                vertex(buffer, pose, c0 * r1, y1, s0 * r1, argb, u0, vTop);
            }
        });
    }

    /** A box of light {@code h} blocks from its centre (the pose's origin) in every direction, all six faces from both sides. */
    public static void box(PoseStack poseStack, SubmitNodeCollector collector, Identifier texture, float h, int argb, float scroll) {
        if (h <= 0.001F || (argb >>> 24) == 0) {
            return;
        }
        float[][] corners = {{-h, -h, -h}, {h, -h, -h}, {h, h, -h}, {-h, h, -h}, {-h, -h, h}, {h, -h, h}, {h, h, h}, {-h, h, h}};
        int[][] faces = {{0, 1, 2, 3}, {5, 4, 7, 6}, {4, 0, 3, 7}, {1, 5, 6, 2}, {3, 2, 6, 7}, {4, 5, 1, 0}};
        float[][] uv = {{0, 1}, {1, 1}, {1, 0}, {0, 0}};
        collector.submitCustomGeometry(poseStack, RenderTypes.beaconBeam(texture, true), (pose, buffer) -> {
            for (int[] f : faces) {
                for (int i = 0; i < 4; i++) {
                    float[] c = corners[f[i]];
                    vertex(buffer, pose, c[0], c[1], c[2], argb, uv[i][0], uv[i][1] - scroll);
                }
                for (int i = 3; i >= 0; i--) {
                    float[] c = corners[f[i]];
                    vertex(buffer, pose, c[0], c[1], c[2], argb, uv[i][0], uv[i][1] - scroll);
                }
            }
        });
    }

    /** A round column of light from y0 to y1 around the pose's origin (sides only, open at both ends). */
    public static void column(PoseStack poseStack, SubmitNodeCollector collector, Identifier texture, float y0, float y1, float radius, int argb,
            float scroll, int sides) {
        if (radius <= 0.001F || y1 <= y0) {
            return;
        }
        float circumference = (float) (Math.PI * 2 * radius);
        float vTop = (y1 - y0) / Math.max(0.5F, circumference) - scroll;
        float vBottom = -scroll;
        collector.submitCustomGeometry(poseStack, RenderTypes.beaconBeam(texture, true), (pose, buffer) -> {
            for (int i = 0; i < sides; i++) {
                float a0 = (float) (i * Math.PI * 2 / sides);
                float a1 = (float) ((i + 1) * Math.PI * 2 / sides);
                float x0 = Mth.cos(a0) * radius;
                float z0 = Mth.sin(a0) * radius;
                float x1 = Mth.cos(a1) * radius;
                float z1 = Mth.sin(a1) * radius;
                float u0 = (float) i / sides;
                float u1 = (float) (i + 1) / sides;
                // outside
                vertex(buffer, pose, x0, y1, z0, argb, u0, vTop);
                vertex(buffer, pose, x0, y0, z0, argb, u0, vBottom);
                vertex(buffer, pose, x1, y0, z1, argb, u1, vBottom);
                vertex(buffer, pose, x1, y1, z1, argb, u1, vTop);
                // inside (seen from within the column)
                vertex(buffer, pose, x1, y1, z1, argb, u1, vTop);
                vertex(buffer, pose, x1, y0, z1, argb, u1, vBottom);
                vertex(buffer, pose, x0, y0, z0, argb, u0, vBottom);
                vertex(buffer, pose, x0, y1, z0, argb, u0, vTop);
            }
        });
    }

    /** A flat ring on the ground (in the XZ plane), from radius r0 to r1. */
    public static void ring(PoseStack poseStack, SubmitNodeCollector collector, Identifier texture, float r0, float r1, int argb, float spin, int sides) {
        if (r1 <= r0) {
            return;
        }
        collector.submitCustomGeometry(poseStack, RenderTypes.beaconBeam(texture, true), (pose, buffer) -> {
            for (int i = 0; i < sides; i++) {
                float a0 = (float) (i * Math.PI * 2 / sides) + spin;
                float a1 = (float) ((i + 1) * Math.PI * 2 / sides) + spin;
                float u0 = (float) i / sides;
                float u1 = (float) (i + 1) / sides;
                vertex(buffer, pose, Mth.cos(a0) * r1, 0.0F, Mth.sin(a0) * r1, argb, u0, 0.0F);
                vertex(buffer, pose, Mth.cos(a0) * r0, 0.0F, Mth.sin(a0) * r0, argb, u0, 1.0F);
                vertex(buffer, pose, Mth.cos(a1) * r0, 0.0F, Mth.sin(a1) * r0, argb, u1, 1.0F);
                vertex(buffer, pose, Mth.cos(a1) * r1, 0.0F, Mth.sin(a1) * r1, argb, u1, 0.0F);
                vertex(buffer, pose, Mth.cos(a1) * r1, 0.0F, Mth.sin(a1) * r1, argb, u1, 0.0F);
                vertex(buffer, pose, Mth.cos(a1) * r0, 0.0F, Mth.sin(a1) * r0, argb, u1, 1.0F);
                vertex(buffer, pose, Mth.cos(a0) * r0, 0.0F, Mth.sin(a0) * r0, argb, u0, 1.0F);
                vertex(buffer, pose, Mth.cos(a0) * r1, 0.0F, Mth.sin(a0) * r1, argb, u0, 0.0F);
            }
        });
    }

    /** A quad that faces the camera (a "sprite") of half size {@code r} at the pose's origin. */
    public static void billboard(PoseStack poseStack, SubmitNodeCollector collector, Identifier texture, org.joml.Quaternionf camera, float r, int argb,
            float spin, boolean glow) {
        poseStack.pushPose();
        poseStack.rotate(camera);
        poseStack.rotate(com.mojang.math.Axis.ZP.rotation(spin));
        collector.submitCustomGeometry(poseStack, glow ? RenderTypes.eyes(texture) : RenderTypes.beaconBeam(texture, true), (pose, buffer) -> {
            if (glow) {
                buffer.addVertex(pose, -r, -r, 0.0F).setColor(argb).setUv(0.0F, 1.0F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL)
                        .setNormal(pose, 0, 0, 1);
                buffer.addVertex(pose, r, -r, 0.0F).setColor(argb).setUv(1.0F, 1.0F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL)
                        .setNormal(pose, 0, 0, 1);
                buffer.addVertex(pose, r, r, 0.0F).setColor(argb).setUv(1.0F, 0.0F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL)
                        .setNormal(pose, 0, 0, 1);
                buffer.addVertex(pose, -r, r, 0.0F).setColor(argb).setUv(0.0F, 0.0F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL)
                        .setNormal(pose, 0, 0, 1);
            } else {
                vertex(buffer, pose, -r, -r, 0.0F, argb, 0.0F, 1.0F);
                vertex(buffer, pose, r, -r, 0.0F, argb, 1.0F, 1.0F);
                vertex(buffer, pose, r, r, 0.0F, argb, 1.0F, 0.0F);
                vertex(buffer, pose, -r, r, 0.0F, argb, 0.0F, 0.0F);
            }
        });
        poseStack.popPose();
    }

    private static void vertex(VertexConsumer buffer, PoseStack.Pose pose, Vec3 p, int colour, float u, float v) {
        vertex(buffer, pose, (float) p.x, (float) p.y, (float) p.z, colour, u, v);
    }

    static void vertex(VertexConsumer buffer, PoseStack.Pose pose, float x, float y, float z, int colour, float u, float v) {
        buffer.addVertex(pose, x, y, z).setColor(colour).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL).setNormal(pose, 0.0F, 1.0F, 0.0F);
    }
}
