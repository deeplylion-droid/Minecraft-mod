package com.chiride.client.render;

import com.chiride.ChiRide;
import com.chiride.game.Costume;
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
import net.minecraft.util.Mth;
import org.joml.Quaternionf;
import org.jspecify.annotations.Nullable;

/** The clown, one piece for each heart lost: nose, bow tie, shoes, face paint, gloves, wig, trousers, ruff, jacket, little hat. */
public class ClownLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    private static final Identifier TEXTURE = ChiRide.id("textures/entity/pagliaccio.png");
    private static final Identifier PAINT = ChiRide.id("textures/entity/trucco.png");
    private static final Identifier TROUSERS = ChiRide.id("textures/entity/pantaloni.png");
    private static final Identifier JACKET = ChiRide.id("textures/entity/giacca.png");

    /**
     * How a piece is now.
     *
     * @param size how big it all is
     * @param turns for each of its moving bones the turn on x and on z (radians)
     * @param hidden which of the moving bones is not there (-1 = they all are)
     */
    private record Turn(float size, int hidden, float... turns) {
    }

    /** One piece as a model of its own: drawing is deferred and the parts are shared, so the turns travel in the state. */
    private static final class Piece extends Model<Turn> {
        private final @Nullable ModelPart[] moving;

        Piece(ModelPart root, @Nullable ModelPart[] moving) {
            super(root, RenderTypes::entityCutout);
            this.moving = moving;
        }

        @Override
        public void setupAnim(Turn t) {
            this.resetPose();
            for (int i = 0; i < this.moving.length; i++) {
                ModelPart p = this.moving[i];
                if (p != null) {
                    p.visible = i != t.hidden;
                    if (2 * i + 1 < t.turns.length) {
                        p.xRot += t.turns[2 * i];
                        p.zRot += t.turns[2 * i + 1];
                    }
                }
            }
            this.root().xScale *= t.size;
            this.root().yScale *= t.size;
            this.root().zScale *= t.size;
        }
    }

    private final @Nullable Piece nose;
    private final @Nullable Piece bow;
    private final @Nullable Piece shoeRight;
    private final @Nullable Piece shoeLeft;
    private final @Nullable Piece gloveRight;
    private final @Nullable Piece gloveLeft;
    private final @Nullable Piece wig;
    private final @Nullable Piece ruff;
    private final @Nullable Piece hat;

    public ClownLayer(AvatarRenderer<?> renderer, ResourceManager manager) {
        super(renderer);
        BbModel bb = BbModel.load(manager, ChiRide.id("geometry/pagliaccio.bbmodel"));
        this.nose = piece(bb, "naso");
        this.bow = piece(bb, "papillon", "giro");
        this.shoeRight = piece(bb, "scarpa_dx");
        this.shoeLeft = piece(bb, "scarpa_sx");
        this.gloveRight = piece(bb, "guanto_dx");
        this.gloveLeft = piece(bb, "guanto_sx");
        this.wig = piece(bb, "parrucca", "ciuffo_dx", "ciuffo_sx", "ciuffo_dietro");
        this.ruff = piece(bb, "gorgiera");
        this.hat = piece(bb, "cappellino", "fiore");
    }

    private static @Nullable Piece piece(BbModel bb, String root, String... moving) {
        ModelPart p = bb.find(root);
        if (p == null) {
            ChiRide.LOG.error("pagliaccio.bbmodel has no bone {}", root);
            return null;
        }
        p.setInitialPose(PartPose.ZERO);
        p.resetPose();
        ModelPart[] parts = new ModelPart[moving.length];
        for (int i = 0; i < moving.length; i++) {
            parts[i] = bb.find(moving[i]);
        }
        return new Piece(p, parts);
    }

    @Override
    public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, AvatarRenderState state, float yRot, float xRot) {
        ClownVisual v = state.getData(ClownVisual.KEY);
        if (v == null || v.pieces <= 0 || state.isInvisible) {
            return;
        }
        int overlay = LivingEntityRenderer.getOverlayCoords(state, 0.0F);
        PlayerModel m = this.getParentModel();
        // what is painted on the skin (over the skin's own outer layer)
        if (v.has(Costume.TROUSERS)) {
            collector.submitModel(m, state, poseStack, RenderTypes.entityTranslucent(TROUSERS), light, overlay, -1, null, 0);
        }
        if (v.has(Costume.JACKET)) {
            collector.submitModel(m, state, poseStack, RenderTypes.entityTranslucent(JACKET), light, overlay, -1, null, 0);
        }
        if (v.has(Costume.PAINT)) {
            collector.submitModel(m, state, poseStack, RenderTypes.entityTranslucent(PAINT), light, overlay, -1, null, 0);
        }
        float walk = Math.min(1.0F, state.walkAnimationSpeed);
        float step = Mth.sin(state.walkAnimationPos * 0.66F);
        float shake = v.laugh * Mth.sin(v.time * 1.9F);
        on(poseStack, collector, m, m.head, this.nose, v, Costume.NOSE, light, overlay);
        on(poseStack, collector, m, m.body, this.bow, v, Costume.BOW, light, overlay, 0.0F, v.spin);
        on(poseStack, collector, m, m.rightLeg, this.shoeRight, v, Costume.SHOES, light, overlay);
        on(poseStack, collector, m, m.leftLeg, this.shoeLeft, v, Costume.SHOES, light, overlay);
        on(poseStack, collector, m, m.rightArm, this.gloveRight, v, Costume.GLOVES, light, overlay);
        on(poseStack, collector, m, m.leftArm, this.gloveLeft, v, Costume.GLOVES, light, overlay);
        // the three tufts of the wig bounce
        float bounce = Mth.clamp(0.09F * walk * Math.abs(step) + 0.16F * Math.abs(shake), 0.0F, 0.2F);
        on(poseStack, collector, m, m.head, this.wig, v, Costume.WIG, light, overlay, 0.0F, bounce, 0.0F, -bounce, bounce, 0.0F);
        on(poseStack, collector, m, m.body, this.ruff, v, Costume.RUFF, light, overlay);
        // the daisy on its spring
        float sway = 0.07F * Mth.sin(v.time * 0.12F) + 0.3F * walk * step + 0.4F * shake;
        on(poseStack, collector, m, m.head, this.hat, v, Costume.HAT, light, overlay, 0.1F * walk + sway * 0.5F, sway);
    }

    private static void on(PoseStack poseStack, SubmitNodeCollector collector, PlayerModel model, ModelPart limb, @Nullable Piece piece, ClownVisual v, Costume which, int light, int overlay, float... turns) {
        if (piece == null || !v.has(which)) {
            return;
        }
        // the last one pops out
        float size = which.ordinal() == v.pieces - 1 ? v.pop : 1.0F;
        if (size <= 0.02F) {
            return;
        }
        poseStack.pushPose();
        model.root().translateAndRotate(poseStack);
        limb.translateAndRotate(poseStack);
        if (which == Costume.RUFF) {
            // it is round the neck: it goes half the way with the head
            poseStack.rotate(new Quaternionf().rotationZYX(0.5F * model.head.zRot, 0.0F, 0.5F * (model.head.xRot - model.body.xRot)));
        }
        collector.submitModel(piece, new Turn(size, which == Costume.WIG && v.parrot ? 1 : -1, turns), poseStack, RenderTypes.entityCutout(TEXTURE), light, overlay, -1, null, 0);
        poseStack.popPose();
    }
}
