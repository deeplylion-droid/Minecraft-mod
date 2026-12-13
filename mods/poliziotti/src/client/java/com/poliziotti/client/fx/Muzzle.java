package com.poliziotti.client.fx;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Where the front of a gun is in the world. In first person it is the exact point of the item model drawn by
 * vanilla in the hand pass: the same chain of transforms (the arm, the bow pose while the item is in use, the
 * model's first-person display), then brought from the hand's field of view to the world's (view bobbing is
 * left out). Checked against screenshots of the water pistol. For everybody else it is an estimate on the
 * raised arm of the player model.
 */
public final class Muzzle {
    private Muzzle() {
    }

    /** A first-person display transform (right hand) as written in the item model's JSON. */
    public record Display(float rx, float ry, float rz, float tx, float ty, float tz, float scale) {
    }

    /** {@code water_pistol_using.json}, and the front of its barrel (model pixels). */
    public static final Display WATER_USING = new Display(23.5F, 8.5F, 5.0F, -0.8F, 1.95F, -5.3F, 0.74F);
    public static final Vector3f WATER_TIP = new Vector3f(8.0F, 10.2F, 0.7F);
    /** {@code taser_3d.json} (after the shot the taser is no longer in use), and its two prongs. */
    public static final Display TASER_IDLE = new Display(1.0F, 4.0F, 0.0F, 0.1F, 2.15F, -4.45F, 0.74F);
    public static final Vector3f TASER_LEFT = new Vector3f(7.2F, 10.0F, 1.6F);
    public static final Vector3f TASER_RIGHT = new Vector3f(8.8F, 10.0F, 1.6F);

    public static HumanoidArm arm(Player p, InteractionHand hand) {
        return hand == InteractionHand.MAIN_HAND ? p.getMainArm() : p.getMainArm().getOpposite();
    }

    /** Is this player seen from their own eyes right now? */
    public static boolean firstPerson(Minecraft mc, Player p) {
        return p == mc.player && mc.getCameraEntity() == p && mc.options.getCameraType().isFirstPerson();
    }

    /**
     * A point of the held item model (pixels), in the world, for yourself in first person. {@code using} adds
     * vanilla's bow pose (the gun raised in front of the eyes).
     */
    public static Vec3 firstPerson(Minecraft mc, LocalPlayer p, HumanoidArm arm, boolean using, Display d, Vector3f px, float partial,
                                   CameraRenderState camera) {
        PoseStack ps = new PoseStack();
        int inv = arm == HumanoidArm.RIGHT ? 1 : -1;
        ps.translate(inv * 0.56F, -0.52F, -0.72F);
        if (using) {
            ps.translate(inv * -0.2785682F, 0.18344387F, 0.15731531F);
            ps.rotateDegrees(Axis.XP, -13.935F);
            ps.rotateDegrees(Axis.YP, inv * 35.3F);
            ps.rotateDegrees(Axis.ZP, inv * -9.785F);
            float held = p.getTicksUsingItem() + partial - 1.0F;
            float power = held / 20.0F;
            power = Math.min(1.0F, (power * power + power * 2.0F) / 3.0F);
            if (power > 0.1F) {
                ps.translate(0.0F, Mth.sin((held - 0.1F) * 1.3F) * (power - 0.1F) * 0.004F, 0.0F);
            }
            ps.translate(0.0F, 0.0F, power * 0.04F);
            ps.scale(1.0F, 1.0F, 1.0F + power * 0.2F);
            ps.rotateDegrees(Axis.YN, inv * 45.0F);
        }
        // ItemTransform.apply (the left hand mirrors the translation and two of the rotations)
        ps.translate(inv * d.tx() / 16.0F, d.ty() / 16.0F, d.tz() / 16.0F);
        ps.last().rotate(new Quaternionf().rotationXYZ(d.rx() * Mth.DEG_TO_RAD, inv * d.ry() * Mth.DEG_TO_RAD, inv * d.rz() * Mth.DEG_TO_RAD));
        ps.scale(d.scale(), d.scale(), d.scale());
        ps.translate(-0.5F, -0.5F, -0.5F);
        Vector3f h = ps.last().pose().transformPosition(new Vector3f(px).div(16.0F));
        // the hand pass has its own field of view: the point must land on the same spot of the screen
        float tanWorld = 1.0F / camera.projectionMatrix.m11();
        float tanHand = (float) Math.tan(Math.toRadians(camera.hudFov) * 0.5);
        float k = tanWorld > 1.0E-4F ? tanHand / tanWorld : 1.0F;
        Vector3f view = new Vector3f(h.x / k, h.y / k, h.z);
        new Matrix4f(camera.viewRotationMatrix).invert().transformDirection(view);
        return camera.pos.add(view.x, view.y, view.z);
    }

    /** About where the front of a gun is when a player holds it up with both hands (the bow pose). */
    public static Vec3 thirdPerson(Player p, HumanoidArm arm, float partial, double reach) {
        float bodyYaw = Mth.lerp(partial, p.yBodyRotO, p.yBodyRot) * Mth.DEG_TO_RAD;
        Vec3 right = new Vec3(-Mth.cos(bodyYaw), 0.0, -Mth.sin(bodyYaw)).scale(arm == HumanoidArm.RIGHT ? 1.0 : -1.0);
        double scale = p.getScale() * 0.9375;
        Vec3 shoulder = p.getPosition(partial).add(0.0, (p.isCrouching() ? 1.1 : 1.375) * scale, 0.0).add(right.scale(0.3125 * scale));
        Vec3 look = p.getViewVector(partial);
        // the arm points along the look; the gun sits on top of the fist and sticks out in front of it
        Vec3 up = look.cross(right).normalize();
        if (up.y < 0.0) {
            up = up.scale(-1.0);
        }
        return shoulder.add(look.scale(reach * scale)).add(up.scale(0.07 * scale)).add(right.scale(-0.08 * scale));
    }
}
