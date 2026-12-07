package com.natale.client.costume;

import com.mojang.blaze3d.vertex.PoseStack;
import com.natale.client.costume.Costumes.Piece;
import com.natale.role.Role;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;

/**
 * Santa's suit and the elves' clothes, drawn on the parts of the player model (whose own body, arms and
 * legs are hidden for them, see PlayerModelMixin). Santa: the hat with the floppy tip and the pompom,
 * the beard and moustache, the chest beard (squashed by the chin when he looks down), the coat with the
 * belt and four skirt quarters that follow the legs, the sack on the back, the sleeves with fur cuffs and
 * gloves, the trousers and boots. Elves: the long hat with the bell, the tunic with the dagged skirt, the
 * sleeves with dagged cuffs and their own bare hands, the striped tights and the curly shoes.
 *
 * <p>The numbers of the followers come from the offline checks (santa_rig.py, elf_rig.py): with them no
 * piece of the costume goes through another in any pose.
 */
public class CostumeLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    // Santa (santa_rig.py)
    static final float SANTA_SKIRT_K = 1.28F;
    static final float SANTA_SIT_SKIRT_K = 1.4F;
    static final float SANTA_CROUCH_FRONT = -0.75F;
    static final float SANTA_CROUCH_BACK = -0.3F;
    static final float SANTA_CROUCH_BACK_K = 1.1F;
    static final float PLATE_BOTTOM = 18.65F;
    static final float PLATE_TOP = 23.85F;
    static final float[] SANTA_HAT_HANG = {0.22F, 0.28F, 0.30F};
    // elves (elf_rig.py)
    static final float ELF_SKIRT_K = 1.0F;
    static final float ELF_SIT_K = 1.0F;
    static final float ELF_CROUCH_FRONT = -0.35F;
    static final float ELF_CROUCH_BACK = -0.3F;
    static final float[] ELF_HAT_HANG = {0.12F, 0.16F, 0.2F, 0.22F};
    /** How far the hat tips swing with the body's motion (radians on the last segment, extra_check.py). */
    static final float HAT_SWAY = 0.2F;
    static final float[] SANTA_SWAY_W = {0.35F, 0.65F, 1.0F};
    static final float[] ELF_SWAY_W = {0.25F, 0.5F, 0.75F, 1.0F};

    private static final RenderType HANDPRINT_TYPE = RenderTypes.entityTranslucent(Costumes.HANDPRINT);

    public CostumeLayer(AvatarRenderer<?> renderer, ResourceManager manager) {
        super(renderer);
        Costumes.load(manager);
    }

    @Override
    public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, AvatarRenderState state, float yRot, float xRot) {
        Look look = Look.of(state);
        if (look == null || state.isInvisible) {
            return;
        }
        PlayerModel model = this.getParentModel();
        int overlay = LivingEntityRenderer.getOverlayCoords(state, 0.0F);
        int outline = state.outlineColor;
        RenderType type = Costumes.type(look.role);

        // the hat tips swing with the body's motion (not in the inventory's little window)
        float swayPitch = 0.0F;
        float swayRoll = 0.0F;
        if (!look.gui) {
            Sway sway = Sway.of(look.entityId);
            sway.update(state.ageInTicks, state.x, state.y, state.z, state.bodyRot);
            float bounce = state.walkAnimationSpeed * Mth.cos(state.walkAnimationPos * 1.3324F) * 0.22F;
            swayPitch = Mth.clamp(sway.pitch * 0.6F + (sway.lift + bounce) * 0.35F, -HAT_SWAY, HAT_SWAY);
            swayRoll = Mth.clamp(sway.roll * 0.7F, -HAT_SWAY, HAT_SWAY);
        }

        boolean sitting = state.isPassenger;
        boolean crouch = state.isCrouching;
        float rl = model.rightLeg.xRot;
        float ll = model.leftLeg.xRot;
        float hp = model.head.xRot;
        if (look.role.isSanta()) {
            this.santa(poseStack, collector, model, state, look, type, light, overlay, outline, sitting, crouch, rl, ll, hp, swayPitch, swayRoll);
        } else {
            this.elf(poseStack, collector, model, look, type, light, overlay, outline, sitting, crouch, rl, ll, hp, swayPitch, swayRoll);
        }
    }

    private void santa(PoseStack poseStack, SubmitNodeCollector collector, PlayerModel model, AvatarRenderState state, Look look, RenderType type,
                       int light, int overlay, int outline, boolean sitting, boolean crouch, float rl, float ll, float hp, float swayPitch, float swayRoll) {
        // the floppy tip keeps hanging when the head pitches, and swings a little
        float[] hat = new float[16];
        for (int i = 0; i < 3; i++) {
            hat[4 * i] = -SANTA_HAT_HANG[i] * hp + swayPitch * SANTA_SWAY_W[i];
            hat[4 * i + 2] = swayRoll * SANTA_SWAY_W[i];
        }
        on(poseStack, collector, model, model.head, Costumes.santaHat, hat, type, light, overlay, outline);
        on(poseStack, collector, model, model.head, Costumes.santaBeard, Costumes.NONE, type, light, overlay, outline);

        // the chest beard is pushed up by the chin when the head looks down
        float top = hp <= 0.0F ? PLATE_TOP : Math.min(PLATE_TOP, 24.0F - 4.0F * Mth.sin(hp) - 0.2F);
        float plate = Math.max(0.35F, (top - PLATE_BOTTOM) / (PLATE_TOP - PLATE_BOTTOM));
        on(poseStack, collector, model, model.body, Costumes.santaChestBeard, new float[]{0.0F, 0.0F, 0.0F, plate - 1.0F}, type, light, overlay, outline);

        float[] skirt = new float[16];
        if (sitting) {
            // the front quarters lie on the thighs
            set(skirt, 0, SANTA_SIT_SKIRT_K * rl, model.rightLeg.yRot, model.rightLeg.zRot);
            set(skirt, 2, SANTA_SIT_SKIRT_K * ll, model.leftLeg.yRot, model.leftLeg.zRot);
        } else if (crouch) {
            set(skirt, 0, SANTA_CROUCH_FRONT + SANTA_SKIRT_K * Math.min(rl, 0.0F), 0.0F, 0.0F);
            set(skirt, 1, SANTA_CROUCH_BACK + SANTA_CROUCH_BACK_K * Math.max(rl, 0.0F), 0.0F, 0.0F);
            set(skirt, 2, SANTA_CROUCH_FRONT + SANTA_SKIRT_K * Math.min(ll, 0.0F), 0.0F, 0.0F);
            set(skirt, 3, SANTA_CROUCH_BACK + SANTA_CROUCH_BACK_K * Math.max(ll, 0.0F), 0.0F, 0.0F);
        } else {
            set(skirt, 0, SANTA_SKIRT_K * Math.min(rl, 0.0F), 0.0F, 0.0F);
            set(skirt, 1, SANTA_SKIRT_K * Math.max(rl, 0.0F), 0.0F, 0.0F);
            set(skirt, 2, SANTA_SKIRT_K * Math.min(ll, 0.0F), 0.0F, 0.0F);
            set(skirt, 3, SANTA_SKIRT_K * Math.max(ll, 0.0F), 0.0F, 0.0F);
        }
        on(poseStack, collector, model, model.body, Costumes.santaCoat, skirt, type, light, overlay, outline);
        if (!look.elytra) {
            on(poseStack, collector, model, model.body, Costumes.santaSack, Costumes.NONE, type, light, overlay, outline);
        }
        on(poseStack, collector, model, model.rightArm, look.slim ? Costumes.santaSleeveRightSlim : Costumes.santaSleeveRight, Costumes.NONE, type, light,
                overlay, outline);
        on(poseStack, collector, model, model.leftArm, look.slim ? Costumes.santaSleeveLeftSlim : Costumes.santaSleeveLeft, Costumes.NONE, type, light,
                overlay, outline);
        on(poseStack, collector, model, model.rightLeg, Costumes.santaLegRight, Costumes.NONE, type, light, overlay, outline);
        on(poseStack, collector, model, model.leftLeg, Costumes.santaLegLeft, Costumes.NONE, type, light, overlay, outline);
    }

    private void elf(PoseStack poseStack, SubmitNodeCollector collector, PlayerModel model, Look look, RenderType type, int light, int overlay,
                     int outline, boolean sitting, boolean crouch, float rl, float ll, float hp, float swayPitch, float swayRoll) {
        float[] hat = new float[20];
        for (int i = 0; i < 4; i++) {
            hat[4 * i] = -ELF_HAT_HANG[i] * hp + swayPitch * ELF_SWAY_W[i];
            hat[4 * i + 2] = swayRoll * ELF_SWAY_W[i];
        }
        on(poseStack, collector, model, model.head, Costumes.elfHat, hat, type, light, overlay, outline);

        float[] skirt = new float[16];
        if (sitting) {
            set(skirt, 0, ELF_SIT_K * rl, model.rightLeg.yRot, model.rightLeg.zRot);
            set(skirt, 2, ELF_SIT_K * ll, model.leftLeg.yRot, model.leftLeg.zRot);
        } else if (crouch) {
            set(skirt, 0, ELF_CROUCH_FRONT + ELF_SKIRT_K * Math.min(rl, 0.0F), 0.0F, 0.0F);
            set(skirt, 1, ELF_CROUCH_BACK + ELF_SKIRT_K * Math.max(rl, 0.0F), 0.0F, 0.0F);
            set(skirt, 2, ELF_CROUCH_FRONT + ELF_SKIRT_K * Math.min(ll, 0.0F), 0.0F, 0.0F);
            set(skirt, 3, ELF_CROUCH_BACK + ELF_SKIRT_K * Math.max(ll, 0.0F), 0.0F, 0.0F);
        } else {
            set(skirt, 0, ELF_SKIRT_K * Math.min(rl, 0.0F), 0.0F, 0.0F);
            set(skirt, 1, ELF_SKIRT_K * Math.max(rl, 0.0F), 0.0F, 0.0F);
            set(skirt, 2, ELF_SKIRT_K * Math.min(ll, 0.0F), 0.0F, 0.0F);
            set(skirt, 3, ELF_SKIRT_K * Math.max(ll, 0.0F), 0.0F, 0.0F);
        }
        on(poseStack, collector, model, model.body, Costumes.elfTunic, skirt, type, light, overlay, outline);
        if (look.handprint > 0.0F) {
            // the decal moves with its skirt quarter; the other cheek's decal is squashed to nothing
            float[] marks = skirt.clone();
            marks[4 * (look.handprintRight ? 3 : 1) + 3] = -1.0F;
            int tint = ARGB.white(Math.min(1.0F, look.handprint));
            on(poseStack, collector, model, model.body, Costumes.elfMarks, marks, HANDPRINT_TYPE, light, overlay, tint, outline);
        }
        on(poseStack, collector, model, model.rightArm, look.slim ? Costumes.elfSleeveRightSlim : Costumes.elfSleeveRight, Costumes.NONE, type, light,
                overlay, outline);
        on(poseStack, collector, model, model.leftArm, look.slim ? Costumes.elfSleeveLeftSlim : Costumes.elfSleeveLeft, Costumes.NONE, type, light,
                overlay, outline);
        RenderType skin = RenderTypes.entityCutoutCull(look.skin);
        on(poseStack, collector, model, model.rightArm, look.slim ? Costumes.handRightSlim : Costumes.handRight, Costumes.NONE, skin, light, overlay,
                outline);
        on(poseStack, collector, model, model.leftArm, look.slim ? Costumes.handLeftSlim : Costumes.handLeft, Costumes.NONE, skin, light, overlay,
                outline);
        on(poseStack, collector, model, model.rightLeg, Costumes.elfLegRight, Costumes.NONE, type, light, overlay, outline);
        on(poseStack, collector, model, model.leftLeg, Costumes.elfLegLeft, Costumes.NONE, type, light, overlay, outline);
    }

    private static void set(float[] turns, int bone, float x, float y, float z) {
        turns[4 * bone] = x;
        turns[4 * bone + 1] = y;
        turns[4 * bone + 2] = z;
    }

    static void on(PoseStack poseStack, SubmitNodeCollector collector, PlayerModel model, ModelPart attach, @Nullable Piece piece, float[] turns,
                   RenderType type, int light, int overlay, int outline) {
        on(poseStack, collector, model, attach, piece, turns, type, light, overlay, -1, outline);
    }

    static void on(PoseStack poseStack, SubmitNodeCollector collector, PlayerModel model, ModelPart attach, @Nullable Piece piece, float[] turns,
                   RenderType type, int light, int overlay, int tint, int outline) {
        if (piece == null) {
            return;
        }
        poseStack.pushPose();
        model.root().translateAndRotate(poseStack);
        attach.translateAndRotate(poseStack);
        collector.submitModel(piece, turns, poseStack, type, light, overlay, tint, null, outline);
        poseStack.popPose();
    }
}
