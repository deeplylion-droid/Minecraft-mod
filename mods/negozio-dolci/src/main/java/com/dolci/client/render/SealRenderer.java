package com.dolci.client.render;

import com.dolci.DolciMod;
import com.dolci.npc.Seal;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/** The inspector's seals: a stamped paper strip, or two crossed tapes over the door. */
public class SealRenderer extends EntityRenderer<Seal> {
    private static final ResourceLocation STAMP = DolciMod.id("textures/entity/seal_stamp.png");
    private static final ResourceLocation TAPE = DolciMod.id("textures/entity/seal_tape.png");

    public SealRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public ResourceLocation getTextureLocation(Seal seal) {
        return seal.kind() == Seal.TAPE ? TAPE : STAMP;
    }

    @Override
    public void render(Seal seal, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        float age = seal.level().getGameTime() - seal.placedAt() + partial;
        pose.pushPose();
        pose.translate(0.0, seal.getBbHeight() / 2.0, 0.0);
        pose.mulPose(Axis.YP.rotationDegrees(-seal.face().toYRot()));
        VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(getTextureLocation(seal)));
        if (seal.kind() == Seal.TAPE) {
            float unroll = Mth.clamp(age / 10.0F, 0.0F, 1.0F);
            for (int i = 0; i < 2; i++) {
                pose.pushPose();
                pose.translate(0.0, 0.0, 0.01 * i);
                pose.mulPose(Axis.ZP.rotationDegrees(i == 0 ? 34.0F : -34.0F));
                float half = 1.05F * unroll;
                quad(vc, pose, -half, -0.12F, half, 0.12F, 0.0F, 0.0F, unroll, 1.0F, light);
                pose.popPose();
            }
        } else {
            float slam = age < 5 ? 1.0F + (5 - age) * 0.18F : 1.0F;
            pose.scale(slam, slam, slam);
            long seed = seal.getUUID().getLeastSignificantBits();
            pose.mulPose(Axis.ZP.rotationDegrees((seed % 13) - 6.0F));
            quad(vc, pose, -0.3F, -0.2F, 0.3F, 0.2F, 0.0F, 0.0F, 1.0F, 1.0F, light);
        }
        pose.popPose();
        super.render(seal, yaw, partial, pose, buffers, light);
    }

    /** A quad in the local XY plane facing +Z (both sides drawn). */
    private static void quad(VertexConsumer vc, PoseStack pose, float x0, float y0, float x1, float y1, float u0, float v0, float u1, float v1,
            int light) {
        Matrix4f m = pose.last().pose();
        Matrix3f n = pose.last().normal();
        vertex(vc, m, n, x0, y0, u1, v1, light);
        vertex(vc, m, n, x1, y0, u0, v1, light);
        vertex(vc, m, n, x1, y1, u0, v0, light);
        vertex(vc, m, n, x0, y1, u1, v0, light);
    }

    private static void vertex(VertexConsumer vc, Matrix4f m, Matrix3f n, float x, float y, float u, float v, int light) {
        vc.vertex(m, x, y, 0.0F).color(255, 255, 255, 255).uv(u, v).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light)
                .normal(n, 0.0F, 0.0F, 1.0F).endVertex();
    }

    @Override
    protected boolean shouldShowName(Seal seal) {
        return false;
    }
}
