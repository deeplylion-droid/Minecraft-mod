package com.ascensore.client.lift;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.texture.OverlayTexture;

/** Flat pieces with a texture, in blocks from the camera (the pose is the world's). */
final class Quads {
    private Quads() {
    }

    static final int WHITE = -1;

    /** Four corners in order (the uv goes u0v0, u0v1, u1v1, u1v0), with a normal. */
    static void quad(PoseStack.Pose pose, VertexConsumer b, double x0, double y0, double z0, double x1, double y1, double z1, double x2, double y2, double z2, double x3, double y3, double z3,
                     float u0, float v0, float u1, float v1, float nx, float ny, float nz, int light, int color) {
        vertex(pose, b, x0, y0, z0, u0, v0, nx, ny, nz, light, color);
        vertex(pose, b, x1, y1, z1, u0, v1, nx, ny, nz, light, color);
        vertex(pose, b, x2, y2, z2, u1, v1, nx, ny, nz, light, color);
        vertex(pose, b, x3, y3, z3, u1, v0, nx, ny, nz, light, color);
    }

    static void vertex(PoseStack.Pose pose, VertexConsumer b, double x, double y, double z, float u, float v, float nx, float ny, float nz, int light, int color) {
        b.addVertex(pose, (float) x, (float) y, (float) z).setColor(color).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
    }

    /** A rectangle that looks towards -z (seen from inside the lift): its left side on the screen is at +x. */
    static void facingLift(PoseStack.Pose pose, VertexConsumer b, double left, double right, double low, double high, double z, float u0, float v0, float u1, float v1, int light, int color) {
        quad(pose, b, left, high, z, left, low, z, right, low, z, right, high, z, u0, v0, u1, v1, 0.0F, 0.0F, -1.0F, light, color);
    }
}
