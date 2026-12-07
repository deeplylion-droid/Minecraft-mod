package com.natale.client.costume;

import com.natale.role.Role;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.SwingAnimationType;

/**
 * How Santa and the elves hold their bodies, so that their 3D costumes never go through each other.
 * Every number was found offline by checking every cube of the costumes in a thousand poses (walking
 * and running with the head turned, crouching, sitting, punching, aiming, blocking, swimming).
 *
 * <ol>
 * <li>{@link #clampYaw}: the head turns at most {@code yawMax} from the body; beyond that the body
 * turns with it (render state, so everything drawn later agrees).</li>
 * <li>{@link #clampPitch} / {@link #restorePitch}: around the model's setupAnim the pitch stays inside
 * the role's limits (vanilla's arm poses that follow the head then follow the limited head). Only the
 * model sees it: swimming and gliding still lean with the real pitch.</li>
 * <li>{@link #adjust}: after vanilla's setupAnim. Santa's short steps, a gentle crouch, legs down when
 * sitting, the punch without the body twist and swung outward, parallel arms when aiming, the shield
 * arm straight ahead, the arms a bit wider when swimming.</li>
 * </ol>
 */
public final class Rig {
    private Rig() {
    }

    private static final float D = Mth.DEG_TO_RAD;

    /** Head limits (radians, + = looking down) and body numbers of a role. */
    record Limits(float yawMax, float up, float upTurned, float down, float downTurned, float crouchUp, float crouchUpTurned,
                  float aimYaw, float aimUp, float aimDown) {
    }

    static final Limits SANTA = new Limits(35 * D, -1.15F, -50 * D, 0.62F, 8 * D, -40 * D, -20 * D, 10 * D, -15 * D, 30 * D);
    static final Limits ELF = new Limits(35 * D, -60 * D, -30 * D, 60 * D, 30 * D, -40 * D, -20 * D, 10 * D, -15 * D, 30 * D);

    // ------------------------------------------------------------------ body (santa_rig.py / elf_rig.py)
    /** Santa's short steps (vanilla leg swing x this). */
    static final float LEG_SWING = 0.6F;
    static final float SIT_LEG = -0.9F;
    static final float SIT_SPLAY = 0.25F;
    static final float CROUCH_TILT = 0.28F;
    static final float CROUCH_BODY_DOWN = 0.6F;
    static final float CROUCH_HEAD_DOWN = 0.6F;
    static final float CROUCH_LEGS_BACK = 2.6F;
    static final float CROUCH_ARMS = 0.25F;
    static final float PUNCH_OUT = 0.55F;
    static final float SWIM_SPREAD = 0.12F;
    static final float BLOCK_YAW = 0.0F;
    /** The spear's stab draws the arm back at most this far, and forward at most this far (radians). */
    static final float STAB_BACK = 1.0F;
    static final float STAB_FRONT = -1.0F;
    /**
     * An arm holding a spyglass at the eye or a goat horn at the mouth turns outward (yaw) and tilts
     * outward (radians), so the hand comes from the side; a trident is raised outside the hat; a spear
     * held up to charge points a little outward and never down at the legs (extra_check.py, both roles).
     */
    static final float SPY_YAW = 0.52F;
    static final float SPY_OUT = -0.3F;
    static final float HORN_YAW = 0.8F;
    static final float TRIDENT_OUT = -0.35F;
    static final float SPEAR_YAW = 0.35F;
    static final float SPEAR_LOW = -0.35F;

    static Limits limits(Role role) {
        return role.isSanta() ? SANTA : ELF;
    }

    /** Bow or crossbow in hand: aiming with both arms. */
    static boolean aiming(AvatarRenderState s) {
        return aimPose(s.rightArmPose) || aimPose(s.leftArmPose);
    }

    /** Aiming, or holding a spear up to charge: the body faces where the head looks (and the pitch is limited). */
    static boolean facing(AvatarRenderState s) {
        return aiming(s) || s.rightArmPose == HumanoidModel.ArmPose.SPEAR || s.leftArmPose == HumanoidModel.ArmPose.SPEAR;
    }

    /** Facing, or a spyglass at the eye or a horn at the mouth: the body turns with the head. */
    static boolean turnsBody(AvatarRenderState s) {
        return facing(s) || atFace(s.rightArmPose) || atFace(s.leftArmPose);
    }

    private static boolean atFace(HumanoidModel.ArmPose p) {
        return p == HumanoidModel.ArmPose.SPYGLASS || p == HumanoidModel.ArmPose.TOOT_HORN;
    }

    private static boolean aimPose(HumanoidModel.ArmPose p) {
        return p == HumanoidModel.ArmPose.BOW_AND_ARROW || p == HumanoidModel.ArmPose.CROSSBOW_HOLD || p == HumanoidModel.ArmPose.CROSSBOW_CHARGE;
    }

    /** Render state, after vanilla's extraction: the head never turns more than the role allows from the body. */
    public static void clampYaw(AvatarRenderState s, Role role) {
        Limits l = limits(role);
        float max = (turnsBody(s) ? l.aimYaw : l.yawMax) * Mth.RAD_TO_DEG;
        float y = s.yRot;
        if (y > max) {
            s.bodyRot += y - max;
            s.yRot = max;
        } else if (y < -max) {
            s.bodyRot += y + max;
            s.yRot = -max;
        }
    }

    /** Before the model's setupAnim: the pitch the model will use (degrees). Returns the real one, to put back after. */
    public static float clampPitch(AvatarRenderState s, Role role) {
        float real = s.xRot;
        Limits l = limits(role);
        float yaw = s.yRot * D;
        float t = Math.min(1.0F, Math.abs(yaw) / l.yawMax);
        float up = Mth.lerp(t, l.up, l.upTurned);
        float down = Mth.lerp(t, l.down, l.downTurned);
        if (s.isCrouching) {
            up = Math.max(up, Mth.lerp(t, l.crouchUp, l.crouchUpTurned));
        }
        if (facing(s)) {
            up = Math.max(up, l.aimUp);
            down = Math.min(down, l.aimDown);
        }
        s.xRot = Mth.clamp(real * D, up, down) * Mth.RAD_TO_DEG;
        return real;
    }

    public static void restorePitch(AvatarRenderState s, float real) {
        s.xRot = real;
    }

    private static void outward(ModelPart arm, HumanoidModel.ArmPose pose, float side) {
        switch (pose) {
            case SPYGLASS -> {
                arm.yRot += side * SPY_YAW;
                arm.zRot += side * SPY_OUT;
            }
            case TOOT_HORN -> arm.yRot += side * HORN_YAW;
            case THROW_TRIDENT -> arm.zRot += side * TRIDENT_OUT;
            case SPEAR -> {
                arm.yRot += side * SPEAR_YAW;
                arm.xRot = Math.min(arm.xRot, SPEAR_LOW);
            }
            default -> {
            }
        }
    }

    /** After vanilla's setupAnim (the model already holds vanilla's pose for this state). */
    public static void adjust(PlayerModel m, AvatarRenderState s, Role role) {
        boolean santa = role.isSanta();
        boolean sitting = s.isPassenger;
        boolean crouch = s.isCrouching;
        float pos = s.walkAnimationPos;
        float speed = s.walkAnimationSpeed / s.speedValue;

        // every swing loses vanilla's body twist (the coat would turn through the trousers and the sack);
        // the punch also loses the walking swing and goes outward, around the belly and the beard
        if (s.swingAnimation > 0.0F && s.currentSwing != null) {
            SwingAnimationType type = s.currentSwing.animation().type();
            HumanoidArm arm = s.currentSwing.hand().asArm(s.mainArm);
            boolean right = arm == HumanoidArm.RIGHT;
            float t = s.swingAnimation;
            float by = m.body.yRot;
            m.body.yRot = 0.0F;
            m.rightArm.x = m.rightArm.getInitialPose().x();
            m.rightArm.z = m.rightArm.getInitialPose().z();
            m.leftArm.x = m.leftArm.getInitialPose().x();
            m.leftArm.z = m.leftArm.getInitialPose().z();
            if (type != SwingAnimationType.STAB) {
                // the stab already took the twist back from the arms (SpearAnimations.thirdPersonAttackHand)
                m.rightArm.yRot -= by;
                m.leftArm.yRot -= by;
                m.leftArm.xRot -= by;
            }
            if (type == SwingAnimationType.WHACK) {
                ModelPart hit = right ? m.rightArm : m.leftArm;
                HumanoidModel.ArmPose pose = right ? s.rightArmPose : s.leftArmPose;
                // where the arm was before the swing (walking, riding, holding something): the punch starts from
                // the side of the body, as when standing still, so the fist never reaches the beard or the hat
                float swing = right ? Mth.cos(pos * 0.6662F + Mth.PI) * speed : Mth.cos(pos * 0.6662F) * speed;
                if (sitting) {
                    swing += -Mth.PI / 5.0F;
                }
                if (pose == HumanoidModel.ArmPose.ITEM) {
                    swing = swing * 0.5F - Mth.PI / 10.0F;
                } else if (pose != HumanoidModel.ArmPose.EMPTY) {
                    swing = 0.0F;
                }
                float aa = Mth.sin((1.0F - (float) Math.pow(1.0F - t, 4)) * Mth.PI);
                hit.yRot -= 2.0F * by;
                hit.xRot -= swing * aa;
                // vanilla tilts the hitting arm by -0.4 sin (inward on the right, outward on the left): outward on both sides
                hit.zRot += (right ? PUNCH_OUT : 0.8F - PUNCH_OUT) * Mth.sin(t * Mth.PI);
            } else if (type == SwingAnimationType.STAB) {
                // the spear is drawn back less far (the hand would reach the hat) and thrust less high (the elves' hat band)
                ModelPart hit = right ? m.rightArm : m.leftArm;
                hit.xRot = Mth.clamp(hit.xRot, STAB_FRONT, STAB_BACK);
            }
        }

        // legs: short steps (Santa), down when sitting
        if (sitting) {
            m.rightLeg.xRot = SIT_LEG;
            m.rightLeg.yRot = SIT_SPLAY;
            m.rightLeg.zRot = 0.0785F;
            m.leftLeg.xRot = SIT_LEG;
            m.leftLeg.yRot = -SIT_SPLAY;
            m.leftLeg.zRot = -0.0785F;
        } else if (santa) {
            m.rightLeg.xRot *= LEG_SWING;
            m.leftLeg.xRot *= LEG_SWING;
        }

        // a gentler crouch than vanilla's (relative to what vanilla did)
        if (crouch) {
            m.body.xRot = CROUCH_TILT;
            m.rightArm.xRot += -0.4F + CROUCH_ARMS;
            m.leftArm.xRot += -0.4F + CROUCH_ARMS;
            m.rightArm.y += -3.2F + CROUCH_BODY_DOWN;
            m.leftArm.y += -3.2F + CROUCH_BODY_DOWN;
            m.rightLeg.z += -4.0F + CROUCH_LEGS_BACK;
            m.leftLeg.z += -4.0F + CROUCH_LEGS_BACK;
            m.head.y += -4.2F + CROUCH_HEAD_DOWN;
            m.body.y += -3.2F + CROUCH_BODY_DOWN;
        }

        // two-handed aiming: both arms point where the head looks
        if (aiming(s)) {
            m.rightArm.yRot = m.head.yRot;
            m.leftArm.yRot = m.head.yRot;
        }
        // the shield arm straight ahead (vanilla turns it across the belly)
        if (s.rightArmPose == HumanoidModel.ArmPose.BLOCK) {
            m.rightArm.yRot = -BLOCK_YAW;
        }
        if (s.leftArmPose == HumanoidModel.ArmPose.BLOCK) {
            m.leftArm.yRot = BLOCK_YAW;
        }
        // the spyglass at the eye, the goat horn at the mouth: the hand comes from the side (Santa's beard,
        // the elves' hat band); the trident is raised outside the hat
        outward(m.rightArm, s.rightArmPose, 1.0F);
        outward(m.leftArm, s.leftArmPose, -1.0F);
        // swimming: the arms pass a little wider, outside the hat
        if (s.swimAmount > 0.0F) {
            m.rightArm.zRot -= SWIM_SPREAD * s.swimAmount;
            m.leftArm.zRot += SWIM_SPREAD * s.swimAmount;
        }
    }
}
