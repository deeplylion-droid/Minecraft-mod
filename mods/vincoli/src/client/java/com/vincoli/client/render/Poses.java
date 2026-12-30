package com.vincoli.client.render;

import com.vincoli.vincolo.Vincolo;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Pose;

/** How a player stands with his constraints: wrists tied in front, the slow waddle of the snail, heavy feet. */
public final class Poses {
    private Poses() {
    }

    /** Tied arms: forward and turned in, so the two wrists meet in front of the belly. The rope is made for this pose only. */
    private static final float TIED_X = -0.78F;
    private static final float TIED_Y = 0.62F;

    public static void apply(PlayerModel m, AvatarRenderState s) {
        BodyVisual v = s.getData(BodyVisual.KEY);
        if (v == null || s.isSpectator || s.pose == Pose.SLEEPING) {
            return;
        }
        if (v.has(Vincolo.MANI_LEGATE)) {
            m.rightArm.xRot = m.leftArm.xRot = TIED_X;
            m.rightArm.yRot = -TIED_Y;
            m.leftArm.yRot = TIED_Y;
            m.rightArm.zRot = m.leftArm.zRot = 0.0F;
        }
        if (v.has(Vincolo.NIENTE_SALTO) && !s.isFallFlying && !s.isVisuallySwimming) {
            // the feet are heavy: short steps, the body goes with them
            m.rightLeg.xRot *= 0.6F;
            m.leftLeg.xRot *= 0.6F;
        }
        if (v.has(Vincolo.CIECO) && !v.has(Vincolo.MANI_LEGATE) && s.swingAnimation <= 0.0F && !s.isUsingItem && s.rightHandItemState.isEmpty() && s.leftHandItemState.isEmpty()
                && !s.isFallFlying && !s.isVisuallySwimming) {
            // the arms in front, feeling for the walls
            float sway = Mth.sin(v.time * 0.12F) * 0.14F;
            m.rightArm.xRot = -1.35F + Mth.sin(v.time * 0.17F) * 0.1F;
            m.leftArm.xRot = -1.35F - Mth.sin(v.time * 0.15F + 1.0F) * 0.1F;
            m.rightArm.yRot = -0.12F + sway;
            m.leftArm.yRot = 0.12F + sway;
            m.rightArm.zRot = m.leftArm.zRot = 0.0F;
        }
    }
}
