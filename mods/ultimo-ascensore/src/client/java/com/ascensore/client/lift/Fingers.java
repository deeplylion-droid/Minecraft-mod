package com.ascensore.client.lift;

import com.ascensore.lift.Layout;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.util.Mth;

/** Long grey fingers around the edges of the two halves of the door, while something pulls them open. */
final class Fingers {
    private Fingers() {
    }

    /** A hand: which half (+1 on the left of who looks), how high, how many fingers. */
    private static final double[][] HANDS = {{1, 1.72, 4}, {-1, 1.50, 4}, {1, 0.62, 4}, {-1, 0.86, 4}};
    private static final double THICK = 0.085;

    static void draw(PoseStack.Pose pose, VertexConsumer b, double gap, int light, float time) {
        for (int h = 0; h < HANDS.length; h++) {
            double s = HANDS[h][0];
            double edge = Layout.MID + s * gap;
            for (int i = 0; i < HANDS[h][2]; i++) {
                // each finger trembles for its own sake, and is a little longer or shorter than the next
                double tremble = 0.006 * Mth.sin(time * 1.9F + h * 2.1F + i * 1.3F);
                double y = Layout.FLOOR + HANDS[h][1] - i * 0.118 + tremble;
                double reach = 0.34 + 0.07 * Mth.sin(i * 2.4F + h * 1.7F) + 0.012 * Mth.sin(time * 1.3F + i + h);
                double z = Layout.DOOR_Z - Layout.DOOR_THICK / 2.0;
                float v = (h * 4 + i) % 8 / 8.0F;
                // around the edge, then two joints on the face of the door that looks into the lift
                box(pose, b, edge - s * 0.07, edge + s * 0.002, y, z - 0.065, Layout.DOOR_Z + Layout.DOOR_THICK / 2.0, v, light, 0.0F, 0.25F);
                double knuckle = edge + s * reach * 0.52;
                box(pose, b, edge - s * 0.07, knuckle, y, z - 0.085, z - 0.004, v, light, 0.25F, 0.62F);
                box(pose, b, knuckle - s * 0.012, edge + s * reach, y - 0.012, z - 0.066, z - 0.003, v, light, 0.62F, 1.0F);
            }
        }
    }

    /** A piece of finger along x, {@link #THICK} high, its picture from u0 (at xa) to u1 (at xb). */
    private static void box(PoseStack.Pose pose, VertexConsumer b, double xa, double xb, double y, double z0, double z1, float v, int light, float u0, float u1) {
        double lo = y - THICK / 2.0;
        double hi = y + THICK / 2.0;
        float v0 = v + 0.01F;
        float v1 = v + 0.115F;
        float s = xb > xa ? 1.0F : -1.0F;
        Quads.quad(pose, b, xa, hi, z0, xa, lo, z0, xb, lo, z0, xb, hi, z0, u0, v0, u1, v1, 0.0F, 0.0F, -1.0F, light, Quads.WHITE);
        Quads.quad(pose, b, xa, hi, z0, xa, hi, z1, xb, hi, z1, xb, hi, z0, u0, v0, u1, v0 + 0.03F, 0.0F, 1.0F, 0.0F, light, Quads.WHITE);
        Quads.quad(pose, b, xa, lo, z0, xa, lo, z1, xb, lo, z1, xb, lo, z0, u0, v1 - 0.03F, u1, v1, 0.0F, -1.0F, 0.0F, light, 0xFF8C8C8C);
        Quads.quad(pose, b, xb, hi, z0, xb, lo, z0, xb, lo, z1, xb, hi, z1, u1 - 0.03F, v0, u1, v1, s, 0.0F, 0.0F, light, 0xFFB0B0B0);
        Quads.quad(pose, b, xa, hi, z0, xa, lo, z0, xa, lo, z1, xa, hi, z1, u0, v0, u0 + 0.03F, v1, -s, 0.0F, 0.0F, light, 0xFFB0B0B0);
    }
}
