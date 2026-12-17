package com.prigioni.client.npc;

import com.prigioni.npc.Npc;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.util.Mth;

/**
 * A person drawn with the vanilla player model (and its outer layer), posed by what it is doing: the mug shot,
 * searched against the wall, push-ups, the bench, the treadmill, eating, shouting, punching, sitting in the
 * bus, cuffed, aiming, spraying, waving, digging, flying, planting a bomb, cheering, hands up.
 */
public class NpcModel extends HumanoidModel<NpcRenderState> {
    public final ModelPart jacket;
    public final ModelPart leftSleeve;
    public final ModelPart rightSleeve;
    public final ModelPart leftPants;
    public final ModelPart rightPants;

    /** The cuffed pose (from the accessory maker's check: the bracelets touch, nothing goes into the body). */
    public static final float CUFF_X = -1.00356F;
    public static final float CUFF_Y = 0.27925F;

    public NpcModel(ModelPart root) {
        super(root, RenderTypes::entityTranslucent);
        this.jacket = this.body.getChild("jacket");
        this.leftSleeve = this.leftArm.getChild("left_sleeve");
        this.rightSleeve = this.rightArm.getChild("right_sleeve");
        this.leftPants = this.leftLeg.getChild("left_pants");
        this.rightPants = this.rightLeg.getChild("right_pants");
    }

    public static NpcModel create(boolean slim) {
        return new NpcModel(LayerDefinition.create(PlayerModel.createMesh(CubeDeformation.NONE, slim), 64, 64).bakeRoot());
    }

    @Override
    public void setupAnim(NpcRenderState s) {
        super.setupAnim(s);
        float t = s.actionAge;
        float age = s.ageInTicks;
        switch (s.action) {
            case Npc.PHOTO -> {
                // holding the number plate in front of the chest
                this.arms(-0.95F, 0.38F, 0.0F);
                this.head.xRot = 0.0F;
            }
            case Npc.SEARCHED, Npc.HANDS_UP -> {
                // hands up (against the wall while searched)
                float shake = s.action == Npc.HANDS_UP ? Mth.sin(age * 0.9F) * 0.05F : 0.0F;
                this.rightArm.xRot = -2.95F + shake;
                this.leftArm.xRot = -2.95F - shake;
                this.rightArm.zRot = 0.18F;
                this.leftArm.zRot = -0.18F;
                this.rightArm.yRot = 0.0F;
                this.leftArm.yRot = 0.0F;
            }
            case Npc.SEARCH -> {
                // patting the prisoner down
                float pat = Mth.sin(t * 0.7F);
                this.rightArm.xRot = -1.15F + pat * 0.35F;
                this.leftArm.xRot = -1.15F - pat * 0.35F;
                this.rightArm.yRot = -0.2F;
                this.leftArm.yRot = 0.2F;
                this.head.xRot = 0.45F;
            }
            case Npc.BENCH -> {
                // lying on the bench, pushing the bar up and down
                float lift = (Mth.sin(t * 0.2F) + 1.0F) * 0.5F;
                this.rightArm.xRot = -Mth.PI + 0.9F * (1.0F - lift);
                this.leftArm.xRot = -Mth.PI + 0.9F * (1.0F - lift);
                this.rightArm.zRot = 0.25F;
                this.leftArm.zRot = -0.25F;
                this.rightLeg.xRot = -0.25F;
                this.leftLeg.xRot = -0.25F;
            }
            case Npc.RUN -> {
                // running: on the treadmill, away from the guards
                float p = age * 0.75F;
                this.rightLeg.xRot = Mth.cos(p) * 1.1F;
                this.leftLeg.xRot = Mth.cos(p + Mth.PI) * 1.1F;
                this.rightArm.xRot = Mth.cos(p + Mth.PI) * 1.0F;
                this.leftArm.xRot = Mth.cos(p) * 1.0F;
                this.body.xRot = 0.12F;
            }
            case Npc.EAT -> {
                // the spoon to the mouth and back
                float bite = Math.max(0.0F, Mth.sin(t * 0.35F));
                this.rightArm.xRot = -0.6F - bite * 1.0F;
                this.rightArm.yRot = -0.35F;
                this.leftArm.xRot = -0.55F;
                this.head.xRot = 0.2F - bite * 0.15F;
            }
            case Npc.SHOUT, Npc.CHEER -> {
                // fists up, shaking
                float a = Mth.sin(age * 0.8F) * 0.25F;
                this.rightArm.xRot = -2.7F + a;
                this.leftArm.xRot = -2.7F - a;
                this.rightArm.zRot = 0.35F;
                this.leftArm.zRot = -0.35F;
                this.head.xRot = -0.35F;
            }
            case Npc.PUNCH -> {
                float k = Math.max(0.0F, 1.0F - t / 6.0F);
                this.rightArm.xRot = -1.55F * k + this.rightArm.xRot * (1.0F - k);
                this.rightArm.yRot = 0.25F * k;
                this.body.yRot = 0.3F * k;
            }
            case Npc.SIT -> {
                this.rightLeg.xRot = -1.45F;
                this.leftLeg.xRot = -1.45F;
                this.rightLeg.yRot = 0.12F;
                this.leftLeg.yRot = -0.12F;
                this.rightArm.xRot = -0.55F;
                this.leftArm.xRot = -0.55F;
            }
            case Npc.SLEEP -> {
                this.arms(0.0F, 0.0F, 0.08F);
                this.head.xRot = 0.0F;
                this.head.yRot = 0.0F;
            }
            case Npc.AIM -> {
                // the rifle to the shoulder, along the look
                this.rightArm.xRot = -Mth.HALF_PI + this.head.xRot;
                this.rightArm.yRot = -0.1F + this.head.yRot;
                this.leftArm.xRot = -Mth.HALF_PI + this.head.xRot;
                this.leftArm.yRot = 0.55F + this.head.yRot;
            }
            case Npc.SPRAY -> {
                // the hose in both hands
                float wob = Mth.sin(age * 0.5F) * 0.06F;
                this.rightArm.xRot = -1.25F + wob;
                this.leftArm.xRot = -1.15F + wob;
                this.rightArm.yRot = -0.15F;
                this.leftArm.yRot = 0.45F;
            }
            case Npc.WAVE -> {
                this.rightArm.xRot = -0.3F;
                this.rightArm.zRot = 2.55F + Mth.sin(t * 0.55F) * 0.35F;
            }
            case Npc.DIG -> {
                float dig = Mth.sin(t * 0.9F);
                this.rightArm.xRot = -1.0F + dig * 0.45F;
                this.leftArm.xRot = -0.7F - dig * 0.2F;
                this.body.xRot = 0.35F;
                this.head.xRot = 0.3F;
            }
            case Npc.PUSHUPS -> {
                // the body is turned face down by the renderer: the arms push it up and down
                float up = (Mth.sin(t * 0.25F) + 1.0F) * 0.5F;
                this.rightArm.xRot = -Mth.HALF_PI - 0.2F + up * 0.25F;
                this.leftArm.xRot = this.rightArm.xRot;
                this.rightArm.zRot = 0.0F;
                this.leftArm.zRot = 0.0F;
                this.rightLeg.xRot = 0.0F;
                this.leftLeg.xRot = 0.0F;
            }
            case Npc.FLY -> {
                // arms out (the cuffs stay off the body), legs a little back
                this.rightArm.xRot = -0.2F;
                this.leftArm.xRot = -0.2F;
                this.rightArm.zRot = 0.5F + Mth.sin(age * 0.3F) * 0.05F;
                this.leftArm.zRot = -0.5F - Mth.sin(age * 0.3F) * 0.05F;
                this.rightLeg.xRot = 0.3F;
                this.leftLeg.xRot = 0.25F;
            }
            case Npc.PLANT -> {
                // crouched over the bomb
                this.rightArm.xRot = -0.9F + Mth.sin(t * 0.8F) * 0.15F;
                this.leftArm.xRot = -0.9F;
                this.head.xRot = 0.6F;
            }
            default -> {
            }
        }
        if (s.cuffed) {
            this.rightArm.xRot = CUFF_X;
            this.rightArm.yRot = -CUFF_Y;
            this.rightArm.zRot = 0.0F;
            this.leftArm.xRot = CUFF_X;
            this.leftArm.yRot = CUFF_Y;
            this.leftArm.zRot = 0.0F;
        }
        if (s.stunned) {
            // dizzy: the head rolls round
            this.head.zRot = Mth.sin(age * 0.4F + s.seed) * 0.25F;
            this.head.xRot = 0.25F + Mth.cos(age * 0.4F + s.seed) * 0.15F;
        }
    }

    private void arms(float x, float inward, float out) {
        this.rightArm.xRot = x;
        this.leftArm.xRot = x;
        this.rightArm.yRot = -inward;
        this.leftArm.yRot = inward;
        this.rightArm.zRot = out;
        this.leftArm.zRot = -out;
    }
}
