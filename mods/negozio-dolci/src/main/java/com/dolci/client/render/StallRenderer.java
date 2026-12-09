package com.dolci.client.render;

import com.dolci.npc.RivalStall;
import com.dolci.registry.ModItems;
import com.dolci.sweet.Sweet;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/**
 * The rival's stall. The models are drawn at half size and doubled here (block models cannot be bigger than
 * three blocks). It unfolds: the counter springs up, the poles grow, the striped awning swings open, the sign flips
 * up; punches make it wobble.
 */
public class StallRenderer extends EntityRenderer<RivalStall> {
    private final ItemRenderer items;
    private final Font font;

    public StallRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.items = context.getItemRenderer();
        this.font = context.getFont();
        this.shadowRadius = 1.4F;
    }

    @Override
    public ResourceLocation getTextureLocation(RivalStall stall) {
        return TextureAtlas.LOCATION_BLOCKS;
    }

    private static float spring(float t) {
        if (t <= 0) {
            return 0.0F;
        }
        if (t >= 1) {
            return 1.0F;
        }
        return (float) (1.0 - Math.pow(2, -9 * t) * Math.cos(t * 8.5));
    }

    private static float part(float p, float from, float to) {
        return Mth.clamp((p - from) / (to - from), 0.0F, 1.0F);
    }

    @Override
    public void render(RivalStall stall, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        float p = stall.openness(partial);
        if (p <= 0.0F) {
            return;
        }
        boolean closing = stall.closing();
        float now = stall.level().getGameTime() + partial;
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(180.0F - stall.getYRot()));
        float hit = now - stall.hitTime();
        if (hit >= 0 && hit < 14) {
            float k = (14 - hit) / 14.0F;
            pose.mulPose(Axis.ZP.rotationDegrees(Mth.sin(hit * 1.9F) * 4.0F * k));
            pose.mulPose(Axis.XP.rotationDegrees(Mth.cos(hit * 1.6F) * 2.0F * k));
        }
        if (closing && stall.broken()) {
            // it collapses: falls apart sideways into the ground
            float c = 1.0F - p;
            pose.translate(0.0, -0.6 * c, 0.0);
            pose.mulPose(Axis.ZP.rotationDegrees(18.0F * c));
        }
        pose.scale(2.0F, 2.0F, 2.0F);
        // the counter springs up from the ground
        float counter = closing ? part(p, 0.0F, 0.5F) : spring(part(p, 0.0F, 0.35F));
        pose.pushPose();
        pose.scale(1.0F, Math.max(0.001F, counter), 1.0F);
        Models.render(Models.STALL_COUNTER, pose, buffers, light);
        pose.popPose();
        // the poles grow
        float poles = closing ? part(p, 0.2F, 0.7F) : spring(part(p, 0.15F, 0.5F));
        pose.pushPose();
        pose.scale(1.0F, Math.max(0.001F, poles), 1.0F);
        Models.render(Models.STALL_POLES, pose, buffers, light);
        pose.popPose();
        // the awning swings from hanging down to open
        float awning = closing ? part(p, 0.4F, 1.0F) : spring(part(p, 0.4F, 0.8F));
        if (poles > 0.6F) {
            pose.pushPose();
            pose.translate(0.0, 21.0 / 16.0 * poles, 5.5 / 16.0);
            pose.mulPose(Axis.XP.rotationDegrees(Mth.lerp(awning, -88.0F, -14.0F)));
            Models.render(Models.STALL_AWNING, pose, buffers, light);
            pose.popPose();
        }
        // the sign flips up and shows the shop's name
        float sign = closing ? part(p, 0.6F, 1.0F) : spring(part(p, 0.7F, 1.0F));
        if (sign > 0.01F) {
            pose.pushPose();
            pose.translate(0.0, 17.0 / 16.0 * poles, -8.5 / 16.0);
            pose.mulPose(Axis.XP.rotationDegrees(Mth.lerp(sign, 90.0F, 0.0F)));
            Models.render(Models.STALL_SIGN, pose, buffers, light);
            text(stall, pose, buffers, now);
            pose.popPose();
        }
        // sweets on the counter
        if (counter > 0.9F && !closing) {
            Sweet[] show = {Sweet.BALLOON, Sweet.DANCE, Sweet.LOVE, Sweet.JUMP};
            for (int i = 0; i < show.length; i++) {
                pose.pushPose();
                pose.translate((-7.5 + i * 5.0) / 16.0, 9.5 / 16.0 + 0.17, -3.0 / 16.0);
                pose.mulPose(Axis.YP.rotationDegrees(now * 2.0F + i * 90.0F));
                pose.scale(0.32F, 0.32F, 0.32F);
                items.renderStatic(new ItemStack(ModItems.sweet(show[i])), ItemDisplayContext.FIXED, light, OverlayTexture.NO_OVERLAY, pose,
                        buffers, stall.level(), stall.getId() + i);
                pose.popPose();
            }
        }
        pose.popPose();
        super.render(stall, yaw, partial, pose, buffers, light);
    }

    /** The name on the front of the sign (the board is 20 × 5 units, its face at z = -0.5). */
    private void text(RivalStall stall, PoseStack pose, MultiBufferSource buffers, float now) {
        String name = stall.shopName();
        int w = font.width(name);
        float maxW = 18.0F / 16.0F;
        float scale = Math.min(maxW / Math.max(1, w), (3.0F / 16.0F) / 8.0F);
        pose.pushPose();
        pose.translate(0.0, 3.1 / 16.0, -0.52 / 16.0);
        pose.mulPose(Axis.YP.rotationDegrees(180.0F));
        pose.scale(scale, -scale, scale);
        font.drawInBatch(name, -w / 2.0F, -4.0F, 0xFFC2185B, false, pose.last().pose(), buffers, Font.DisplayMode.POLYGON_OFFSET, 0,
                LightTexture.FULL_BRIGHT);
        pose.popPose();
        String sale = "SCONTI!";
        int sw = font.width(sale);
        float s2 = (1.4F / 16.0F) / 8.0F;
        pose.pushPose();
        pose.translate(0.0, 0.95 / 16.0, -0.52 / 16.0);
        pose.mulPose(Axis.YP.rotationDegrees(180.0F));
        pose.mulPose(Axis.ZP.rotationDegrees(Mth.sin(now * 0.3F) * 3.0F));
        pose.scale(s2, -s2, s2);
        font.drawInBatch(sale, -sw / 2.0F, -4.0F, 0xFFE53935, false, pose.last().pose(), buffers, Font.DisplayMode.POLYGON_OFFSET, 0,
                LightTexture.FULL_BRIGHT);
        pose.popPose();
    }

    @Override
    protected boolean shouldShowName(RivalStall stall) {
        return false;
    }
}
