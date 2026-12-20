package com.letale.client.leprosy;

import com.letale.entity.LeperPiece;
import com.letale.leprosy.LeperPart;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.phys.Vec3;

/**
 * A leper's piece on the ground: the cartoon bit, big enough to see, tinted with the colour of his
 * skin; the arm and the leg are his own, with his skin. It rolls as it goes; the eye turns to look at
 * whoever is nearest.
 */
public class LeperPieceRenderer extends EntityRenderer<LeperPiece, LeperPieceRenderer.State> {
    /** The small bits are drawn this much bigger than on the face. */
    private static final float BIG = 2.4F;
    private final ModelPart arm;
    private final ModelPart armSlim;
    private final ModelPart leg;

    public static class State extends EntityRenderState {
        public LeperPart part = LeperPart.NOSE;
        public float yaw;
        public float roll;
        public Identifier skin = DefaultPlayerSkin.getDefaultTexture();
        public boolean slim;
        public int tone = SkinTone.DEFAULT;
        /** Where the nearest player is, seen from the piece: yaw and pitch (degrees); NaN if nobody. */
        public float lookYaw = Float.NaN;
        public float lookPitch;
        public float time;
    }

    public LeperPieceRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.15F;
        this.arm = loose(context.bakeLayer(ModelLayers.PLAYER).getChild("left_arm"));
        this.armSlim = loose(context.bakeLayer(ModelLayers.PLAYER_SLIM).getChild("left_arm"));
        this.leg = loose(context.bakeLayer(ModelLayers.PLAYER).getChild("left_leg"));
    }

    private static ModelPart loose(ModelPart p) {
        p.setInitialPose(PartPose.ZERO);
        p.resetPose();
        return p;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(LeperPiece e, State s, float partial) {
        super.extractRenderState(e, s, partial);
        s.part = e.part();
        s.yaw = e.getYRot();
        s.roll = Mth.lerp(partial, e.oRoll, e.roll);
        s.time = e.tickCount + partial;
        PlayerSkin skin = skinOf(e.owner());
        s.skin = skin.body().texturePath();
        s.slim = skin.model() == PlayerModelType.SLIM;
        s.tone = SkinTone.of(s.skin);
        s.lookYaw = Float.NaN;
        if (s.part == LeperPart.EYE) {
            Player near = e.level().getNearestPlayer(e, 12.0);
            if (near != null) {
                Vec3 d = near.getEyePosition(partial).subtract(e.getPosition(partial).add(0.0, 0.15, 0.0));
                s.lookYaw = (float) (Mth.atan2(d.x, d.z) * Mth.RAD_TO_DEG);
                s.lookPitch = (float) (Mth.atan2(d.y, d.horizontalDistance()) * Mth.RAD_TO_DEG);
            }
        }
    }

    private static PlayerSkin skinOf(UUID owner) {
        if (owner == null) {
            return DefaultPlayerSkin.getDefaultSkin();
        }
        ClientPacketListener connection = Minecraft.getInstance().getConnection();
        PlayerInfo info = connection != null ? connection.getPlayerInfo(owner) : null;
        return info != null ? info.getSkin() : DefaultPlayerSkin.get(owner);
    }

    @Override
    public void submit(State s, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        RenderType bits = RenderTypes.entityCutout(LeperBits.TEXTURE);
        int light = s.lightCoords;
        poseStack.pushPose();
        poseStack.translate(0.0F, 0.15F, 0.0F);
        switch (s.part) {
            case EYE -> {
                // it rolls, but it always looks at you
                if (!Float.isNaN(s.lookYaw)) {
                    poseStack.rotateDegrees(com.mojang.math.Axis.YP, (s.lookYaw + 180.0F));
                    poseStack.rotateDegrees(com.mojang.math.Axis.XP, (s.lookPitch));
                } else {
                    poseStack.rotateDegrees(com.mojang.math.Axis.YP, (-s.yaw));
                    poseStack.rotateDegrees(com.mojang.math.Axis.XP, (s.roll));
                }
                poseStack.scale(-BIG, -BIG, BIG);
                collector.submitModelPart(LeperBits.GROUND_EYE, poseStack, bits, light, OverlayTexture.NO_OVERLAY, null, -1);
                poseStack.translate(0.25F * Mth.sin(s.time * 0.7F) / 16.0F, 0.2F * Mth.sin(s.time * 0.9F) / 16.0F, 0.0F);
                collector.submitModelPart(LeperBits.GROUND_PUPIL, poseStack, bits, light, OverlayTexture.NO_OVERLAY, null, -1);
            }
            case ARM, LEG -> {
                // his own arm (or leg), lying on the ground, with his skin
                poseStack.rotateDegrees(com.mojang.math.Axis.YP, (-s.yaw));
                poseStack.rotateDegrees(com.mojang.math.Axis.XP, (90.0F + s.roll * 0.35F));
                poseStack.scale(-1.0F, -1.0F, 1.0F);
                ModelPart part = s.part == LeperPart.LEG ? this.leg : (s.slim ? this.armSlim : this.arm);
                float cx = s.part == LeperPart.LEG ? 0.0F : (s.slim ? 0.5F : 1.0F);
                float cy = s.part == LeperPart.LEG ? 6.0F : 4.0F;
                poseStack.translate(-cx / 16.0F, -cy / 16.0F, 0.0F);
                collector.submitModelPart(part, poseStack, RenderTypes.entityTranslucent(s.skin), light, OverlayTexture.NO_OVERLAY, null, -1);
            }
            default -> {
                poseStack.rotateDegrees(com.mojang.math.Axis.YP, (-s.yaw));
                poseStack.rotateDegrees(com.mojang.math.Axis.XP, (s.roll));
                poseStack.scale(-BIG, -BIG, BIG);
                switch (s.part) {
                    case EAR_L, EAR_R -> collector.submitModelPart(LeperBits.GROUND_EAR, poseStack, bits, light, OverlayTexture.NO_OVERLAY, null, s.tone);
                    case NOSE -> collector.submitModelPart(LeperBits.GROUND_NOSE, poseStack, bits, light, OverlayTexture.NO_OVERLAY, null, s.tone);
                    case TEETH -> collector.submitModelPart(LeperBits.GROUND_TEETH, poseStack, bits, light, OverlayTexture.NO_OVERLAY, null, -1);
                    case FINGERS -> {
                        for (int i = -1; i <= 1; i++) {
                            poseStack.pushPose();
                            poseStack.translate(i * 1.15F / 16.0F, 0.0F, (i == 0 ? 0.4F : -0.2F) / 16.0F);
                            poseStack.rotateDegrees(com.mojang.math.Axis.ZP, (i * 14.0F));
                            collector.submitModelPart(LeperBits.GROUND_FINGER, poseStack, bits, light, OverlayTexture.NO_OVERLAY, null, s.tone);
                            poseStack.popPose();
                        }
                    }
                    default -> {
                    }
                }
            }
        }
        poseStack.popPose();
        super.submit(s, poseStack, collector, camera);
    }
}
