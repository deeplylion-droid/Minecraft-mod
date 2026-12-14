package com.tsunami.client.wave;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.Arrays;
import net.minecraft.client.renderer.texture.OverlayTexture;

/**
 * Quads gathered for one frame (positions relative to the camera), handed to the collector in one go.
 * The data is copied when the frame's draw is submitted, so the lambda never sees a later frame.
 */
final class Mesh {
    private static final int STRIDE = 10;
    private float[] f = new float[STRIDE * 4 * 512];
    private int vertices;

    void clear() {
        this.vertices = 0;
        this.domeR2 = 0.0F;
    }

    // the dome's inside (centre relative to the camera, radius squared; 0 = no dome): a quad that would pass
    // through it is dropped by endQuad
    private float domeX;
    private float domeY;
    private float domeZ;
    private float domeR2;

    /** From now on, quads that come nearer than r to this point (relative to the camera) are dropped. */
    void dome(float x, float y, float z, float r) {
        this.domeX = x;
        this.domeY = y;
        this.domeZ = z;
        this.domeR2 = r * r;
    }

    boolean isEmpty() {
        return this.vertices == 0;
    }

    int quads() {
        return this.vertices / 4;
    }

    /** One corner: position, uv, colour (ARGB), light. The normal is filled in by {@link #endQuad}. */
    void vertex(float x, float y, float z, float u, float v, int argb, int light) {
        int i = this.vertices * STRIDE;
        if (i + STRIDE > this.f.length) {
            this.f = Arrays.copyOf(this.f, this.f.length * 2);
        }
        this.f[i] = x;
        this.f[i + 1] = y;
        this.f[i + 2] = z;
        this.f[i + 3] = u;
        this.f[i + 4] = v;
        this.f[i + 8] = Float.intBitsToFloat(argb);
        this.f[i + 9] = Float.intBitsToFloat(light);
        this.vertices++;
    }

    /** Closes the last four corners into a quad and gives them its normal (or drops it, see {@link #dome}). */
    void endQuad() {
        int q = (this.vertices - 4) * STRIDE;
        if (this.domeR2 > 0.0F && (this.near(q, q + STRIDE, q + 2 * STRIDE) || this.near(q, q + 2 * STRIDE, q + 3 * STRIDE))) {
            this.vertices -= 4;
            return;
        }
        float ax = this.f[q + STRIDE] - this.f[q];
        float ay = this.f[q + STRIDE + 1] - this.f[q + 1];
        float az = this.f[q + STRIDE + 2] - this.f[q + 2];
        float bx = this.f[q + 3 * STRIDE] - this.f[q];
        float by = this.f[q + 3 * STRIDE + 1] - this.f[q + 1];
        float bz = this.f[q + 3 * STRIDE + 2] - this.f[q + 2];
        float nx = ay * bz - az * by;
        float ny = az * bx - ax * bz;
        float nz = ax * by - ay * bx;
        float len = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (len < 1.0E-6F) {
            nx = 0.0F;
            ny = 1.0F;
            nz = 0.0F;
        } else {
            nx /= len;
            ny /= len;
            nz /= len;
        }
        for (int k = 0; k < 4; k++) {
            int i = q + k * STRIDE;
            this.f[i + 5] = nx;
            this.f[i + 6] = ny;
            this.f[i + 7] = nz;
        }
    }

    /** Whether the triangle of the corners at these offsets comes nearer than the dome's radius to its centre. */
    private boolean near(int a, int b, int c) {
        float[] f = this.f;
        float ax = f[a] - this.domeX;
        float ay = f[a + 1] - this.domeY;
        float az = f[a + 2] - this.domeZ;
        float bx = f[b] - this.domeX;
        float by = f[b + 1] - this.domeY;
        float bz = f[b + 2] - this.domeZ;
        float cx = f[c] - this.domeX;
        float cy = f[c + 1] - this.domeY;
        float cz = f[c + 2] - this.domeZ;
        float r2 = this.domeR2;
        // quick outs: a corner inside, or the whole triangle far away
        if (ax * ax + ay * ay + az * az < r2 || bx * bx + by * by + bz * bz < r2 || cx * cx + cy * cy + cz * cz < r2) {
            return true;
        }
        float r = (float) Math.sqrt(r2);
        if (Math.min(ax, Math.min(bx, cx)) > r || Math.max(ax, Math.max(bx, cx)) < -r || Math.min(ay, Math.min(by, cy)) > r
                || Math.max(ay, Math.max(by, cy)) < -r || Math.min(az, Math.min(bz, cz)) > r || Math.max(az, Math.max(bz, cz)) < -r) {
            return false;
        }
        // the point of the triangle nearest to the centre (the origin here): Ericson, Real-Time Collision Detection 5.1.5
        float abx = bx - ax, aby = by - ay, abz = bz - az;
        float acx = cx - ax, acy = cy - ay, acz = cz - az;
        float apx = -ax, apy = -ay, apz = -az;
        float d1 = abx * apx + aby * apy + abz * apz;
        float d2 = acx * apx + acy * apy + acz * apz;
        float px;
        float py;
        float pz;
        if (d1 <= 0.0F && d2 <= 0.0F) {
            return false; // nearest is corner a, already outside
        }
        float bpx = -bx, bpy = -by, bpz = -bz;
        float d3 = abx * bpx + aby * bpy + abz * bpz;
        float d4 = acx * bpx + acy * bpy + acz * bpz;
        if (d3 >= 0.0F && d4 <= d3) {
            return false; // corner b
        }
        float vc = d1 * d4 - d3 * d2;
        if (vc <= 0.0F && d1 >= 0.0F && d3 <= 0.0F) {
            float v = d1 / (d1 - d3);
            px = ax + v * abx;
            py = ay + v * aby;
            pz = az + v * abz;
            return px * px + py * py + pz * pz < r2;
        }
        float cpx = -cx, cpy = -cy, cpz = -cz;
        float d5 = abx * cpx + aby * cpy + abz * cpz;
        float d6 = acx * cpx + acy * cpy + acz * cpz;
        if (d6 >= 0.0F && d5 <= d6) {
            return false; // corner c
        }
        float vb = d5 * d2 - d1 * d6;
        if (vb <= 0.0F && d2 >= 0.0F && d6 <= 0.0F) {
            float w = d2 / (d2 - d6);
            px = ax + w * acx;
            py = ay + w * acy;
            pz = az + w * acz;
            return px * px + py * py + pz * pz < r2;
        }
        float va = d3 * d6 - d5 * d4;
        if (va <= 0.0F && d4 - d3 >= 0.0F && d5 - d6 >= 0.0F) {
            float w = (d4 - d3) / ((d4 - d3) + (d5 - d6));
            px = bx + w * (cx - bx);
            py = by + w * (cy - by);
            pz = bz + w * (cz - bz);
            return px * px + py * py + pz * pz < r2;
        }
        float denom = 1.0F / (va + vb + vc);
        float v = vb * denom;
        float w = vc * denom;
        px = ax + abx * v + acx * w;
        py = ay + aby * v + acy * w;
        pz = az + abz * v + acz * w;
        return px * px + py * py + pz * pz < r2;
    }

    /** Drops the last quad (it was inside the dome). */
    void dropQuad() {
        this.vertices -= 4;
    }

    /** Centre of the last quad (relative to the camera). */
    float lastX() {
        int q = (this.vertices - 4) * STRIDE;
        return (this.f[q] + this.f[q + STRIDE] + this.f[q + 2 * STRIDE] + this.f[q + 3 * STRIDE]) * 0.25F;
    }

    float lastY() {
        int q = (this.vertices - 4) * STRIDE + 1;
        return (this.f[q] + this.f[q + STRIDE] + this.f[q + 2 * STRIDE] + this.f[q + 3 * STRIDE]) * 0.25F;
    }

    float lastZ() {
        int q = (this.vertices - 4) * STRIDE + 2;
        return (this.f[q] + this.f[q + STRIDE] + this.f[q + 2 * STRIDE] + this.f[q + 3 * STRIDE]) * 0.25F;
    }

    /**
     * The data for the collector: the array itself (no copy). The renderer keeps two meshes and uses them on
     * alternate frames, so a frame's array is not touched again before it has been drawn.
     */
    float[] array() {
        return this.f;
    }

    int floats() {
        return this.vertices * STRIDE;
    }

    static void emit(float[] data, int floats, PoseStack.Pose pose, VertexConsumer buffer, boolean positionOnly) {
        for (int i = 0; i + STRIDE <= floats; i += STRIDE) {
            if (positionOnly) {
                buffer.addVertex(pose, data[i], data[i + 1], data[i + 2]);
                continue;
            }
            buffer.addVertex(pose, data[i], data[i + 1], data[i + 2]).setColor(Float.floatToRawIntBits(data[i + 8])).setUv(data[i + 3], data[i + 4])
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(Float.floatToRawIntBits(data[i + 9]))
                    .setNormal(pose, data[i + 5], data[i + 6], data[i + 7]);
        }
    }
}
