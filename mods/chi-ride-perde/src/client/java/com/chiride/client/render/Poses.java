package com.chiride.client.render;

import com.chiride.game.Costume;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Pose;

/** Who laughs shakes and bends; the giant heads; the dance. */
public final class Poses {
    private Poses() {
    }

    private static final float HEAD = 1.25F;

    public static void apply(PlayerModel m, AvatarRenderState s) {
        ClownVisual v = s.getData(ClownVisual.KEY);
        if (v == null || s.isSpectator) {
            return;
        }
        if (v.head > 0.0F) {
            float k = 1.0F + HEAD * v.head;
            m.head.xScale = k;
            m.head.yScale = k;
            m.head.zScale = k;
        }
        if (s.pose == Pose.SLEEPING || s.isFallFlying || s.isVisuallySwimming || s.isPassenger) {
            return;
        }
        boolean free = s.swingAnimation <= 0.0F && !s.isUsingItem;
        if (v.dance > 0.0F && free && !s.isCrouching) {
            dance(m, v);
        }
        if (v.laugh > 0.0F && free) {
            // hands on the belly, the shoulders go up and down; with the bow tie and the big gloves there is no room: arms open
            float k = v.laugh;
            float shake = Mth.sin(v.time * 1.9F);
            boolean bow = v.has(Costume.BOW);
            float forward = (bow ? -0.6F : -0.85F) + 0.06F * shake;
            float in = bow ? 0.0F : 0.4F;
            float open = bow ? 0.2F : 0.0F;
            m.rightArm.xRot = Mth.lerp(k, m.rightArm.xRot, forward);
            m.rightArm.yRot = Mth.lerp(k, m.rightArm.yRot, -in);
            m.rightArm.zRot = Mth.lerp(k, m.rightArm.zRot, open);
            m.leftArm.xRot = Mth.lerp(k, m.leftArm.xRot, forward);
            m.leftArm.yRot = Mth.lerp(k, m.leftArm.yRot, in);
            m.leftArm.zRot = Mth.lerp(k, m.leftArm.zRot, -open);
            m.head.xRot = Mth.lerp(k, m.head.xRot, -0.35F + 0.13F * shake);
            m.head.zRot += 0.07F * k * Mth.sin(v.time * 0.6F);
            float up = 0.35F * k * Math.abs(shake);
            m.rightArm.y -= up;
            m.leftArm.y -= up;
            m.head.y -= up;
        }
    }

    /** Somebody's uncle at a wedding. */
    private static void dance(PlayerModel m, ClownVisual v) {
        float k = v.dance;
        float a = Mth.sin(v.beat);
        float b = Mth.sin(v.beat * 0.5F);
        float up = Math.abs(a);
        // the gloves pass beside the wig, the nose and the bow tie
        m.rightArm.xRot = Mth.lerp(k, m.rightArm.xRot, -1.0F - 0.7F * a);
        m.leftArm.xRot = Mth.lerp(k, m.leftArm.xRot, -1.0F + 0.7F * a);
        m.rightArm.yRot = Mth.lerp(k, m.rightArm.yRot, 0.4F + 0.15F * b);
        m.leftArm.yRot = Mth.lerp(k, m.leftArm.yRot, -0.4F + 0.15F * b);
        m.rightArm.zRot = Mth.lerp(k, m.rightArm.zRot, 0.0F);
        m.leftArm.zRot = Mth.lerp(k, m.leftArm.zRot, 0.0F);
        m.rightLeg.xRot = Mth.lerp(k, m.rightLeg.xRot, a > 0.0F ? -0.75F * a : 0.0F);
        m.leftLeg.xRot = Mth.lerp(k, m.leftLeg.xRot, a < 0.0F ? 0.75F * a : 0.0F);
        m.head.zRot += k * 0.12F * b;
        m.head.xRot += k * 0.12F * up;
        // a hop and a turn of the hips
        m.root().y -= k * 1.3F * up;
        m.root().yRot += k * 0.35F * b;
        m.root().zRot += k * 0.05F * a;
    }
}
