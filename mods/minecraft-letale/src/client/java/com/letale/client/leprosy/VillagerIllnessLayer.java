package com.letale.client.leprosy;

import com.letale.Letale;
import com.letale.client.render.States;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.npc.VillagerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.VillagerRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;

/** The villagers with a cold have a red nose; the village kids with chickenpox are covered in spots. */
public final class VillagerIllnessLayer extends RenderLayer<VillagerRenderState, VillagerModel> {
    private static final Identifier COLD = Letale.id("textures/entity/villager/cold.png");
    private static final Identifier COLD_BABY = Letale.id("textures/entity/villager/cold_baby.png");
    private static final Identifier POX_BABY = Letale.id("textures/entity/villager/pox_baby.png");

    public VillagerIllnessLayer(RenderLayerParent<VillagerRenderState, VillagerModel> parent) {
        super(parent);
    }

    @Override
    public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, VillagerRenderState state, float yRot, float xRot) {
        if (state.isInvisible) {
            return;
        }
        int overlay = LivingEntityRenderer.getOverlayCoords(state, 0.0F);
        if (States.is(state, States.VILLAGER_COLD)) {
            collector.submitModel(this.getParentModel(), state, poseStack, RenderTypes.entityTranslucent(state.isBaby ? COLD_BABY : COLD), light,
                    overlay, -1, null, EntityRenderState.NO_OUTLINE);
        }
        if (state.isBaby && States.is(state, States.VILLAGER_POX)) {
            collector.submitModel(this.getParentModel(), state, poseStack, RenderTypes.entityTranslucent(POX_BABY), light, overlay, -1, null,
                    EntityRenderState.NO_OUTLINE);
        }
    }
}
