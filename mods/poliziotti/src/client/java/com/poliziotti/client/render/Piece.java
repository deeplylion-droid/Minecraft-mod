package com.poliziotti.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import org.jspecify.annotations.Nullable;

/**
 * One piece of a Blockbench model drawn on a part of a vanilla model (a cap on the head, a vest on
 * the dog's body). Drawing is deferred and the models are shared, so the swinging bones get their
 * turn (radians, x y z for each bone in order) from the state submitted with the piece.
 */
public final class Piece extends Model<float[]> {
    public static final float[] NONE = new float[0];
    private final @Nullable ModelPart[] bones;

    private Piece(ModelPart root, @Nullable ModelPart... bones) {
        super(root, RenderTypes::entityCutout);
        this.bones = bones;
    }

    /** The bone {@code name} of the model, drawn from the vanilla part's pivot (null if the model has no such bone). */
    public static @Nullable Piece of(BbModel bb, String name, String... swinging) {
        ModelPart p = bb.find(name);
        if (p == null) {
            return null;
        }
        p.setInitialPose(PartPose.ZERO);
        p.resetPose();
        ModelPart[] bones = new ModelPart[swinging.length];
        for (int i = 0; i < swinging.length; i++) {
            bones[i] = swinging[i].equals(name) ? p : bb.find(swinging[i]);
        }
        return new Piece(p, bones);
    }

    @Override
    public void setupAnim(float[] turns) {
        this.resetPose();
        for (int i = 0; i < this.bones.length && 3 * i + 2 < turns.length; i++) {
            ModelPart b = this.bones[i];
            if (b != null) {
                b.xRot += turns[3 * i];
                b.yRot += turns[3 * i + 1];
                b.zRot += turns[3 * i + 2];
            }
        }
    }

    /** Draws the piece on {@code attach} (a part of {@code root}'s model), turning its bones. */
    public static void submit(PoseStack poseStack, SubmitNodeCollector collector, ModelPart root, ModelPart attach, @Nullable Piece piece,
                              float[] turns, RenderType type, int light, int overlay) {
        if (piece == null) {
            return;
        }
        poseStack.pushPose();
        root.translateAndRotate(poseStack);
        attach.translateAndRotate(poseStack);
        collector.submitModel(piece, turns, poseStack, type, light, overlay, EntityRenderState.NO_OUTLINE);
        poseStack.popPose();
    }
}
