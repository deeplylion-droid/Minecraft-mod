package com.canta.client.render;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.Pose;

/** The singer: the microphone in front of the mouth wherever she looks, and the free hand that goes with the song. */
public final class Poses {
    private Poses() {
    }

    /** Vanilla's arm holding an item: the microphone is made for this pose. */
    private static final float HOLD = -0.314F;

    public static void apply(PlayerModel m, AvatarRenderState s) {
        SingerVisual v = s.getData(SingerVisual.KEY);
        if (v == null || v.arm == null || s.isSpectator || s.pose == Pose.SLEEPING || s.isFallFlying || s.isVisuallySwimming) {
            return;
        }
        boolean right = v.arm == HumanoidArm.RIGHT;
        ModelPart arm = right ? m.rightArm : m.leftArm;
        ModelPart other = right ? m.leftArm : m.rightArm;
        if (s.swingAnimation > 0.0F && s.mainArm == v.arm || s.isUsingItem) {
            return;
        }
        arm.xRot = HOLD + m.head.xRot;
        arm.yRot = 0.0F;
        arm.zRot = 0.0F;
        boolean free = right ? s.leftHandItemState.isEmpty() : s.rightHandItemState.isEmpty();
        if (v.sings && free && s.swingAnimation <= 0.0F && s.walkAnimationSpeed < 0.3F && !s.isPassenger && !s.isCrouching) {
            // like a diva: the hand opens to the side and comes back
            float t = v.time * 0.11F;
            float side = right ? -1.0F : 1.0F;
            other.zRot = side * (0.75F + 0.35F * Mth.sin(t));
            other.xRot = -0.55F - 0.3F * Mth.sin(t * 0.5F + 1.0F);
            other.yRot = 0.0F;
        }
    }
}
