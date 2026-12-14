package com.tsunami.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.tsunami.Tsunami;
import com.tsunami.item.ModItems;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import org.jspecify.annotations.Nullable;

/**
 * The Elemental Crown on the head of whoever wears it: the model {@code geometry/corona_elementale.bbmodel}
 * (bone {@code crown}, pivot at the neck like the head of the player model) with its glowing gems.
 * The armour layer of vanilla draws nothing for it (the equipment texture is transparent).
 */
public final class CrownLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    private static final Identifier TEXTURE = Tsunami.id("textures/entity/corona_elementale.png");
    private static final Identifier GLOW = Tsunami.id("textures/entity/corona_elementale_glow.png");

    private final @Nullable ModelPart crown;

    public CrownLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent, ResourceManager manager) {
        super(parent);
        ModelPart part = null;
        try {
            part = BbModel.load(manager, Tsunami.id("geometry/corona_elementale.bbmodel")).bone("crown");
        } catch (RuntimeException e) {
            Tsunami.LOG.error("The crown model is missing: the crown is not drawn on the head", e);
        }
        this.crown = part;
    }

    @Override
    public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, AvatarRenderState state, float yRot, float xRot) {
        if (this.crown == null || state.isInvisible || !state.headEquipment.is(ModItems.CORONA_ELEMENTALE)) {
            return;
        }
        int overlay = LivingEntityRenderer.getOverlayCoords(state, 0.0F);
        poseStack.pushPose();
        this.getParentModel().head.translateAndRotate(poseStack);
        collector.submitModelPart(this.crown, poseStack, RenderTypes.entityCutout(TEXTURE), light, overlay, null);
        collector.submitModelPart(this.crown, poseStack, RenderTypes.eyes(GLOW), light, overlay, null);
        poseStack.popPose();
    }
}
