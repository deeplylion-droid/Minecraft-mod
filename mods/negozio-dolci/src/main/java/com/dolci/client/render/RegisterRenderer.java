package com.dolci.client.render;

import com.dolci.money.Money;
import com.dolci.shop.CashRegisterBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;

/**
 * The cash register's moving parts: the drawer that shoots out towards the seller, and the total on the
 * little sign on top (on both sides), rolling up to the new number like an old counter.
 */
public class RegisterRenderer implements BlockEntityRenderer<CashRegisterBlockEntity> {
    /** The sign on top: its centre and its two faces, in pixels of the model (customers on the north side). */
    private static final float SIGN_Y = 15.0F;
    private static final float SIGN_FRONT = 6.45F;
    private static final float SIGN_BACK = 7.55F;
    private static final float SIGN_WIDTH = 12.0F;
    private static final float SIGN_HEIGHT = 5.0F;

    private final Font font;

    public RegisterRenderer(BlockEntityRendererProvider.Context context) {
        this.font = context.getFont();
    }

    @Override
    public void render(CashRegisterBlockEntity be, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (be.getLevel() == null) {
            return;
        }
        Direction facing = be.getBlockState().hasProperty(HorizontalDirectionalBlock.FACING)
                ? be.getBlockState().getValue(HorizontalDirectionalBlock.FACING) : Direction.NORTH;
        float t = be.getLevel().getGameTime() - be.openedAt() + partial;
        float open;
        if (t < 0 || t > CashRegisterBlockEntity.DRAWER_TICKS) {
            open = 0.0F;
        } else if (t < 3) {
            open = t / 3.0F;
        } else if (t < 8) {
            open = 1.0F + 0.08F * Mth.sin((t - 3) * 2.5F) * (8 - t) / 5.0F;
        } else if (t < CashRegisterBlockEntity.DRAWER_TICKS - 8) {
            open = 1.0F;
        } else {
            open = (CashRegisterBlockEntity.DRAWER_TICKS - t) / 8.0F;
        }
        pose.pushPose();
        pose.translate(0.5, 0.0, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(180.0F - facing.toYRot()));
        pose.translate(-0.5, 0.0, -0.5);
        pose.pushPose();
        pose.translate(0.0, 0.0, open * 5.0 / 16.0);
        Models.render(Models.REGISTER_DRAWER, pose, buffers, light);
        pose.popPose();
        // the number rolls towards the total
        long total = be.total();
        if (be.shown < 0) {
            be.shown = total;
        }
        double diff = total - be.shown;
        be.shown += Math.abs(diff) < 0.5 ? diff : diff * 0.12;
        String text = Money.format(Math.round(be.shown));
        sign(pose, buffers, text, SIGN_FRONT, true);
        sign(pose, buffers, text, SIGN_BACK, false);
        pose.popPose();
    }

    private void sign(PoseStack pose, MultiBufferSource buffers, String text, float z, boolean front) {
        int w = font.width(text);
        float scale = Math.min((SIGN_WIDTH - 1.5F) / 16.0F / Math.max(1, w), (SIGN_HEIGHT - 1.6F) / 16.0F / 8.0F);
        pose.pushPose();
        pose.translate(0.5, SIGN_Y / 16.0, z / 16.0 + (front ? -0.004 : 0.004));
        if (front) {
            pose.mulPose(Axis.YP.rotationDegrees(180.0F));
        }
        pose.scale(scale, -scale, scale);
        font.drawInBatch(text, -w / 2.0F, -3.5F, 0xFFFFC23A, false, pose.last().pose(), buffers, Font.DisplayMode.POLYGON_OFFSET, 0,
                LightTexture.FULL_BRIGHT);
        pose.popPose();
    }
}
