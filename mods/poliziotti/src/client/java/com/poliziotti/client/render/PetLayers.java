package com.poliziotti.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.poliziotti.Poliziotti;
import net.minecraft.client.model.animal.chicken.ChickenModel;
import net.minecraft.client.model.animal.wolf.WolfModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.ChickenRenderState;
import net.minecraft.client.renderer.entity.state.WolfRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.server.packs.resources.ResourceManager;
import org.jspecify.annotations.Nullable;

/** The K9's vest with POLICE on it and the police chicken's little cap. */
public final class PetLayers {
    private PetLayers() {
    }

    private static final RenderType PETS = RenderTypes.entityCutout(Poliziotti.id("textures/entity/police_pets.png"));

    public static class DogVest extends RenderLayer<WolfRenderState, WolfModel> {
        private final @Nullable Piece vest;

        public DogVest(RenderLayerParent<WolfRenderState, WolfModel> parent, ResourceManager manager) {
            super(parent);
            this.vest = Piece.of(BbModel.load(manager, Poliziotti.id("geometry/police_pets.bbmodel")), "dog_vest");
        }

        @Override
        public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, WolfRenderState state, float yRot, float xRot) {
            if (state.isInvisible || state.isBaby) {
                return;
            }
            ModelPart root = this.getParentModel().root();
            Piece.submit(poseStack, collector, root, root.getChild("body"), this.vest, Piece.NONE, PETS, light,
                    LivingEntityRenderer.getOverlayCoords(state, 0.0F));
        }
    }

    public static class ChickenCap extends RenderLayer<ChickenRenderState, ChickenModel> {
        private final @Nullable Piece cap;

        public ChickenCap(RenderLayerParent<ChickenRenderState, ChickenModel> parent, ResourceManager manager) {
            super(parent);
            this.cap = Piece.of(BbModel.load(manager, Poliziotti.id("geometry/police_pets.bbmodel")), "chicken_cap");
        }

        @Override
        public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, ChickenRenderState state, float yRot, float xRot) {
            if (state.isInvisible || state.isBaby) {
                return;
            }
            ModelPart root = this.getParentModel().root();
            if (!root.hasChild("head")) {
                return;
            }
            Piece.submit(poseStack, collector, root, root.getChild("head"), this.cap, Piece.NONE, PETS, light,
                    LivingEntityRenderer.getOverlayCoords(state, 0.0F));
        }
    }
}
