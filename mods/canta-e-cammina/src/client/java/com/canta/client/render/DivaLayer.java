package com.canta.client.render;

import com.canta.Canta;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.ARGB;
import org.jspecify.annotations.Nullable;

/** What the singer wears: star glasses and a sequin bow on the head, a feather boa round the neck. */
public class DivaLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    private static final Identifier TEXTURE = Canta.id("textures/entity/diva.png");
    private static final Identifier STAINS = Canta.id("textures/entity/macchie.png");
    /** The ends of the boa hang in front of the thighs: they go with the leg on their side. */
    private static final float FOLLOW = 0.6F;

    /** One piece as a model of its own: drawing is deferred and the parts are shared, so the turns travel in the state. */
    private static final class Piece extends Model<float[]> {
        private final @Nullable ModelPart[] bones;

        Piece(ModelPart root, @Nullable ModelPart... bones) {
            super(root, RenderTypes::entityCutout);
            this.bones = bones;
        }

        /** For each bone its turn on x (radians). */
        @Override
        public void setupAnim(float[] turns) {
            this.resetPose();
            for (int i = 0; i < this.bones.length && i < turns.length; i++) {
                ModelPart b = this.bones[i];
                if (b != null) {
                    b.xRot += turns[i];
                }
            }
        }
    }

    private static final float[] STILL = new float[0];

    private final @Nullable Piece glasses;
    private final @Nullable Piece bow;
    private final @Nullable Piece boa;

    public DivaLayer(AvatarRenderer<?> renderer, ResourceManager manager) {
        super(renderer);
        BbModel bb = BbModel.load(manager, Canta.id("geometry/diva.bbmodel"));
        this.glasses = piece(bb, "occhiali");
        this.bow = piece(bb, "fiocco");
        this.boa = piece(bb, "boa", "boa_dx", "boa_sx");
    }

    private static @Nullable Piece piece(BbModel bb, String root, String... bones) {
        ModelPart p = bb.find(root);
        if (p == null) {
            Canta.LOG.error("diva.bbmodel has no bone {}", root);
            return null;
        }
        p.setInitialPose(PartPose.ZERO);
        p.resetPose();
        ModelPart[] parts = new ModelPart[bones.length];
        for (int i = 0; i < bones.length; i++) {
            parts[i] = bb.find(bones[i]);
        }
        return new Piece(p, parts);
    }

    @Override
    public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, AvatarRenderState state, float yRot, float xRot) {
        SingerVisual v = state.getData(SingerVisual.KEY);
        if (v == null || state.isInvisible) {
            return;
        }
        int overlay = LivingEntityRenderer.getOverlayCoords(state, 0.0F);
        PlayerModel model = this.getParentModel();
        if (v.stains > 0.0F) {
            // the tomatoes that hit her
            collector.submitModel(model, state, poseStack, RenderTypes.entityTranslucent(STAINS), light, overlay, ARGB.white(v.stains), null, state.outlineColor);
        }
        on(poseStack, collector, model, model.head, this.glasses, STILL, light, overlay);
        on(poseStack, collector, model, model.head, this.bow, STILL, light, overlay);
        // only forwards (negative): backwards the leg goes away from the feathers by itself
        float body = model.body.xRot;
        on(poseStack, collector, model, model.body, this.boa, new float[]{Math.min(0.0F, model.rightLeg.xRot * FOLLOW - body), Math.min(0.0F, model.leftLeg.xRot * FOLLOW - body)}, light, overlay);
    }

    private static void on(PoseStack poseStack, SubmitNodeCollector collector, PlayerModel model, ModelPart limb, @Nullable Piece piece, float[] turns, int light, int overlay) {
        if (piece == null) {
            return;
        }
        poseStack.pushPose();
        model.root().translateAndRotate(poseStack);
        limb.translateAndRotate(poseStack);
        collector.submitModel(piece, turns, poseStack, RenderTypes.entityCutout(TEXTURE), light, overlay, -1, null, 0);
        poseStack.popPose();
    }
}
