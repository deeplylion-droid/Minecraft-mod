package com.dolci.client.render;

import com.dolci.DolciMod;
import com.dolci.deco.ShopSignBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * The shop sign: a painted board in a frame, as wide as its text needs (one to four blocks), hung on the wall
 * the block is on, with chasing light bulbs if they are switched on.
 */
public class ShopSignRenderer implements BlockEntityRenderer<ShopSignBlockEntity> {
    private static final ResourceLocation TEXTURE = DolciMod.id("textures/entity/shop_sign.png");
    private static final float TEX_W = 64.0F;
    private static final float TEX_H = 32.0F;
    private static final float[] WOOD = {0, 0, 16, 16};
    private static final float[] PAINT = {16, 0, 32, 16};
    private static final float[] METAL = {32, 0, 48, 16};
    private static final float[] BULB = {48, 0, 64, 16};
    private static final float[] CANDY = {0, 16, 16, 32};
    private static final float[] NEON = {16, 16, 32, 32};

    private static final float PX = 1.0F / 16.0F;
    /** Board: bottom, top, the wall behind it and its painted front (local z, wall at -0.5). */
    private static final float BOTTOM = 2 * PX;
    private static final float TOP = 14 * PX;
    private static final float BACK = -0.5F + 0.4F * PX;
    private static final float PAINT_Z = -0.5F + 2.0F * PX;
    private static final float FRAME_Z = -0.5F + 2.6F * PX;
    private static final float BORDER = 1.5F * PX;
    private static final float MARGIN = 2.5F * PX;
    private static final float MAX_WIDTH = 4.0F;
    /** Text size: blocks per font pixel, before it is shrunk to fit. */
    private static final float TEXT_SCALE = 0.045F;

    private final Font font;

    public ShopSignRenderer(BlockEntityRendererProvider.Context context) {
        this.font = context.getFont();
    }

    /** How wide the board is for this text, in blocks (to a whole pixel, at least one block). */
    public static float width(Font font, String text) {
        float w = font.width(label(text)) * TEXT_SCALE + 2 * (BORDER + MARGIN);
        w = Mth.clamp(w, 1.0F, MAX_WIDTH);
        return Mth.ceil(w * 8.0F) / 8.0F;
    }

    public static Component label(String text) {
        return Component.literal(text).withStyle(ChatFormatting.BOLD);
    }

    @Override
    public void render(ShopSignBlockEntity be, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        Direction facing = be.getBlockState().hasProperty(HorizontalDirectionalBlock.FACING)
                ? be.getBlockState().getValue(HorizontalDirectionalBlock.FACING) : Direction.NORTH;
        int style = be.style();
        String text = be.text();
        float w = width(font, text);
        float time = be.getLevel() == null ? 0 : be.getLevel().getGameTime() + partial;

        pose.pushPose();
        pose.translate(0.5, 0.0, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(-facing.toYRot()));
        VertexConsumer vc = buffers.getBuffer(RenderType.entityCutout(TEXTURE));
        PoseStack.Pose p = pose.last();
        float x0 = -w / 2;
        float x1 = w / 2;
        // the board, with its painted face
        int frameKind = SignStyles.of(SignStyles.FRAME_KIND, style);
        box(p, vc, x0 + BORDER * 0.5F, BOTTOM + BORDER * 0.5F, BACK, x1 - BORDER * 0.5F, TOP - BORDER * 0.5F, PAINT_Z - 0.01F, WOOD,
                0xFFB0835A, light, false);
        quadTiled(p, vc, x0 + BORDER, BOTTOM + BORDER, PAINT_Z, x1 - x0 - 2 * BORDER, TOP - BOTTOM - 2 * BORDER, PAINT,
                SignStyles.of(SignStyles.PAINT, style), light);
        // the frame around it
        float[] frameTex = frameKind == SignStyles.CANDY ? CANDY : frameKind == SignStyles.NEON ? NEON : WOOD;
        int frameColor = SignStyles.of(SignStyles.FRAME, style);
        int frameLight = frameKind == SignStyles.NEON && be.bulbs() ? LightTexture.FULL_BRIGHT : light;
        box(p, vc, x0, TOP - BORDER, BACK, x1, TOP, FRAME_Z, frameTex, frameColor, frameLight, true);
        box(p, vc, x0, BOTTOM, BACK, x1, BOTTOM + BORDER, FRAME_Z, frameTex, frameColor, frameLight, true);
        box(p, vc, x0, BOTTOM + BORDER, BACK, x0 + BORDER, TOP - BORDER, FRAME_Z, frameTex, frameColor, frameLight, true);
        box(p, vc, x1 - BORDER, BOTTOM + BORDER, BACK, x1, TOP - BORDER, FRAME_Z, frameTex, frameColor, frameLight, true);
        // two little iron brackets holding it to the wall
        for (float bx : new float[] {x0 + 0.18F, x1 - 0.18F - PX}) {
            box(p, vc, bx, TOP - 0.5F * PX, -0.5F, bx + PX, TOP + 1.5F * PX, FRAME_Z - PX, METAL, 0xFFFFFFFF, light, true);
        }
        if (be.bulbs()) {
            bulbs(p, vc, x0, x1, time, light);
        }
        // the name
        if (!text.isEmpty()) {
            Component label = label(text);
            int tw = font.width(label);
            float room = w - 2 * (BORDER + MARGIN);
            float s = Math.min(TEXT_SCALE, room / Math.max(1, tw));
            int textLight = be.bulbs() ? LightTexture.FULL_BRIGHT : light;
            float midY = (BOTTOM + TOP) / 2;
            pose.pushPose();
            pose.translate(0.0, midY, PAINT_Z + 0.004);
            pose.scale(s, -s, s);
            Matrix4f m = pose.last().pose();
            if (frameKind == SignStyles.NEON) {
                font.drawInBatch8xOutline(label.getVisualOrderText(), -tw / 2.0F, -4.0F, SignStyles.of(SignStyles.TEXT, style),
                        SignStyles.of(SignStyles.SHADOW, style), m, buffers, textLight);
            } else {
                font.drawInBatch(label, -tw / 2.0F + 0.9F, -3.1F, SignStyles.of(SignStyles.SHADOW, style), false, m, buffers,
                        Font.DisplayMode.POLYGON_OFFSET, 0, textLight);
                pose.translate(0.0, 0.0, 0.15);
                font.drawInBatch(label, -tw / 2.0F, -4.0F, SignStyles.of(SignStyles.TEXT, style), false, pose.last().pose(), buffers,
                        Font.DisplayMode.POLYGON_OFFSET, 0, textLight);
            }
            pose.popPose();
        }
        pose.popPose();
    }

    /** Bulbs all around the frame; a wave of dark ones runs around them. */
    private static void bulbs(PoseStack.Pose p, VertexConsumer vc, float x0, float x1, float time, int light) {
        float size = 1.4F * PX;
        float z0 = FRAME_Z - 0.2F * PX;
        float z1 = FRAME_Z + 0.9F * PX;
        int i = 0;
        int step = (int) (time / 4.0F);
        float y = TOP - BORDER / 2;
        int n = Math.max(3, Math.round((x1 - x0) / 0.25F));
        // top row left to right, bottom row right to left: one loop around the board
        for (int k = 0; k <= n; k++) {
            float x = Mth.lerp(k / (float) n, x0 + BORDER / 2, x1 - BORDER / 2);
            bulb(p, vc, x, y, size, z0, z1, (i++ + step) % 3 != 0, light);
        }
        y = BOTTOM + BORDER / 2;
        for (int k = n; k >= 0; k--) {
            float x = Mth.lerp(k / (float) n, x0 + BORDER / 2, x1 - BORDER / 2);
            bulb(p, vc, x, y, size, z0, z1, (i++ + step) % 3 != 0, light);
        }
    }

    private static void bulb(PoseStack.Pose p, VertexConsumer vc, float x, float y, float size, float z0, float z1, boolean lit, int light) {
        int color = lit ? 0xFFFFF0B0 : 0xFF8A7B5E;
        box(p, vc, x - size / 2, y - size / 2, z0, x + size / 2, y + size / 2, z1, BULB, color, lit ? LightTexture.FULL_BRIGHT : light, true);
    }

    /** A box; the face against the wall (−Z) is drawn only if asked. Long faces repeat the texture once per block. */
    private static void box(PoseStack.Pose p, VertexConsumer vc, float x0, float y0, float z0, float x1, float y1, float z1, float[] tex,
            int color, int light, boolean back) {
        float dx = x1 - x0;
        float dy = y1 - y0;
        float dz = z1 - z0;
        face(p, vc, x0, y0, z1, dx, 0, 0, 0, dy, 0, 0, 0, 1, tex, color, light);
        if (back) {
            face(p, vc, x1, y0, z0, -dx, 0, 0, 0, dy, 0, 0, 0, -1, tex, color, light);
        }
        face(p, vc, x1, y0, z1, 0, 0, -dz, 0, dy, 0, 1, 0, 0, tex, color, light);
        face(p, vc, x0, y0, z0, 0, 0, dz, 0, dy, 0, -1, 0, 0, tex, color, light);
        face(p, vc, x0, y1, z1, dx, 0, 0, 0, 0, -dz, 0, 1, 0, tex, color, light);
        face(p, vc, x0, y0, z0, dx, 0, 0, 0, 0, dz, 0, -1, 0, tex, color, light);
    }

    private static void quadTiled(PoseStack.Pose p, VertexConsumer vc, float x, float y, float z, float w, float h, float[] tex, int color,
            int light) {
        face(p, vc, x, y, z, w, 0, 0, 0, h, 0, 0, 0, 1, tex, color, light);
    }

    /**
     * A face from (ox, oy, oz) along r (its width) and u (its height), seen from the side of the normal; split in pieces
     * no longer than a block along r so the texture repeats instead of stretching.
     */
    private static void face(PoseStack.Pose p, VertexConsumer vc, float ox, float oy, float oz, float rx, float ry, float rz, float ux,
            float uy, float uz, float nx, float ny, float nz, float[] tex, int color, int light) {
        Matrix4f m = p.pose();
        Matrix3f n = p.normal();
        float len = (float) Math.sqrt(rx * rx + ry * ry + rz * rz);
        int pieces = Math.max(1, Mth.ceil(len - 1.0E-4F));
        float a = (color >>> 24 & 255) / 255.0F;
        float r = (color >> 16 & 255) / 255.0F;
        float g = (color >> 8 & 255) / 255.0F;
        float b = (color & 255) / 255.0F;
        float u0 = tex[0] / TEX_W;
        float v0 = tex[1] / TEX_H;
        float du = (tex[2] - tex[0]) / TEX_W;
        float v1 = tex[3] / TEX_H;
        for (int k = 0; k < pieces; k++) {
            float s0 = k / (float) pieces;
            float s1 = (k + 1) / (float) pieces;
            float segment = len / pieces;
            float uEnd = u0 + du * Math.min(1.0F, segment);
            float ax = ox + rx * s0;
            float ay = oy + ry * s0;
            float az = oz + rz * s0;
            float bx = ox + rx * s1;
            float by = oy + ry * s1;
            float bz = oz + rz * s1;
            vertex(vc, m, n, ax, ay, az, u0, v1, r, g, b, a, light, nx, ny, nz);
            vertex(vc, m, n, bx, by, bz, uEnd, v1, r, g, b, a, light, nx, ny, nz);
            vertex(vc, m, n, bx + ux, by + uy, bz + uz, uEnd, v0, r, g, b, a, light, nx, ny, nz);
            vertex(vc, m, n, ax + ux, ay + uy, az + uz, u0, v0, r, g, b, a, light, nx, ny, nz);
        }
    }

    private static void vertex(VertexConsumer vc, Matrix4f m, Matrix3f n, float x, float y, float z, float u, float v, float r, float g,
            float b, float a, int light, float nx, float ny, float nz) {
        vc.vertex(m, x, y, z).color(r, g, b, a).uv(u, v).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(n, nx, ny, nz)
                .endVertex();
    }
}
