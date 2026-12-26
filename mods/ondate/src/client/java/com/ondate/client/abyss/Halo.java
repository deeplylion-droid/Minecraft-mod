package com.ondate.client.abyss;

import com.mojang.blaze3d.vertex.PoseStack;
import com.ondate.Ondate;
import com.ondate.client.render.BbModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** The light around the lamp of the anglerfish: in the black water it is what one sees first. */
public final class Halo {
    private Halo() {
    }

    private static final RenderType GLOW = RenderTypes.beaconBeam(Ondate.id("textures/misc/alone.png"), true);
    private static final String[] CHAIN = {"corpo", "testa", "lenza1", "lenza2", "lenza3", "esca"};
    /** The middle of the bulb from the pivot of the bone, pixels (Blockbench axes). */
    private static final float[] BULB = {0.0F, -3.4F, -0.3F};

    /** With the model posed, and {@code poseStack} where its root is. */
    public static void lure(BbModel bb, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera, float age, float light, float big) {
        poseStack.pushPose();
        for (String bone : CHAIN) {
            ModelPart part = bb.find(bone);
            if (part == null) {
                poseStack.popPose();
                return;
            }
            part.translateAndRotate(poseStack);
        }
        Vector3f at = poseStack.last().pose().transformPosition(new Vector3f(-BULB[0] / 16.0F, -BULB[1] / 16.0F, BULB[2] / 16.0F));
        poseStack.popPose();
        float far = at.length();
        if (far < 0.6F) {
            return;
        }
        float beat = 0.88F + 0.12F * Mth.sin(age * 0.11F) + 0.05F * Mth.sin(age * 0.53F);
        float al = light * Mth.clamp((far - 0.6F) / 1.5F, 0.0F, 1.0F);
        // a hand's breadth nearer to the eye, so the bulb does not cut it
        Vector3f to = new Vector3f(at).mul((far - 0.25F) / far);
        PoseStack flat = new PoseStack();
        collector.order(2).submitCustomGeometry(flat, GLOW, (pose, buffer) -> {
            Scenery.billboard(buffer, pose, Vec3.ZERO, to.x, to.y, to.z, 1.15F * big * beat, 0.25F, 0.95F, 0.80F, 0.34F * al);
            Scenery.billboard(buffer, pose, Vec3.ZERO, to.x, to.y, to.z, 0.42F * big * beat, 0.70F, 1.0F, 0.95F, 0.70F * al);
        });
    }
}
