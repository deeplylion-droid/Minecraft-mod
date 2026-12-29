package com.catena.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.phys.Vec3;

/** The body on a chain: the wrist follows it when it is tight, the legs dangle, a yank swings the arm; and the need. */
public final class Poses {
    private Poses() {
    }

    /** How far a cuffed arm stays away from the body when nothing pulls it (radians). */
    private static final float HIP = 0.17F;

    public static void apply(PlayerModel m, AvatarRenderState s, ChainVisual v) {
        boolean upright = s.pose != Pose.SLEEPING && s.pose != Pose.SWIMMING && s.pose != Pose.FALL_FLYING && s.swimAmount < 0.1F && s.deathTime <= 0.0F;
        if (!upright) {
            return;
        }
        if (v.sack > 0.01F) {
            sack(m, v);
        }
        if (v.need > 0 && !s.isCrouching && v.sack < 0.5F) {
            need(m, s, v);
        }
        // the iron is thick: with the arm hanging straight down the cuff would go into the hip
        if (v.left) {
            m.leftArm.zRot -= HIP * (1.0F - v.leftPull);
        }
        if (v.right) {
            m.rightArm.zRot += HIP * (1.0F - v.rightPull);
        }
        float yaw = s.bodyRot * Mth.DEG_TO_RAD;
        arm(m.leftArm, v.left, v.leftPull, v.leftDir, yaw, v.off == HumanoidArm.LEFT ? v : null, v);
        arm(m.rightArm, v.right, v.rightPull, v.rightDir, yaw, v.off == HumanoidArm.RIGHT ? v : null, v);
        if (v.took < 10.0F) {
            // jolted towards the other
            float k = (1.0F - v.took / 10.0F) * Mth.sin(Math.min(1.0F, v.took / 3.0F) * Mth.HALF_PI);
            m.head.xRot += 0.45F * k * (v.hang > 0.5F ? -1.0F : 1.0F);
            m.head.zRot += 0.3F * k * Mth.sin(v.took * 1.3F);
        }
        if (v.hang > 0.01F) {
            // hanging: the legs swing by themselves
            float a = v.time * 0.16F;
            m.rightLeg.xRot = Mth.lerp(v.hang, m.rightLeg.xRot, Mth.sin(a) * 0.38F + 0.08F);
            m.leftLeg.xRot = Mth.lerp(v.hang, m.leftLeg.xRot, Mth.sin(a + 2.4F) * 0.38F + 0.08F);
            m.rightLeg.zRot = Mth.lerp(v.hang, m.rightLeg.zRot, 0.09F);
            m.leftLeg.zRot = Mth.lerp(v.hang, m.leftLeg.zRot, -0.09F);
        }
    }

    /** The arm along {@code dir} (world), {@code pull} of the way; {@code own} = this arm gives the yanks. */
    private static void arm(ModelPart arm, boolean cuffed, float pull, Vec3 dir, float yaw, ChainVisual own, ChainVisual v) {
        float time = v.time;
        float w = cuffed ? Math.max(pull, v.sack) : pull;
        double dx = dir.x, dy = dir.y, dz = dir.z;
        if (own != null && own.gave < 9.0F) {
            // the yank: the fist goes back over the shoulder, then down again
            float t = own.gave / 9.0F;
            float k = t < 0.3F ? t / 0.3F : 1.0F - (t - 0.3F) / 0.7F;
            k = Mth.clamp(k, 0.0F, 1.0F);
            double back = 1.0 - 1.75 * k;
            dx *= back;
            dz *= back;
            dy = dy * (1.0 - k) + 0.9 * k;
            w = Math.max(w, k);
        }
        if (w < 0.01F) {
            return;
        }
        double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (len < 1.0E-4) {
            return;
        }
        float c = Mth.cos(yaw);
        float s = Mth.sin(yaw);
        // from the world to the model (which is upside down and turned)
        float mx = (float) ((dx * c + dz * s) / len);
        float my = (float) (-dy / len);
        float mz = (float) ((dx * s - dz * c) / len);
        if (v.sack > 0.01F) {
            // on his back, dragged by the wrist: the arm goes straight above the head
            float up = 0.22F;
            mx = Mth.lerp(v.sack, mx, 0.0F);
            my = Mth.lerp(v.sack, my, -Mth.sqrt(1.0F - up * up));
            mz = Mth.lerp(v.sack, mz, -up);
        }
        // where the arm points now
        float cx = Mth.cos(arm.xRot);
        float sx = Mth.sin(arm.xRot);
        float vx = sx * Mth.sin(arm.yRot);
        float vy = cx;
        float vz = sx * Mth.cos(arm.yRot);
        float rx = vx * Mth.cos(arm.zRot) - vy * Mth.sin(arm.zRot);
        float ry = vx * Mth.sin(arm.zRot) + vy * Mth.cos(arm.zRot);
        float smooth = w * w * (3.0F - 2.0F * w);
        float px = Mth.lerp(smooth, rx, mx);
        float py = Mth.lerp(smooth, ry, my);
        float pz = Mth.lerp(smooth, vz, mz);
        float pl = Mth.sqrt(px * px + py * py + pz * pz);
        if (pl < 0.05F) {
            return;
        }
        px /= pl;
        py /= pl;
        pz /= pl;
        float tremble = w > 0.9F ? Mth.sin(time * 1.9F) * 0.025F : 0.0F;
        arm.xRot = -(float) Math.acos(Mth.clamp(py, -1.0F, 1.0F)) + tremble;
        arm.yRot = (float) Mth.atan2(-px, -pz);
        arm.zRot = 0.0F;
    }

    /** The whole body: on his back, his head towards who drags him, bumping along. After the renderer has turned the model. */
    public static void lay(AvatarRenderState state, PoseStack ps) {
        ChainVisual v = state.getData(ChainVisual.KEY);
        if (v == null || v.gui || v.sack < 0.01F) {
            return;
        }
        // turned so that his back is towards the other: lying down, the head goes that way
        float to = (float) (Mth.atan2(v.drag.x, -v.drag.z) * Mth.RAD_TO_DEG);
        ps.rotateDegrees(Axis.YP, -Mth.wrapDegrees(to - state.bodyRot) * v.sack);
        float bump = Mth.sin(v.slid * 5.3F);
        ps.translate(0.0F, (0.15F + Math.max(0.0F, bump) * 0.05F) * v.sack, -1.15F * v.sack);
        ps.rotateDegrees(Axis.XP, 90.0F * v.sack);
        ps.rotateDegrees(Axis.YP, Mth.sin(v.slid * 2.1F) * 7.0F * v.sack);
    }

    /** Limp: the legs apart, trailing, the free arm wherever it falls, the head that knocks about. */
    private static void sack(PlayerModel m, ChainVisual v) {
        float k = v.sack;
        float a = v.slid * 4.1F;
        m.rightLeg.xRot = Mth.lerp(k, m.rightLeg.xRot, -0.05F + Math.max(0.0F, Mth.sin(a)) * -0.16F);
        m.leftLeg.xRot = Mth.lerp(k, m.leftLeg.xRot, -0.05F + Math.max(0.0F, Mth.sin(a + 2.2F)) * -0.16F);
        m.rightLeg.zRot = Mth.lerp(k, m.rightLeg.zRot, 0.17F);
        m.leftLeg.zRot = Mth.lerp(k, m.leftLeg.zRot, -0.12F);
        m.rightLeg.yRot = Mth.lerp(k, m.rightLeg.yRot, 0.25F);
        m.leftLeg.yRot = Mth.lerp(k, m.leftLeg.yRot, -0.25F);
        boolean left = v.off == HumanoidArm.LEFT;
        ModelPart free = left ? m.rightArm : m.leftArm;
        free.xRot = Mth.lerp(k, free.xRot, -0.12F - Math.max(0.0F, Mth.sin(a + 1.0F)) * 0.12F);
        free.yRot = Mth.lerp(k, free.yRot, 0.0F);
        free.zRot = Mth.lerp(k, free.zRot, (left ? 1.0F : -1.0F) * (0.75F + Mth.sin(v.slid * 1.7F) * 0.2F));
        m.head.xRot = Mth.lerp(k, m.head.xRot, -0.18F - Math.max(0.0F, Mth.sin(v.slid * 5.3F)) * 0.14F);
        m.head.yRot = Mth.lerp(k, m.head.yRot, Mth.sin(v.slid * 1.3F) * 0.5F);
        m.head.zRot = Mth.lerp(k, m.head.zRot, Mth.sin(v.slid * 2.7F) * 0.12F);
    }

    /** He really has to go: knees together, both hands behind, never still. */
    private static void need(PlayerModel m, AvatarRenderState s, ChainVisual v) {
        float hop = Mth.sin(v.time * 0.9F);
        m.rightLeg.zRot = -0.13F;
        m.leftLeg.zRot = 0.13F;
        m.rightLeg.xRot = m.rightLeg.xRot * 0.45F + hop * 0.12F;
        m.leftLeg.xRot = m.leftLeg.xRot * 0.45F - hop * 0.12F;
        ModelPart free = v.off == HumanoidArm.LEFT ? m.rightArm : m.leftArm;
        float side = v.off == HumanoidArm.LEFT ? 1.0F : -1.0F;
        free.xRot = 0.62F + hop * 0.05F;
        free.yRot = 0.0F;
        free.zRot = -0.28F * side;
        m.head.zRot += Mth.sin(v.time * 0.45F) * 0.09F;
    }
}
