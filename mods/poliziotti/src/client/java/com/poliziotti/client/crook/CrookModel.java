package com.poliziotti.client.crook;

import com.mojang.blaze3d.vertex.PoseStack;
import com.poliziotti.entity.Crook;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HeadedModel;
import net.minecraft.client.model.VillagerLikeModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.model.npc.VillagerModel;
import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;

/**
 * A villager with arms that can come apart. Disguised, cuffed or in a prison it keeps the crossed
 * arms of every villager; masked it uncrosses them: it punches, swings the bat, sprays, rummages,
 * puts its hands up. The free arms use the sleeves and the hands of the villager's own texture.
 */
public class CrookModel extends EntityModel<CrookRenderState> implements HeadedModel, VillagerLikeModel<CrookRenderState> {
    private static final float PI = Mth.PI;
    private final ModelPart head;
    private final @Nullable ModelPart hat;
    private final ModelPart arms;
    private final ModelPart rightArm;
    private final ModelPart leftArm;
    private final ModelPart rightLeg;
    private final ModelPart leftLeg;

    public CrookModel(ModelPart root) {
        super(root);
        this.head = root.getChild("head");
        // the "no hat" copy (for the clothes of the villager type) has an empty head
        this.hat = this.head.hasChild("hat") ? this.head.getChild("hat") : null;
        this.arms = root.getChild("arms");
        this.rightArm = root.getChild("right_arm");
        this.leftArm = root.getChild("left_arm");
        this.rightLeg = root.getChild("right_leg");
        this.leftLeg = root.getChild("left_leg");
    }

    /** The villager, plus the two free arms (sleeve + hand), hidden while the arms are crossed. */
    public static LayerDefinition create(boolean noHat) {
        MeshDefinition mesh = noHat ? VillagerModel.createNoHatModel() : VillagerModel.createBodyModel();
        PartDefinition root = mesh.getRoot();
        // a hair outside the robe (4.5 wide), so the arms never cut into it
        root.addOrReplaceChild("right_arm", CubeListBuilder.create()
                        .texOffs(44, 22).addBox(-2.0F, -2.0F, -2.0F, 4.0F, 8.0F, 4.0F)
                        .texOffs(40, 38).addBox(-2.0F, 6.0F, -2.0F, 4.0F, 3.0F, 4.0F),
                PartPose.offset(-6.6F, 2.0F, 0.0F));
        root.addOrReplaceChild("left_arm", CubeListBuilder.create()
                        .texOffs(44, 22).mirror().addBox(-2.0F, -2.0F, -2.0F, 4.0F, 8.0F, 4.0F)
                        .texOffs(40, 38).mirror().addBox(-2.0F, 6.0F, -2.0F, 4.0F, 3.0F, 4.0F),
                PartPose.offset(6.6F, 2.0F, 0.0F));
        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public ModelPart getHead() {
        return this.head;
    }

    public ModelPart rightArm() {
        return this.rightArm;
    }

    public ModelPart crossedArms() {
        return this.arms;
    }

    @Override
    public void translateToArms(CrookRenderState state, PoseStack poseStack) {
        this.root.translateAndRotate(poseStack);
        this.arms.translateAndRotate(poseStack);
    }

    @Override
    public void setupAnim(CrookRenderState s) {
        super.setupAnim(s);
        float age = s.ageInTicks;
        this.head.yRot = s.yRot * Mth.DEG_TO_RAD;
        this.head.xRot = s.xRot * Mth.DEG_TO_RAD;
        boolean crossed = s.crossedArms();
        this.arms.visible = crossed;
        this.rightArm.visible = !crossed;
        this.leftArm.visible = !crossed;
        // the beanie goes over the head: no villager hat under it
        if (this.hat != null) {
            this.hat.visible = !s.masked;
        }

        float pos = s.walkAnimationPos;
        float speed = s.walkAnimationSpeed;
        float legs = s.running ? 1.15F : 0.7F;
        this.rightLeg.xRot = Mth.cos(pos * 0.6662F) * legs * speed;
        this.leftLeg.xRot = Mth.cos(pos * 0.6662F + PI) * legs * speed;
        float swing = s.running ? 1.3F : 0.6F;
        this.rightArm.xRot = Mth.cos(pos * 0.6662F + PI) * swing * speed;
        this.leftArm.xRot = Mth.cos(pos * 0.6662F) * swing * speed;
        float idle = 0.06F + Mth.sin(age * 0.09F) * 0.03F;
        this.rightArm.zRot = idle;
        this.leftArm.zRot = -idle;

        switch (s.phase) {
            case CUFFED -> {
                // head down, sulking
                this.head.xRot = Math.max(this.head.xRot, 0.0F) * 0.5F + 0.35F;
                this.head.zRot = Mth.sin(age * 0.12F) * 0.06F;
            }
            case JAILED -> {
                // looks around for a way out
                this.head.yRot += Mth.sin(age * 0.045F) * 0.7F;
                this.head.xRot = 0.1F + Mth.sin(age * 0.07F) * 0.15F;
            }
            case STUNNED -> this.dizzy(age);
            case SURRENDER -> this.handsUp(age);
            case FIGHT -> this.guard(age, 0.0F);
            case ESCAPE -> {
                if (s.holdsAnimal) {
                    this.holdUp(age);
                }
            }
            case CRIME -> {
                if (s.action == Crook.Action.NONE || s.actionAge > duration(s.action)) {
                    switch (s.crime) {
                        case BURGLARY -> this.rummage(s.phaseAge);
                        case GRAFFITI -> this.spray(s.phaseAge);
                        case VANDALISM -> this.smash(s.phaseAge);
                        case RUSTLING -> {
                            if (s.holdsAnimal) {
                                this.holdUp(age);
                            } else {
                                this.grab(s.phaseAge);
                            }
                        }
                        default -> this.grab(Math.min(s.phaseAge, 9.0F));
                    }
                }
            }
            case PROWL, HIDE -> {
                // masked and sneaking: arms a little forward, on tiptoe
                if (!crossed) {
                    this.rightArm.xRot = this.rightArm.xRot * 0.5F - 0.35F;
                    this.leftArm.xRot = this.leftArm.xRot * 0.5F - 0.35F;
                }
            }
        }

        float t = s.actionAge;
        if (t <= duration(s.action)) {
            switch (s.action) {
                case PUNCH -> this.punch(t, age);
                case BAT -> this.bat(t);
                case KICK -> this.kick(t);
                case THROW -> this.throwSmoke(t);
                case LAUGH -> this.laugh(age, crossed);
                case SCARED -> this.scared(age);
                case CHEER -> this.cheer(age);
                case RUMMAGE -> this.rummage(t);
                case SPRAY -> this.spray(t);
                case SMASH -> this.smash(t);
                case GRAB -> this.grab(t);
                default -> {
                }
            }
        }
    }

    /** How long each little movement lasts (ticks). */
    public static float duration(Crook.Action a) {
        return switch (a) {
            case PUNCH, KICK, THROW -> 12.0F;
            case BAT -> 14.0F;
            case GRAB -> 20.0F;
            case NONE -> -1.0F;
            default -> 40.0F;
        };
    }

    // ------------------------------------------------------------------ poses

    private void dizzy(float age) {
        this.rightArm.xRot = Mth.sin(age * 0.21F) * 0.25F;
        this.rightArm.zRot = 0.25F + Mth.sin(age * 0.33F) * 0.12F;
        this.leftArm.xRot = Mth.sin(age * 0.21F + 1.7F) * 0.25F;
        this.leftArm.zRot = -0.25F - Mth.sin(age * 0.33F + 1.1F) * 0.12F;
        this.head.zRot = Mth.sin(age * 0.4F) * 0.3F;
        this.head.xRot = 0.25F + Mth.cos(age * 0.4F) * 0.15F;
        this.rightLeg.zRot = 0.06F + Mth.sin(age * 0.3F) * 0.05F;
        this.leftLeg.zRot = -0.06F + Mth.sin(age * 0.3F) * 0.05F;
    }

    private void handsUp(float age) {
        float shake = Mth.sin(age * 3.0F) * 0.04F;
        this.rightArm.xRot = -2.95F + shake;
        this.rightArm.yRot = 0.0F;
        this.rightArm.zRot = 0.35F;
        this.leftArm.xRot = -2.95F - shake;
        this.leftArm.yRot = 0.0F;
        this.leftArm.zRot = -0.35F;
        this.head.xRot = 0.15F;
    }

    private void holdUp(float age) {
        float bob = Mth.sin(age * 0.6F) * 0.05F;
        this.rightArm.xRot = -2.95F + bob;
        this.rightArm.zRot = 0.12F;
        this.leftArm.xRot = -2.95F - bob;
        this.leftArm.zRot = -0.12F;
    }

    private void guard(float age, float extra) {
        float bob = Mth.sin(age * 0.4F) * 0.08F;
        this.rightArm.xRot = -1.25F + bob;
        this.rightArm.yRot = -0.3F;
        this.rightArm.zRot = 0.05F;
        this.leftArm.xRot = -1.25F - bob;
        this.leftArm.yRot = 0.3F;
        this.leftArm.zRot = -0.05F;
    }

    private void punch(float t, float age) {
        this.guard(age, 0.0F);
        // wind back, jab (the hit lands at tick 5), back to the guard
        float[] times = {0, 3, 5, 8, 12};
        float[] xs = {-1.25F, -0.85F, -1.7F, -1.6F, -1.25F};
        float[] ys = {-0.3F, 0.2F, -0.05F, -0.1F, -0.3F};
        this.rightArm.xRot = keys(t, times, xs);
        this.rightArm.yRot = keys(t, times, ys);
    }

    private void bat(float t) {
        // over the right shoulder, wind up, swing across (hit at tick 5), follow through
        float[] times = {0, 3, 5, 8, 14};
        this.rightArm.xRot = keys(t, times, new float[]{-2.3F, -2.6F, -1.5F, -1.3F, -2.3F});
        this.rightArm.yRot = keys(t, times, new float[]{0.5F, 0.8F, -0.2F, -0.9F, 0.5F});
        this.rightArm.zRot = 0.0F;
        this.leftArm.xRot = keys(t, times, new float[]{-2.0F, -2.4F, -1.5F, -1.4F, -2.0F});
        this.leftArm.yRot = keys(t, times, new float[]{0.9F, 1.1F, 0.3F, -0.6F, 0.9F});
        this.leftArm.zRot = 0.0F;
    }

    private void kick(float t) {
        float[] times = {0, 3, 5, 9, 12};
        this.rightLeg.xRot = keys(t, times, new float[]{0.0F, 0.5F, -1.3F, -1.0F, 0.0F});
        float out = keys(t, times, new float[]{0.1F, 0.5F, 0.7F, 0.6F, 0.1F});
        this.rightArm.zRot = out;
        this.leftArm.zRot = -out;
        this.rightArm.xRot = -0.3F;
        this.leftArm.xRot = -0.3F;
    }

    private void throwSmoke(float t) {
        float[] times = {0, 4, 6, 12};
        this.rightArm.xRot = keys(t, times, new float[]{-0.2F, -2.8F, -1.2F, -0.2F});
        this.rightArm.yRot = keys(t, times, new float[]{0.0F, 0.3F, -0.2F, 0.0F});
    }

    private void laugh(float age, boolean crossed) {
        float shake = Mth.sin(age * 1.6F);
        this.head.xRot = -0.35F + shake * 0.12F;
        if (!crossed) {
            // hands on the belly
            this.rightArm.xRot = -0.55F + shake * 0.08F;
            this.rightArm.yRot = -0.55F;
            this.rightArm.zRot = 0.0F;
            this.leftArm.xRot = -0.55F - shake * 0.08F;
            this.leftArm.yRot = 0.55F;
            this.leftArm.zRot = 0.0F;
        }
    }

    private void scared(float age) {
        float shake = Mth.sin(age * 2.5F) * 0.06F;
        this.rightArm.xRot = -2.1F + shake;
        this.rightArm.yRot = -0.45F;
        this.rightArm.zRot = 0.0F;
        this.leftArm.xRot = -2.1F - shake;
        this.leftArm.yRot = 0.45F;
        this.leftArm.zRot = 0.0F;
        this.head.xRot = 0.3F;
        this.rightLeg.zRot = 0.08F + shake;
        this.leftLeg.zRot = -0.08F + shake;
    }

    private void cheer(float age) {
        float wave = Mth.sin(age * 0.6F) * 0.25F;
        this.rightArm.xRot = -2.9F;
        this.rightArm.zRot = 0.35F + wave;
        this.leftArm.xRot = -2.9F;
        this.leftArm.zRot = -0.35F + wave;
    }

    private void rummage(float t) {
        float r = Mth.sin(t * 0.9F) * 0.35F;
        this.rightArm.xRot = -1.0F + r;
        this.rightArm.yRot = -0.2F;
        this.leftArm.xRot = -1.0F - r;
        this.leftArm.yRot = 0.2F;
        this.head.xRot = 0.45F;
    }

    private void spray(float t) {
        this.rightArm.xRot = -1.55F + Mth.sin(t * 0.7F) * 0.12F;
        this.rightArm.yRot = Mth.sin(t * 0.35F) * 0.35F;
        this.rightArm.zRot = 0.0F;
        // the other hand on the hip
        this.leftArm.xRot = -0.25F;
        this.leftArm.yRot = 0.0F;
        this.leftArm.zRot = -0.65F;
        this.head.yRot += this.rightArm.yRot * 0.5F;
    }

    private void smash(float t) {
        float p = (t % 16.0F) / 16.0F;
        float x;
        if (p < 0.5F) {
            x = Mth.lerp(smooth(p / 0.5F), -0.6F, -2.9F);
        } else if (p < 0.62F) {
            x = Mth.lerp(smooth((p - 0.5F) / 0.12F), -2.9F, -0.4F);
        } else {
            x = Mth.lerp(smooth((p - 0.62F) / 0.38F), -0.4F, -0.6F);
        }
        this.rightArm.xRot = x;
        this.rightArm.yRot = -0.15F;
        this.leftArm.xRot = x * 0.9F;
        this.leftArm.yRot = 0.35F;
    }

    private void grab(float t) {
        float[] times = {0, 4, 10, 20};
        float x = keys(t, times, new float[]{-0.4F, -1.6F, -1.4F, -0.5F});
        float jitter = t > 4 && t < 10 ? Mth.sin(t * 2.2F) * 0.08F : 0.0F;
        this.rightArm.xRot = x + jitter;
        this.rightArm.yRot = -0.15F;
        this.leftArm.xRot = x - jitter;
        this.leftArm.yRot = 0.15F;
    }

    // ------------------------------------------------------------------ helpers

    /** Smooth steps from key to key (holds the last one). */
    static float keys(float t, float[] times, float[] values) {
        if (t <= times[0]) {
            return values[0];
        }
        for (int i = 1; i < times.length; i++) {
            if (t <= times[i]) {
                float k = (t - times[i - 1]) / (times[i] - times[i - 1]);
                return Mth.lerp(smooth(k), values[i - 1], values[i]);
            }
        }
        return values[values.length - 1];
    }

    static float smooth(float k) {
        k = Mth.clamp(k, 0.0F, 1.0F);
        return k * k * (3.0F - 2.0F * k);
    }
}
