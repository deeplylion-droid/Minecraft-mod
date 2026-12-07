package com.natale.client.costume;

import com.mojang.blaze3d.vertex.PoseStack;
import com.natale.role.ModData;
import com.natale.role.Role;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.PlayerModelType;

/** Your own arm in first person: Santa's red sleeve with the fur cuff and the glove, an elf's sleeve and bare hand. */
public final class FirstPerson {
    private FirstPerson() {
    }

    /** AvatarRenderer.renderHand, HEAD: true when the costume arm was drawn instead (vanilla's is skipped). */
    public static boolean hand(AvatarRenderer<?> renderer, PoseStack poseStack, SubmitNodeCollector collector, int light, Identifier skin, ModelPart arm) {
        LocalPlayer player = Minecraft.getInstance().player;
        Role role = player != null ? ModData.role(player) : null;
        if (role == null || Costumes.santaHat == null) {
            return false;
        }
        PlayerModel model = renderer.getModel();
        boolean right = arm == model.rightArm;
        boolean slim = player.getSkin().model() == PlayerModelType.SLIM;
        // what vanilla does to the arm before drawing it
        arm.resetPose();
        arm.zRot = right ? 0.1F : -0.1F;
        poseStack.pushPose();
        arm.translateAndRotate(poseStack);
        int overlay = OverlayTexture.NO_OVERLAY;
        int outline = 0;
        if (role.isSanta()) {
            Costumes.Piece sleeve = right ? (slim ? Costumes.santaSleeveRightSlim : Costumes.santaSleeveRight)
                    : (slim ? Costumes.santaSleeveLeftSlim : Costumes.santaSleeveLeft);
            submit(poseStack, collector, sleeve, Costumes.type(role), light, overlay, outline);
        } else {
            Costumes.Piece sleeve = right ? (slim ? Costumes.elfSleeveRightSlim : Costumes.elfSleeveRight)
                    : (slim ? Costumes.elfSleeveLeftSlim : Costumes.elfSleeveLeft);
            Costumes.Piece hand = right ? (slim ? Costumes.handRightSlim : Costumes.handRight) : (slim ? Costumes.handLeftSlim : Costumes.handLeft);
            submit(poseStack, collector, sleeve, Costumes.type(role), light, overlay, outline);
            submit(poseStack, collector, hand, RenderTypes.entityCutoutCull(skin), light, overlay, outline);
        }
        poseStack.popPose();
        return true;
    }

    private static void submit(PoseStack poseStack, SubmitNodeCollector collector, Costumes.Piece piece, net.minecraft.client.renderer.rendertype.RenderType type,
                               int light, int overlay, int outline) {
        if (piece != null) {
            collector.submitModel(piece, Costumes.NONE, poseStack, type, light, overlay, outline);
        }
    }
}
