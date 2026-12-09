package com.dolci.client.render;

import com.dolci.deco.ShowcaseBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/** The sweets in the showcase, turning slowly on their two shelves. */
public class ShowcaseRenderer implements BlockEntityRenderer<ShowcaseBlockEntity> {
    /** Centres of the six sweets, in pixels: three on the floor of the case, three on the glass shelf. */
    private static final float[][] SPOTS = {
        {4.2F, 5.0F, 6.0F}, {8.0F, 5.0F, 9.5F}, {11.8F, 5.0F, 6.0F},
        {4.2F, 12.0F, 9.5F}, {8.0F, 12.0F, 6.0F}, {11.8F, 12.0F, 9.5F},
    };
    private final ItemRenderer items;

    public ShowcaseRenderer(BlockEntityRendererProvider.Context context) {
        this.items = context.getItemRenderer();
    }

    @Override
    public void render(ShowcaseBlockEntity be, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (be.getLevel() == null) {
            return;
        }
        float time = be.getLevel().getGameTime() + partial;
        for (int i = 0; i < ShowcaseBlockEntity.SIZE; i++) {
            ItemStack stack = be.items().get(i);
            if (stack.isEmpty()) {
                continue;
            }
            float[] s = SPOTS[i];
            pose.pushPose();
            pose.translate(s[0] / 16.0, s[1] / 16.0, s[2] / 16.0);
            pose.mulPose(Axis.YP.rotationDegrees(time * 1.5F + i * 60.0F));
            pose.scale(0.34F, 0.34F, 0.34F);
            items.renderStatic(stack, ItemDisplayContext.FIXED, light, OverlayTexture.NO_OVERLAY, pose, buffers, be.getLevel(),
                    (int) be.getBlockPos().asLong() + i);
            pose.popPose();
        }
    }
}
