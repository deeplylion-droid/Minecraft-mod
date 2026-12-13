package com.naufraghi.client.clothes;

import com.mojang.blaze3d.vertex.PoseStack;
import com.naufraghi.Naufraghi;
import com.naufraghi.client.render.BbModel;
import com.naufraghi.item.ModItems;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;

/**
 * The castaway's clothes in 3D on the parts of the player model: the straw hat, the striped shirt
 * with its torn hem flapping as you walk, the torn sleeves, the trousers with the rope belt, the fibre
 * sandals. The armour layer draws nothing for them (transparent equipment texture).
 *
 * <p>Drawing is deferred and the models are shared: each piece is a little Model whose loose bones
 * get their turn from the state it is submitted with.
 */
public class ClothesLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    private static final Identifier TEXTURE = Naufraghi.id("textures/entity/castaway.png");
    private static final RenderType TYPE = RenderTypes.entityCutout(TEXTURE);
    private static final float[] NONE = new float[0];

    static final class Piece extends Model<float[]> {
        private final @Nullable ModelPart[] bones;

        Piece(ModelPart root, @Nullable ModelPart... bones) {
            super(root, RenderTypes::entityCutout);
            this.bones = bones;
        }

        @Override
        public void setupAnim(float[] turns) {
            this.resetPose();
            for (int i = 0; i < this.bones.length && 3 * i + 2 < turns.length; i++) {
                ModelPart b = this.bones[i];
                if (b != null) {
                    b.xRot += turns[3 * i];
                    b.yRot += turns[3 * i + 1];
                    b.zRot += turns[3 * i + 2];
                }
            }
        }
    }

    private static final Identifier CROWN_TEXTURE = Naufraghi.id("textures/entity/shell_crown.png");
    private static final RenderType CROWN_TYPE = RenderTypes.entityCutout(CROWN_TEXTURE);
    private static final Identifier MASK_TEXTURE = Naufraghi.id("textures/entity/diving_mask.png");
    private static final RenderType MASK_TYPE = RenderTypes.entityCutout(MASK_TEXTURE);
    private final @Nullable Piece hat, shirt, sleeveRight, sleeveLeft, belt, trousersRight, trousersLeft, sandalRight, sandalLeft;
    private final @Nullable Piece crown, mask;
    private static final Identifier TANK_TEXTURE = Naufraghi.id("textures/entity/scuba_tank.png");
    private static final RenderType TANK_TYPE = RenderTypes.entityCutout(TANK_TEXTURE);
    private static final Identifier CAPTAIN_TEXTURE = Naufraghi.id("textures/entity/captain_hat.png");
    private static final RenderType CAPTAIN_TYPE = RenderTypes.entityCutout(CAPTAIN_TEXTURE);
    /** 2.1: the improvised diving tank (on the back, and its mouthpiece on the face) and the pirate captain's tricorn. */
    private final @Nullable Piece tank, mouthpiece, tricorn;

    public ClothesLayer(AvatarRenderer<?> renderer, ResourceManager manager) {
        super(renderer);
        BbModel bb = BbModel.load(manager, Naufraghi.id("geometry/castaway.bbmodel"));
        this.hat = piece(bb, "straw_hat");
        this.shirt = piece(bb, "castaway_shirt", bb.find("shirt_tail_front"), bb.find("shirt_tail_back"));
        this.sleeveRight = piece(bb, "castaway_sleeve_right");
        this.sleeveLeft = piece(bb, "castaway_sleeve_left");
        this.belt = piece(bb, "rope_belt");
        this.trousersRight = piece(bb, "castaway_trousers_right");
        this.trousersLeft = piece(bb, "castaway_trousers_left");
        this.sandalRight = piece(bb, "fiber_sandal_right");
        this.sandalLeft = piece(bb, "fiber_sandal_left");
        this.crown = other(manager, "shell_crown", "crown");
        this.mask = other(manager, "diving_mask", "mask");
        this.tank = other(manager, "scuba_tank", "tank");
        this.mouthpiece = other(manager, "scuba_tank", "mouthpiece");
        this.tricorn = other(manager, "captain_hat", "hat");
    }

    /** A piece with a model file and a texture of its own (drawn only if the file is there). */
    private static @Nullable Piece other(ResourceManager manager, String file, String bone) {
        Identifier id = Naufraghi.id("geometry/" + file + ".bbmodel");
        return manager.getResource(id).isPresent() ? piece(BbModel.load(manager, id), bone) : null;
    }

    /** A piece drawn from the vanilla part's pivot (the bone's own offset is already there). */
    private static @Nullable Piece piece(BbModel bb, String name, @Nullable ModelPart... bones) {
        ModelPart p = bb.find(name);
        if (p == null) {
            return null;
        }
        p.setInitialPose(PartPose.ZERO);
        p.resetPose();
        return new Piece(p, bones);
    }

    @Override
    public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, AvatarRenderState state, float yRot, float xRot) {
        if (state.isInvisible) {
            return;
        }
        boolean hat = state.headEquipment.is(ModItems.STRAW_HAT);
        boolean shirt = state.chestEquipment.is(ModItems.CASTAWAY_SHIRT);
        boolean trousers = state.legsEquipment.is(ModItems.CASTAWAY_TROUSERS);
        boolean sandals = state.feetEquipment.is(ModItems.FIBER_SANDALS);
        boolean crown = state.headEquipment.is(ModItems.SHELL_CROWN);
        boolean mask = state.headEquipment.is(ModItems.DIVING_MASK);
        boolean tank = state.chestEquipment.is(ModItems.SCUBA_TANK);
        boolean tricorn = state.headEquipment.is(ModItems.CAPTAIN_HAT);
        if (!hat && !shirt && !trousers && !sandals && !crown && !mask && !tank && !tricorn) {
            return;
        }
        PlayerModel model = this.getParentModel();
        int overlay = LivingEntityRenderer.getOverlayCoords(state, 0.0F);
        if (crown) {
            this.on(poseStack, collector, model, model.head, this.crown, NONE, CROWN_TYPE, light, overlay);
        }
        if (mask) {
            this.on(poseStack, collector, model, model.head, this.mask, NONE, MASK_TYPE, light, overlay);
        }
        if (hat) {
            this.on(poseStack, collector, model, model.head, this.hat, NONE, light, overlay);
        }
        if (tricorn) {
            this.on(poseStack, collector, model, model.head, this.tricorn, NONE, CAPTAIN_TYPE, light, overlay);
        }
        if (tank) {
            this.on(poseStack, collector, model, model.body, this.tank, NONE, TANK_TYPE, light, overlay);
            this.on(poseStack, collector, model, model.head, this.mouthpiece, NONE, TANK_TYPE, light, overlay);
        }
        if (shirt) {
            // the torn hem: pushed back by the leg in front, flapping a little with every step and in the wind
            float walk = state.walkAnimationSpeed;
            float pos = state.walkAnimationPos;
            float flap = Mth.sin(state.ageInTicks * 0.35F) * 0.05F + walk * Mth.cos(pos * 1.3324F) * 0.25F;
            float legFront = Math.min(0.0F, Math.min(model.rightLeg.xRot, model.leftLeg.xRot));
            float legBack = Math.max(0.0F, Math.max(model.rightLeg.xRot, model.leftLeg.xRot));
            float[] hem = {Mth.clamp(legFront * 0.7F - Math.abs(flap), -1.0F, 0.2F), 0.0F, 0.0F,
                    Mth.clamp(legBack * 0.7F + Math.abs(flap) * 0.6F, -0.2F, 1.0F), 0.0F, 0.0F};
            this.on(poseStack, collector, model, model.body, this.shirt, hem, light, overlay);
            this.on(poseStack, collector, model, model.rightArm, this.sleeveRight, NONE, light, overlay);
            this.on(poseStack, collector, model, model.leftArm, this.sleeveLeft, NONE, light, overlay);
        }
        if (trousers) {
            this.on(poseStack, collector, model, model.body, this.belt, NONE, light, overlay);
            this.on(poseStack, collector, model, model.rightLeg, this.trousersRight, NONE, light, overlay);
            this.on(poseStack, collector, model, model.leftLeg, this.trousersLeft, NONE, light, overlay);
        }
        if (sandals) {
            this.on(poseStack, collector, model, model.rightLeg, this.sandalRight, NONE, light, overlay);
            this.on(poseStack, collector, model, model.leftLeg, this.sandalLeft, NONE, light, overlay);
        }
    }

    private void on(PoseStack poseStack, SubmitNodeCollector collector, PlayerModel model, ModelPart attach, @Nullable Piece piece, float[] turns,
                    int light, int overlay) {
        this.on(poseStack, collector, model, attach, piece, turns, TYPE, light, overlay);
    }

    private void on(PoseStack poseStack, SubmitNodeCollector collector, PlayerModel model, ModelPart attach, @Nullable Piece piece, float[] turns,
                    RenderType type, int light, int overlay) {
        if (piece == null) {
            return;
        }
        poseStack.pushPose();
        model.root().translateAndRotate(poseStack);
        attach.translateAndRotate(poseStack);
        collector.submitModel(piece, turns, poseStack, type, light, overlay, EntityRenderState.NO_OUTLINE);
        poseStack.popPose();
    }
}
