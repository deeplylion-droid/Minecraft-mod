package com.limiti.client.render;

import com.limiti.gesture.Gesture;
import com.limiti.limit.Limit;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Pose;

/**
 * The poses everybody sees: wrists tied together in front of the belly (and the kick instead of the
 * punch), the blind sweeping the cane, and the gestures. Players with tied hands make the gestures
 * with the head and the feet.
 */
public final class Poses {
    private Poses() {
    }

    /** Tied arms: forward and turned in, so the two wrists meet in front of the belly. */
    public static final float TIED_X = -0.78F;
    public static final float TIED_Y = 0.62F;

    private static boolean special(AvatarRenderState s) {
        return s.isFallFlying || s.swimAmount > 0.0F || s.pose == Pose.SLEEPING || s.isAutoSpinAttack || s.isVisuallySwimming;
    }

    private static boolean freeArm(AvatarRenderState s, boolean right) {
        HumanoidModel.ArmPose pose = right ? s.rightArmPose : s.leftArmPose;
        return s.swingAnimation <= 0.0F && !s.isUsingItem && (pose == HumanoidModel.ArmPose.EMPTY || pose == HumanoidModel.ArmPose.ITEM);
    }

    public static void apply(PlayerModel m, AvatarRenderState s) {
        Visuals v = s.getData(Visuals.KEY);
        if (v == null || s.isSpectator) {
            return;
        }
        boolean special = special(s);
        boolean tied = v.has(Limit.TIED);
        if (tied && s.pose != Pose.SLEEPING) {
            tie(m, s);
        } else if (v.has(Limit.BLIND) && v.cane && !special && freeArm(s, true)) {
            // the cane sweeps left and right in front of the feet while walking
            float speed = Math.min(1.0F, s.walkAnimationSpeed * 1.8F);
            m.rightArm.xRot = -0.55F + Mth.sin(s.walkAnimationPos * 0.6662F * 2.0F) * 0.06F * speed;
            m.rightArm.yRot = Mth.sin(s.walkAnimationPos * 0.6662F) * 0.42F * speed - 0.12F;
            m.rightArm.zRot = 0.0F;
        }
        if (v.gesture != null && !special) {
            gesture(m, s, v, tied);
        }
    }

    /** Wrists together in front; the attack becomes a kick with the right leg. */
    private static void tie(PlayerModel m, AvatarRenderState s) {
        float breath = Mth.sin(s.ageInTicks * 0.067F) * 0.03F;
        m.rightArm.xRot = TIED_X + breath + (s.isCrouching ? 0.35F : 0.0F);
        m.rightArm.yRot = -TIED_Y;
        m.rightArm.zRot = 0.0F;
        m.leftArm.xRot = TIED_X + breath + (s.isCrouching ? 0.35F : 0.0F);
        m.leftArm.yRot = TIED_Y;
        m.leftArm.zRot = 0.0F;
        if (s.swingAnimation > 0.0F) {
            float k = Mth.sin(s.swingAnimation * Mth.PI);
            m.rightLeg.xRot = -1.45F * k;
            m.rightLeg.yRot = 0.0F;
            m.body.xRot -= 0.12F * k;
            m.head.xRot -= 0.1F * k;
        }
    }

    private static void gesture(PlayerModel m, AvatarRenderState s, Visuals v, boolean tied) {
        float g = v.gestureTime;
        float k = Math.min(1.0F, g / 4.0F) * Math.min(1.0F, Math.max(0.0F, (Gesture.DURATION - g) / 6.0F));
        boolean right = !tied && freeArm(s, true);
        boolean left = !tied && freeArm(s, false);
        switch (v.gesture) {
            case YES -> m.head.xRot += k * (0.15F + Mth.sin(g * 0.9F) * 0.38F);
            case NO -> m.head.yRot += k * Mth.sin(g * 0.9F) * 0.6F;
            case COME -> {
                if (right) {
                    // the hand calls you closer: forward, then back to the chest
                    m.rightArm.xRot = Mth.lerp(k, m.rightArm.xRot, -1.45F + Mth.sin(g * 0.75F) * 0.45F);
                    m.rightArm.yRot = Mth.lerp(k, m.rightArm.yRot, -0.2F);
                } else {
                    m.head.xRot += k * (-0.25F + Math.max(0.0F, Mth.sin(g * 0.6F)) * 0.45F);
                }
            }
            case FOLLOW -> {
                if (right) {
                    // forward, and a sweep that says "this way"
                    m.rightArm.xRot = Mth.lerp(k, m.rightArm.xRot, -1.55F);
                    m.rightArm.yRot = Mth.lerp(k, m.rightArm.yRot, -0.1F + Mth.sin(g * 0.35F) * 0.55F);
                } else {
                    m.head.yRot += k * Mth.sin(g * 0.35F) * 0.5F;
                    m.head.xRot -= k * 0.15F;
                }
            }
            case STOP -> {
                // the open hand up, palm forward
                if (right) {
                    m.rightArm.xRot = Mth.lerp(k, m.rightArm.xRot, -1.7F);
                    m.rightArm.yRot = Mth.lerp(k, m.rightArm.yRot, 0.0F);
                    m.rightArm.zRot = Mth.lerp(k, m.rightArm.zRot, 0.12F);
                }
                if (left) {
                    m.leftArm.xRot = Mth.lerp(k, m.leftArm.xRot, -1.7F);
                    m.leftArm.zRot = Mth.lerp(k, m.leftArm.zRot, -0.12F);
                }
            }
            case DANGER -> {
                // both arms waving crossed over the head
                float wave = Mth.sin(g * 0.9F) * 0.45F;
                if (right) {
                    m.rightArm.xRot = Mth.lerp(k, m.rightArm.xRot, -2.85F);
                    m.rightArm.zRot = Mth.lerp(k, m.rightArm.zRot, -0.15F + wave);
                }
                if (left) {
                    m.leftArm.xRot = Mth.lerp(k, m.leftArm.xRot, -2.85F);
                    m.leftArm.zRot = Mth.lerp(k, m.leftArm.zRot, 0.15F + wave);
                }
            }
            case POINT -> {
                if (right) {
                    // along the gaze
                    m.rightArm.xRot = Mth.lerp(k, m.rightArm.xRot, m.head.xRot - Mth.HALF_PI);
                    m.rightArm.yRot = Mth.lerp(k, m.rightArm.yRot, m.head.yRot);
                    m.rightArm.zRot = Mth.lerp(k, m.rightArm.zRot, 0.0F);
                } else {
                    // the chin points: a jerk of the head
                    m.head.xRot -= k * 0.25F * Math.max(0.0F, Mth.sin(g * 0.5F));
                }
            }
            case NOISE -> {
                if (right && left) {
                    // clapping
                    float clap = Math.abs(Mth.sin(g * 0.8F));
                    m.rightArm.xRot = Mth.lerp(k, m.rightArm.xRot, -1.25F);
                    m.rightArm.yRot = Mth.lerp(k, m.rightArm.yRot, -0.25F - clap * 0.35F);
                    m.leftArm.xRot = Mth.lerp(k, m.leftArm.xRot, -1.25F);
                    m.leftArm.yRot = Mth.lerp(k, m.leftArm.yRot, 0.25F + clap * 0.35F);
                } else if (s.swingAnimation <= 0.0F) {
                    // stomping
                    float stomp = Math.max(0.0F, Mth.sin(g * 0.55F));
                    m.rightLeg.xRot = -0.9F * stomp * k;
                }
            }
        }
    }
}
