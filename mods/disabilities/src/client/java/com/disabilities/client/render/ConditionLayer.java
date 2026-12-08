package com.disabilities.client.render;

import com.disabilities.Disabilities;
import com.disabilities.condition.Condition;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.PlayerModelType;

/**
 * Draws the visible aids on players: glasses, eye patch, hearing aids, wheelchair, crutches, crossed
 * eyes, ear defenders, the hump, the alien glove, and the wounds an analgesic player does not feel.
 */
public class ConditionLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    public ConditionLayer(RenderLayerParent<AvatarRenderState, PlayerModel> renderer) {
        super(renderer);
    }

    @Override
    public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, AvatarRenderState state, float yRot, float xRot) {
        Visuals v = state.getData(Visuals.KEY);
        if (v == null || state.isInvisible || state.isSpectator) {
            return;
        }
        int overlay = LivingEntityRenderer.getOverlayCoords(state, 0.0F);

        String glasses = v.has(Condition.BLIND) ? Accessories.DARK_GLASSES
                : v.has(Condition.MYOPIA) ? Accessories.THICK_GLASSES
                : v.has(Condition.ACHROMATOPSIA) ? Accessories.TINTED_GLASSES : null;
        boolean patch = v.has(Condition.ONE_EYE);
        boolean aids = v.has(Condition.DEAF);
        boolean crossed = v.has(Condition.STRABISMUS) && glasses == null;
        boolean muffs = v.has(Condition.HYPERACUSIS);
        if (glasses != null || patch || aids || crossed || muffs) {
            poseStack.pushPose();
            this.getParentModel().root().translateAndRotate(poseStack);
            this.getParentModel().getHead().translateAndRotate(poseStack);
            if (patch) {
                draw(Accessories.EYE_PATCH, poseStack, collector, light, overlay, state);
            }
            if (crossed) {
                draw(Accessories.CROSSED_EYES, poseStack, collector, light, overlay, state);
            }
            if (glasses != null) {
                draw(glasses, poseStack, collector, light, overlay, state);
            }
            if (aids) {
                draw(Accessories.HEARING_AIDS, poseStack, collector, light, overlay, state);
            }
            if (muffs) {
                draw(Accessories.EAR_DEFENDERS, poseStack, collector, light, overlay, state);
            }
            poseStack.popPose();
        }

        if (v.has(Condition.KYPHOSIS)) {
            // the hump, covered by the player's own shirt (the skin's back)
            poseStack.pushPose();
            this.getParentModel().root().translateAndRotate(poseStack);
            this.getParentModel().body.translateAndRotate(poseStack);
            collector.submitModelPart(HUMP, poseStack, RenderTypes.entityTranslucent(state.skin.body().texturePath()), light, overlay, null, -1,
                    state.outlineColor);
            poseStack.popPose();
        }
        if (v.has(Condition.ALIEN_HAND) && !v.has(Condition.ONE_ARM)) {
            poseStack.pushPose();
            this.getParentModel().root().translateAndRotate(poseStack);
            (v.missingLeftArm ? this.getParentModel().leftArm : this.getParentModel().rightArm).translateAndRotate(poseStack);
            if (v.missingLeftArm) {
                // the glove is made for the right arm
                poseStack.scale(-1.0F, 1.0F, 1.0F);
            }
            boolean slim = state.skin.model() == PlayerModelType.SLIM;
            draw(slim ? Accessories.ALIEN_GLOVE_SLIM : Accessories.ALIEN_GLOVE, poseStack, collector, light, overlay, state);
            poseStack.popPose();
        }
        if (v.has(Condition.ANALGESIA) && v.health <= 0.75F) {
            // the same model again, with bruises and blood painted where the skin is
            int stage = v.health <= 0.25F ? 2 : v.health <= 0.5F ? 1 : 0;
            collector.submitModel(this.getParentModel(), state, poseStack, RenderTypes.entityTranslucent(WOUNDS[stage]), light, overlay, -1,
                    null, state.outlineColor);
        }

        boolean lying = state.pose == Pose.SLEEPING || state.swimAmount > 0.0F || state.isFallFlying || state.isAutoSpinAttack;
        if (v.has(Condition.WHEELCHAIR) && !state.isPassenger && !lying) {
            poseStack.pushPose();
            this.getParentModel().root().translateAndRotate(poseStack);
            draw(Accessories.WHEELCHAIR, poseStack, collector, light, overlay, state);
            poseStack.popPose();
        }
        if (v.has(Condition.ONE_LEG) && !state.isPassenger && !lying) {
            poseStack.pushPose();
            this.getParentModel().root().translateAndRotate(poseStack);
            draw(Accessories.CRUTCHES, poseStack, collector, light, overlay, state);
            poseStack.popPose();
        }
    }

    private static final Identifier[] WOUNDS = {
            Disabilities.id("textures/entity/wounds_1.png"),
            Disabilities.id("textures/entity/wounds_2.png"),
            Disabilities.id("textures/entity/wounds_3.png")};

    /** Kyphosis: a hump on the upper back, mapped on the back of the skin's shirt. */
    private static final ModelPart HUMP = createHump();

    private static ModelPart createHump() {
        MeshDefinition mesh = new MeshDefinition();
        mesh.getRoot().addOrReplaceChild("hump", CubeListBuilder.create()
                .texOffs(20, 18).addBox(-3.5F, 0.5F, 1.5F, 7.0F, 6.0F, 3.0F)
                .texOffs(24, 20).addBox(-2.5F, 1.5F, 4.25F, 5.0F, 3.5F, 1.5F), PartPose.ZERO);
        return LayerDefinition.create(mesh, 64, 64).bakeRoot();
    }

    private static void draw(String name, PoseStack poseStack, SubmitNodeCollector collector, int light, int overlay, AvatarRenderState state) {
        AccessoryModel model = Accessories.get(name);
        if (model == null) {
            return;
        }
        collector.submitModel(model, state, poseStack, RenderTypes.entityTranslucent(model.texture), light, overlay, -1, null,
                state.outlineColor);
    }
}
