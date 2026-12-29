package com.catena.client.rope;

import com.catena.Catena;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;

/**
 * One link of the chain, as a real ring of four square bars, and how it is put in the world: the links alternate by a
 * quarter turn and overlap by two bars, like a chain does.
 */
public final class ChainMesh {
    private ChainMesh() {
    }

    /** Blocks: outer length and width of a link, thickness of its bars, distance between two links. */
    public static final float LINK = 0.30F;
    public static final float WIDTH = 0.19F;
    public static final float BAR = 0.055F;
    public static final float PITCH = 0.186F;

    /** Tiles of the texture. */
    public static final int IRON = 0;
    public static final int PAINTED = 4;
    public static final int RUBBER = 5;
    public static final int GOLD = 6;
    public static final int ELECTRIC = 7;

    public static final RenderType TYPE = RenderTypes.entityCutoutCull(Catena.id("textures/entity/catena.png"));

    /** Every face as 4 vertices of 8 numbers: t, u, w (along, across, thick), texture u and v (texels), normal t, u, w. */
    private static final float[] FACES;

    static {
        List<float[]> f = new ArrayList<>();
        float l = LINK / 2.0F;
        float o = WIDTH / 2.0F;
        float i = o - BAR;
        float e = l - BAR;
        float b = BAR / 2.0F;
        for (int s = -1; s <= 1; s += 2) {
            // a side bar: outer face, top, bottom, and the inner face between the two end bars
            float u0 = s > 0 ? i : -o;
            float u1 = s > 0 ? o : -i;
            float[] lo = {-l, u0, -b};
            float[] hi = {l, u1, b};
            face(f, 1, s, lo, hi, 0, 0.0F, 8.0F, 0.0F);
            face(f, 2, 1, lo, hi, 0, 0.0F, 8.0F, 2.0F);
            face(f, 2, -1, lo, hi, 0, 0.0F, 8.0F, 4.0F);
            face(f, 1, -s, new float[]{-e, u0, -b}, new float[]{e, u1, b}, 0, 1.5F, 6.5F, 6.0F);
            // an end bar: its outer face covers the ends of the side bars too
            float t0 = s > 0 ? e : -l;
            float t1 = s > 0 ? l : -e;
            face(f, 0, s, new float[]{t0, -o, -b}, new float[]{t1, o, b}, 1, 1.5F, 6.5F, 0.0F);
            face(f, 2, 1, new float[]{t0, -i, -b}, new float[]{t1, i, b}, 1, 2.0F, 6.0F, 2.0F);
            face(f, 2, -1, new float[]{t0, -i, -b}, new float[]{t1, i, b}, 1, 2.0F, 6.0F, 4.0F);
            face(f, 0, -s, new float[]{t0, -i, -b}, new float[]{t1, i, b}, 1, 2.0F, 6.0F, 6.0F);
        }
        FACES = new float[f.size() * 8];
        for (int k = 0; k < f.size(); k++) {
            System.arraycopy(f.get(k), 0, FACES, k * 8, 8);
        }
    }

    /** A face of a box seen from outside: {@code axis} and {@code sign} = where it looks, {@code len} = the axis the texture runs along. */
    private static void face(List<float[]> out, int axis, int sign, float[] lo, float[] hi, int len, float u0, float u1, float v0) {
        int other = 3 - axis - len;
        // is len x other the way the face looks?
        boolean even = (len + 1) % 3 == other;
        boolean flip = even == sign < 0;
        float[][] corners = {{0, 0}, {1, 0}, {1, 1}, {0, 1}};
        for (int k = 0; k < 4; k++) {
            float[] c = corners[flip ? 3 - k : k];
            float[] v = new float[8];
            v[axis] = sign > 0 ? hi[axis] : lo[axis];
            v[len] = lo[len] + (hi[len] - lo[len]) * c[0];
            v[other] = lo[other] + (hi[other] - lo[other]) * c[1];
            v[3] = u0 + (u1 - u0) * c[0];
            v[4] = v0 + 0.04F + 1.92F * c[1];
            v[5 + axis] = sign;
            out.add(v);
        }
    }

    /**
     * A link centred at (cx, cy, cz): T along the chain, U across it, W = T x U.
     *
     * @param stretch how much longer than it should be (rubber)
     */
    public static void link(VertexConsumer buffer, PoseStack.Pose pose, float cx, float cy, float cz, float tx, float ty, float tz, float ux, float uy, float uz,
                            float stretch, int tile, int colour, int light) {
        float wx = ty * uz - tz * uy;
        float wy = tz * ux - tx * uz;
        float wz = tx * uy - ty * ux;
        float thin = stretch > 1.05F ? 1.0F / (float) Math.sqrt(stretch) : 1.0F;
        for (int k = 0; k < FACES.length; k += 8) {
            float t = FACES[k] * stretch;
            float u = FACES[k + 1] * thin;
            float w = FACES[k + 2] * thin;
            float nt = FACES[k + 5];
            float nu = FACES[k + 6];
            float nw = FACES[k + 7];
            buffer.addVertex(pose, cx + tx * t + ux * u + wx * w, cy + ty * t + uy * u + wy * w, cz + tz * t + uz * u + wz * w)
                    .setColor(colour)
                    .setUv((tile * 8.0F + Math.max(0.04F, Math.min(7.96F, FACES[k + 3]))) / 64.0F, FACES[k + 4] / 8.0F)
                    .setOverlay(OverlayTexture.NO_OVERLAY)
                    .setLight(light)
                    .setNormal(pose, tx * nt + ux * nu + wx * nw, ty * nt + uy * nu + wy * nw, tz * nt + uz * nu + wz * nw);
        }
    }

    /** A smaller link (the ball's chain): its nine numbers are in {@code c} from {@code k}. */
    public static void small(VertexConsumer buffer, PoseStack.Pose pose, float[] c, int k, float scale, int tile, int light) {
        float tx = c[k + 3], ty = c[k + 4], tz = c[k + 5];
        float ux = c[k + 6], uy = c[k + 7], uz = c[k + 8];
        float wx = ty * uz - tz * uy;
        float wy = tz * ux - tx * uz;
        float wz = tx * uy - ty * ux;
        for (int f = 0; f < FACES.length; f += 8) {
            float t = FACES[f] * scale;
            float u = FACES[f + 1] * scale;
            float w = FACES[f + 2] * scale;
            float nt = FACES[f + 5];
            float nu = FACES[f + 6];
            float nw = FACES[f + 7];
            buffer.addVertex(pose, c[k] + tx * t + ux * u + wx * w, c[k + 1] + ty * t + uy * u + wy * w, c[k + 2] + tz * t + uz * u + wz * w)
                    .setColor(-1)
                    .setUv((tile * 8.0F + Math.max(0.04F, Math.min(7.96F, FACES[f + 3]))) / 64.0F, FACES[f + 4] / 8.0F)
                    .setOverlay(OverlayTexture.NO_OVERLAY)
                    .setLight(light)
                    .setNormal(pose, tx * nt + ux * nu + wx * nw, ty * nt + uy * nu + wy * nw, tz * nt + uz * nu + wz * nw);
        }
    }

    /** A steady number between 0 and 1 for each link. */
    public static float hash(int a, int b) {
        int h = a * 374761393 + b * 668265263;
        h = (h ^ (h >>> 13)) * 1274126177;
        return ((h ^ (h >>> 16)) & 0xFFFF) / 65535.0F;
    }
}
