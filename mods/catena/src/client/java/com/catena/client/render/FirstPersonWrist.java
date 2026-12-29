package com.catena.client.render;

import com.catena.client.ClientGame;
import com.catena.client.mixin.FirstPersonHandsInvoker;
import com.catena.game.MatchData;
import com.catena.net.Net;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Your own chained wrist in first person. Vanilla does not draw an empty off hand: here it does, with the cuff on, a
 * little raised, and it follows the chain when it is tight. The chain is drawn with the world, so the ring's place is
 * worked out here with the same transforms, through the hand's field of view and the view bobbing.
 */
public final class FirstPersonWrist {
    private FirstPersonWrist() {
    }

    /** How the off arm is held compared to vanilla's empty hand (view space: right, up, towards you). */
    private static final float RAISE = 0.175F;
    private static final float IN = 0.05F;
    private static final float AWAY = -0.1F;
    /** From here the cuff would hide the hand: it sits this much further up the arm (blocks). */
    private static final float UP_THE_ARM = 3.3F / 16.0F;

    /** Is there a cuff on this arm of the local player? */
    public static boolean cuffed(LocalPlayer me, HumanoidArm arm) {
        boolean chained = ClientGame.chained(me.getUUID());
        Net.Team team = ClientGame.mine();
        MatchData.Phase phase = ClientGame.phase();
        boolean race = team != null && !team.winner() && (phase == MatchData.Phase.RUNNING || phase == MatchData.Phase.FINISHED);
        if (!chained && !race) {
            return false;
        }
        return arm != me.getMainArm() || ClientGame.mates(me.getUUID()).size() > 1;
    }

    private static boolean map(ItemStack main) {
        return main.getItem() instanceof MapItem;
    }

    /** The off hand is empty and nothing else uses the arm: it is ours to draw. */
    private static boolean ours(ItemStack main, ItemStack off) {
        return off.isEmpty() && !map(main);
    }

    /** After vanilla drew the hands: the empty off hand (the pose stack still has the lag of the view on it). */
    public static void draw(FirstPersonHandsInvoker hands, float partial, PoseStack poseStack, SubmitNodeCollector collector, PlayerRenderState player,
                            FirstPersonHandsAndItemsRenderState state) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer me = mc.player;
        AvatarRenderState avatar = player.avatarRenderState;
        if (me == null || avatar == null || state.isScoping || state.handRenderSelection == null || !state.handRenderSelection.renderOffHand
                || !me.isAlive() || !ours(state.mainHandItem, state.offHandItem)) {
            return;
        }
        HumanoidArm arm = avatar.mainArm.getOpposite();
        if (!cuffed(me, arm)) {
            return;
        }
        CameraRenderState camera = mc.gameRenderer.gameRenderState().levelRenderState.cameraRenderState;
        poseStack.pushPose();
        hold(poseStack, arm, me, partial, camera);
        hands.catena$hand(poseStack, collector, avatar.lightCoords, arm, player);
        poseStack.popPose();
    }

    /** The cuff on an arm vanilla (or this class) has just drawn. */
    public static void cuff(PoseStack poseStack, SubmitNodeCollector collector, int light, HumanoidArm arm, AvatarRenderState avatar) {
        LocalPlayer me = Minecraft.getInstance().player;
        if (me == null || !cuffed(me, arm)) {
            return;
        }
        Net.Team team = ClientGame.mine();
        poseStack.pushPose();
        joint(poseStack, arm);
        ShackleLayer.cuff(poseStack, collector, arm, avatar.skin.model() == PlayerModelType.SLIM, team == null ? 0xC0C0C0 : ClientGame.rgb(team.id()), light,
                OverlayTexture.NO_OVERLAY);
        poseStack.popPose();
    }

    /** Where the cuff goes: the arm's own joint, as vanilla poses it for the hand view, and a bit up the arm. */
    private static void joint(PoseStack ps, HumanoidArm arm) {
        float inv = arm == HumanoidArm.RIGHT ? 1.0F : -1.0F;
        ps.translate(inv * -5.0F / 16.0F, 2.0F / 16.0F, 0.0F);
        ps.last().rotate(new org.joml.Quaternionf().rotationZ(0.1F * inv));
        ps.translate(0.0F, -UP_THE_ARM, 0.0F);
    }

    /** Where the off arm is held: vanilla's empty hand, a little higher, moved by the chain. */
    private static void hold(PoseStack ps, HumanoidArm arm, LocalPlayer me, float partial, CameraRenderState camera) {
        float inv = arm == HumanoidArm.RIGHT ? 1.0F : -1.0F;
        float x = inv * (0.64F - IN);
        float y = -0.6F + RAISE;
        float z = -0.72F + AWAY;
        float tilt = 0.0F;
        float roll = 0.0F;
        Anims.Anim a = Anims.get(me.getId());
        if (a != null) {
            long now = me.level().getGameTime();
            float pull = a.pull(arm, partial);
            Vec3 d = a.dir(arm, partial);
            Vector3f v = new Matrix4f(camera.viewRotationMatrix).transformDirection(new Vector3f((float) d.x, (float) d.y, (float) d.z));
            float reach = 0.13F * pull;
            x += v.x * reach;
            y += v.y * reach * 0.8F;
            z += Math.min(0.06F, v.z * reach);
            if (pull > 0.9F) {
                float t = now + partial;
                x += Mth.sin(t * 2.3F) * 0.004F;
                y += Mth.sin(t * 3.1F) * 0.004F;
            }
            float gave = a.gave(now, partial);
            if (gave < 9.0F) {
                float t = gave / 9.0F;
                float k = t < 0.28F ? Mth.sin(t / 0.28F * Mth.HALF_PI) : 1.0F - (t - 0.28F) / 0.72F;
                x -= inv * 0.16F * k;
                y += 0.17F * k;
                z += 0.2F * k;
                tilt = 26.0F * k;
                roll = inv * -14.0F * k;
            }
            float took = a.took(now, partial);
            if (took < 10.0F) {
                float k = Mth.sin(Math.min(1.0F, took / 2.0F) * Mth.HALF_PI) * (1.0F - took / 10.0F);
                x += v.x * 0.2F * k;
                y += v.y * 0.16F * k + 0.05F * k;
                z += Math.min(0.08F, v.z * 0.22F) * k;
            }
        }
        ps.translate(x, y, z);
        ps.rotateDegrees(Axis.XP, tilt);
        ps.rotateDegrees(Axis.ZP, roll);
        rest(ps, inv);
    }

    /** The rest of vanilla's transforms for a bare hand (FirstPersonHandsAndItemsRenderer.renderPlayerArm, not swinging). */
    private static void rest(PoseStack ps, float inv) {
        ps.rotateDegrees(Axis.YP, inv * 45.0F);
        ps.translate(inv * -1.0F, 3.6F, 3.5F);
        ps.rotateDegrees(Axis.ZP, inv * 120.0F);
        ps.rotateDegrees(Axis.XP, 200.0F);
        ps.rotateDegrees(Axis.YP, inv * -135.0F);
        ps.translate(inv * 5.6F, 0.0F, 0.0F);
    }

    /** The ring of the cuff of the local player's {@code arm}, in the world, so that the chain starts from it on the screen. */
    public static Vec3 ring(Minecraft mc, LocalPlayer me, HumanoidArm arm, float partial, CameraRenderState camera) {
        PoseStack ps = new PoseStack();
        ps.rotateDegrees(Axis.XP, (me.getViewXRot(partial) - Mth.lerp(partial, me.xBobO, me.xBob)) * 0.1F);
        ps.rotateDegrees(Axis.YP, (me.getViewYRot(partial) - Mth.lerp(partial, me.yBobO, me.yBob)) * 0.1F);
        boolean main = arm == me.getMainArm();
        ItemStack inMain = me.getMainHandItem();
        ItemStack inOff = me.getOffhandItem();
        float inv = arm == HumanoidArm.RIGHT ? 1.0F : -1.0F;
        Vector3f h;
        if (main ? inMain.isEmpty() : ours(inMain, inOff)) {
            if (main) {
                ps.translate(inv * 0.64F, -0.6F, -0.72F);
                rest(ps, inv);
            } else {
                hold(ps, arm, me, partial, camera);
            }
            joint(ps, arm);
            boolean slim = me.getSkin().model() == PlayerModelType.SLIM;
            h = ps.last().pose().transformPosition(ShackleLayer.ring(arm, slim));
        } else {
            // a hand full of something: from below it
            h = ps.last().pose().transformPosition(new Vector3f(inv * 0.62F, -0.62F, -0.74F));
        }
        // the hand pass has its own field of view, and both passes bob: the ring must land on the same spot of the screen
        Matrix4f bob = bob(mc, camera);
        float tanWorld = 1.0F / camera.projectionMatrix.m11();
        float tanHand = (float) Math.tan(Math.toRadians(camera.hudFov) * 0.5);
        float r = tanHand > 1.0E-4F ? tanWorld / tanHand : 1.0F;
        Vector3f v = bob.transformPosition(h);
        v.x *= r;
        v.y *= r;
        new Matrix4f(bob).invert().transformPosition(v);
        new Matrix4f(camera.viewRotationMatrix).invert().transformDirection(v);
        return camera.pos.add(v.x, v.y, v.z);
    }

    /** GameRenderer.bobView. */
    private static Matrix4f bob(Minecraft mc, CameraRenderState camera) {
        Matrix4f m = new Matrix4f();
        if (!mc.options.bobView().get() || !camera.entityRenderState.isPlayer) {
            return m;
        }
        float walk = camera.entityRenderState.backwardsInterpolatedWalkDistance * Mth.PI;
        float bob = camera.entityRenderState.bob;
        m.translate(Mth.sin(walk) * bob * 0.5F, -Math.abs(Mth.cos(walk) * bob), 0.0F);
        m.rotateZ(Mth.sin(walk) * bob * 3.0F * Mth.DEG_TO_RAD);
        m.rotateX(Math.abs(Mth.cos(walk - 0.2F) * bob) * 5.0F * Mth.DEG_TO_RAD);
        return m;
    }
}
