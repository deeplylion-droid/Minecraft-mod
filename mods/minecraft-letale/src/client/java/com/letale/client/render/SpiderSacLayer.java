package com.letale.client.render;

import com.letale.Letale;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.monster.spider.SpiderModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;

/** The egg sac on the back of every grown spider: it throbs, and when she dies it bursts. */
public final class SpiderSacLayer extends RenderLayer<LivingEntityRenderState, SpiderModel> {
    private static final Identifier TEXTURE = Letale.id("textures/entity/egg_sac.png");
    private static @Nullable Piece piece;
    private static boolean tried;

    public SpiderSacLayer(RenderLayerParent<LivingEntityRenderState, SpiderModel> parent) {
        super(parent);
    }

    private static @Nullable Piece piece() {
        if (!tried) {
            tried = true;
            BbModel bb = Models.sac();
            piece = bb == null ? null : Piece.of(bb, "egg_sac");
        }
        return piece;
    }

    @Override
    public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, LivingEntityRenderState state, float yRot, float xRot) {
        if (state.isInvisible || !States.is(state, States.SAC)) {
            return;
        }
        Piece p = piece();
        if (p == null) {
            return;
        }
        ModelPart root = this.getParentModel().root();
        ModelPart abdomen = root.getChild("body1");
        float beat = Mth.sin(state.ageInTicks * 0.16F);
        float k = 1.0F + 0.035F * beat;
        poseStack.pushPose();
        root.translateAndRotate(poseStack);
        abdomen.translateAndRotate(poseStack);
        poseStack.scale(k, 1.0F + 0.05F * beat, k);
        collector.submitModel(p, Piece.NONE, poseStack, RenderTypes.entityCutout(TEXTURE), light, LivingEntityRenderer.getOverlayCoords(state, 0.0F),
                state.outlineColor);
        poseStack.popPose();
    }
}
