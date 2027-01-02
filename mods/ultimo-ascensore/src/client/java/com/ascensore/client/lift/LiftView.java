package com.ascensore.client.lift;

import com.ascensore.Ascensore;
import com.ascensore.lift.Layout;
import com.ascensore.lift.Phase;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** What of the lift is not made of blocks: the two halves of the door, the number over them, the wall of the shaft that runs by. */
public final class LiftView {
    private LiftView() {
    }

    private static final RenderType DOOR = RenderTypes.entityCutout(Ascensore.id("textures/lift/porta.png"));
    private static final RenderType SHAFT = RenderTypes.entityCutout(Ascensore.id("textures/lift/pozzo.png"));
    private static final RenderType NUMBERS = RenderTypes.eyes(Ascensore.id("textures/lift/numeri.png"));
    private static final RenderType FINGERS = RenderTypes.entityCutout(Ascensore.id("textures/lift/dita.png"));
    private static final double F = Layout.FLOOR;

    /** The wall is there and does not move: under the black of the start, or stopped between two floors. */
    private static boolean still() {
        return ClientLift.phase() == Phase.INTRO || ClientLift.phase() == Phase.STUCK;
    }

    public static void submit(LevelRenderContext context) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || !ClientLift.here()) {
            return;
        }
        float partial = ClientLift.partial();
        Vec3 cam = context.levelState().cameraRenderState.pos;
        if (Math.abs(cam.y - F) > 40.0) {
            return;
        }
        PoseStack ps = context.poseStack();
        ps.pushPose();
        ps.translate(-cam.x, -cam.y, -cam.z);
        SubmitNodeCollector out = context.submitNodeCollector();
        int inside = LightCoordsUtil.getLightCoords(level, new BlockPos(0, Layout.FLOOR + 1, Layout.CABIN_FRONT));
        int outside = LightCoordsUtil.getLightCoords(level, new BlockPos(0, Layout.FLOOR + 1, 1));
        double gap = ClientLift.gap(partial);
        out.submitCustomGeometry(ps, DOOR, (pose, b) -> doors(pose, b, gap, inside, outside));
        if (ClientLift.state().held()) {
            out.submitCustomGeometry(ps, FINGERS, (pose, b) -> Fingers.draw(pose, b, gap, inside, ClientLift.now() + partial));
        }
        if (ClientLift.travelling() || still()) {
            out.submitCustomGeometry(ps, SHAFT, (pose, b) -> shaft(pose, b, partial, inside));
        }
        number(out, ps, partial);
        if (ClientLift.phase() == Phase.HALL || ClientLift.phase() == Phase.FLOOR || ClientLift.phase() == Phase.SHUT) {
            numberOutside(out, ps);
        }
        Decals.submit(out, ps, level, cam);
        ps.popPose();
    }

    // ------------------------------------------------------------------ the doors

    private static void doors(PoseStack.Pose pose, VertexConsumer b, double gap, int in, int out) {
        half(pose, b, Layout.MID + gap, 1.0, in, out);
        half(pose, b, Layout.MID - gap, -1.0, in, out);
    }

    /** One half: from its inner edge {@code x} outwards ({@code s} = which way); the handle is at the inner edge, on both faces. */
    private static void half(PoseStack.Pose pose, VertexConsumer b, double x, double s, int in, int out) {
        double y0 = F + 0.001;
        double y1 = F + Layout.GATE_HIGH - 0.001;
        double z0 = Layout.DOOR_Z - Layout.DOOR_THICK / 2.0;
        double z1 = Layout.DOOR_Z + Layout.DOOR_THICK / 2.0;
        // what has slid into the wall is inside the wall: only the part in the opening is drawn
        double edge = Layout.MID + s * Layout.PANEL;
        double far = s > 0 ? Math.min(edge, x + Layout.PANEL) : Math.max(edge, x - Layout.PANEL);
        float u1 = (float) (Math.abs(far - x) / Layout.PANEL);
        // towards the lift, towards the corridor
        face(pose, b, x, far, y0, y1, z0, 0.0F, u1, -1.0F, in);
        face(pose, b, x, far, y0, y1, z1, 0.0F, u1, 1.0F, out);
        // the inner edge: a strip of the same wood
        float e0 = 1.0F / 48.0F;
        float e1 = 3.0F / 48.0F;
        Quads.quad(pose, b, x, y1, z0, x, y0, z0, x, y0, z1, x, y1, z1, e0, 0.0F, e1, 1.0F, (float) -s, 0.0F, 0.0F, in, Quads.WHITE);
        // the thickness of the glass holes: two bars and the frame seen from inside
        for (double[] w : new double[][]{{3, 11, 20, 27}, {13, 21, 20, 27}, {3, 11, 29, 36}, {13, 21, 29, 36}}) {
            double a = x + s * w[0] / 24.0 * Layout.PANEL;
            double c = x + s * w[1] / 24.0 * Layout.PANEL;
            if (s > 0 ? c > far : c < far) {
                continue;
            }
            double lo = F + w[2] / 16.0;
            double hi = F + w[3] / 16.0;
            float d0 = 1.0F / 24.0F;
            float d1 = 2.0F / 24.0F;
            Quads.quad(pose, b, a, lo, z0, a, lo, z1, c, lo, z1, c, lo, z0, d0, 0.9F, d1, 0.94F, 0.0F, 1.0F, 0.0F, in, Quads.WHITE);
            Quads.quad(pose, b, a, hi, z0, a, hi, z1, c, hi, z1, c, hi, z0, d0, 0.9F, d1, 0.94F, 0.0F, -1.0F, 0.0F, in, 0xFF909090);
            Quads.quad(pose, b, a, hi, z0, a, lo, z0, a, lo, z1, a, hi, z1, d0, 0.3F, d1, 0.44F, (float) s, 0.0F, 0.0F, in, 0xFFC0C0C0);
            Quads.quad(pose, b, c, hi, z0, c, lo, z0, c, lo, z1, c, hi, z1, d0, 0.3F, d1, 0.44F, (float) -s, 0.0F, 0.0F, in, 0xFFC0C0C0);
        }
    }

    private static void face(PoseStack.Pose pose, VertexConsumer b, double xa, double xb, double y0, double y1, double z, float ua, float ub, float n, int light) {
        Quads.quad(pose, b, xa, y1, z, xa, y0, z, xb, y0, z, xb, y1, z, ua, 0.0F, ub, 1.0F, 0.0F, 0.0F, n, light, Quads.WHITE);
    }

    // ------------------------------------------------------------------ the shaft

    /** The wall of the building just outside the doors: it comes from below when the lift leaves and goes away above when it gets there (the other way round going up). */
    private static void shaft(PoseStack.Pose pose, VertexConsumer b, float partial, int light) {
        boolean up = ClientLift.direction() > 0;
        double gone = still() ? 1000.0 : ClientLift.travelled(partial);
        double left = still() ? 1000.0 : ClientLift.toGo(partial);
        double h = Layout.GATE_HIGH;
        // what it covers, from the floor of the lift
        double lo = 0.0;
        double hi = h;
        if (gone < h) {
            if (up) {
                lo = h - gone;
            } else {
                hi = gone;
            }
        }
        if (left < h) {
            if (up) {
                hi = Math.min(hi, left);
            } else {
                lo = Math.max(lo, h - left);
            }
        }
        if (hi <= lo) {
            return;
        }
        double run = gone % 4.0;
        double shift = up ? -run : run;
        double z = Layout.DOOR_Z + 0.62;
        double xl = Layout.MID + Layout.PANEL;
        double xr = Layout.MID - Layout.PANEL;
        // the picture is four blocks high: one piece for each repetition
        int first = Mth.floor((lo - shift) / 4.0);
        int last = Mth.floor((hi - shift - 1.0E-6) / 4.0);
        for (int i = first; i <= last; i++) {
            double base = i * 4.0 + shift;
            double y0 = Math.max(lo, base);
            double y1 = Math.min(hi, base + 4.0);
            if (y1 - y0 < 1.0E-4) {
                continue;
            }
            float v0 = (float) (1.0 - (y1 - base) / 4.0);
            float v1 = (float) (1.0 - (y0 - base) / 4.0);
            Quads.facingLift(pose, b, xl, xr, F + y0, F + y1, z, 0.0F, v0, 1.0F, v1, light, Quads.WHITE);
        }
    }

    // ------------------------------------------------------------------ the number

    private static final double PIXEL = 0.112;

    private static void number(SubmitNodeCollector out, PoseStack ps, float partial) {
        if (ClientLift.phase() == Phase.OFF) {
            return;
        }
        float light = ClientLift.light(partial);
        if (light < 0.05F) {
            return;
        }
        String text = String.valueOf(Math.max(1, ClientLift.shown()));
        int way = ClientLift.direction();
        int c = (int) (255 * Math.max(0.35F, light));
        int color = 0xFF000000 | c << 16 | c << 8 | c;
        double z = Layout.CABIN_FRONT + 1.0 - 0.012;
        double y0 = F + Layout.GATE_HIGH + 0.11;
        int cells = text.length();
        double width = (cells * 6 - 1) * PIXEL;
        boolean arrow = way != 0 && (ClientLift.now() / 6L) % 2L == 0L;
        out.submitCustomGeometry(ps, NUMBERS, (pose, b) -> {
            double left = Layout.MID + width / 2.0;
            for (int i = 0; i < cells; i++) {
                glyph(pose, b, text.charAt(i) - '0', left - i * 6 * PIXEL, y0, z, PIXEL, color);
            }
            if (arrow) {
                glyph(pose, b, way < 0 ? 10 : 11, Layout.MID + width / 2.0 + 6.5 * PIXEL, y0 + PIXEL, z, PIXEL * 0.72, color);
            }
        });
    }

    /** The same number for who is in the corridor and looks back: that is where he has to run, and at the ground floor it is how everybody sees the lift go up again. */
    private static void numberOutside(SubmitNodeCollector out, PoseStack ps) {
        String text = String.valueOf(Math.max(1, ClientLift.shown()));
        double px = 0.1;
        double width = (text.length() * 6 - 1) * px;
        double z = 1.0 + 0.012;
        double y0 = F + Layout.GATE_HIGH + 0.15;
        out.submitCustomGeometry(ps, NUMBERS, (pose, b) -> {
            for (int i = 0; i < text.length(); i++) {
                int g = text.charAt(i) - '0';
                double x = Layout.MID - width / 2.0 + i * 6 * px;
                float u0 = (g * 8 + 1) / 128.0F;
                float u1 = (g * 8 + 6) / 128.0F;
                Quads.quad(pose, b, x, y0 + 7.0 * px, z, x, y0, z, x + 5.0 * px, y0, z, x + 5.0 * px, y0 + 7.0 * px, z, u0, 4.0F / 16.0F, u1, 11.0F / 16.0F, 0.0F, 0.0F, 1.0F,
                        LightCoordsUtil.FULL_BRIGHT, Quads.WHITE);
            }
        });
    }

    /** One of the signs of the picture (5 x 7 in cells of 8 x 16). */
    private static void glyph(PoseStack.Pose pose, VertexConsumer b, int i, double left, double y0, double z, double px, int color) {
        float u0 = (i * 8 + 1) / 128.0F;
        float u1 = (i * 8 + 6) / 128.0F;
        Quads.facingLift(pose, b, left, left - 5.0 * px, y0, y0 + 7.0 * px, z, u0, 4.0F / 16.0F, u1, 11.0F / 16.0F, LightCoordsUtil.FULL_BRIGHT, color);
    }
}
