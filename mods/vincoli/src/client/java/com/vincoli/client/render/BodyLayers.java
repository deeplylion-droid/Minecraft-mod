package com.vincoli.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.vincoli.Vincoli;
import com.vincoli.vincolo.Vincolo;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.PlayerModelType;
import org.jspecify.annotations.Nullable;

/** The constraints on the player: the hat of his trade (two hats, one on the other), concrete shoes, snail shell, underwear, blindfold, ropes. */
public class BodyLayers extends RenderLayer<AvatarRenderState, PlayerModel> {
    private static final Identifier BODY = Vincoli.id("textures/entity/corpo.png");
    private static final Identifier GLOW = Vincoli.id("textures/entity/corpo_glow.png");
    private static final Identifier UNDIES = Vincoli.id("textures/entity/mutande.png");
    /** Bare arms and legs, in grey: it takes the colour of his face. It has holes where the underwear is. */
    private static final Identifier BARE = Vincoli.id("textures/entity/pelle_nuda.png");

    /** One piece as a model of its own: drawing is deferred and the parts are shared, so the turns travel in the state. */
    static final class Piece extends Model<float[]> {
        private final @Nullable ModelPart[] bones;

        Piece(ModelPart root, @Nullable ModelPart... bones) {
            super(root, RenderTypes::entityCutout);
            this.bones = bones;
        }

        /** For each bone its turns x y z (radians). */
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
    }

    /** A hat: how high it is and where its brim is (pixels above the feet of the model), for one on top of the other. */
    private record Hat(Piece piece, float brim, float top) {
    }

    private static final Map<Vincolo, Hat> HATS = new EnumMap<>(Vincolo.class);
    /** Who goes on the head and who on top of it: a strap under the chin and a key on the ear can only be below. */
    private static final Vincolo[] PILE = {Vincolo.COMBATTERE, Vincolo.APRIRE, Vincolo.FABBRICARE, Vincolo.ROMPERE, Vincolo.PIAZZARE, Vincolo.USARE};
    private static @Nullable Piece shoeRight;
    private static @Nullable Piece shoeLeft;
    private static @Nullable Piece shell;
    private static @Nullable Piece feelers;
    private static @Nullable Piece wrists;
    private static @Nullable Piece blindfold;
    private static @Nullable PlayerModel wide;
    private static @Nullable PlayerModel slim;

    public BodyLayers(AvatarRenderer<?> renderer, ResourceManager manager) {
        super(renderer);
        BbModel bb = BbModel.load(manager, Vincoli.id("geometry/corpo.bbmodel"));
        HATS.clear();
        hat(bb, Vincolo.ROMPERE, 30.0F, 35.8F);
        hat(bb, Vincolo.PIAZZARE, 29.4F, 38.6F);
        hat(bb, Vincolo.COMBATTERE, 30.0F, 36.7F);
        hat(bb, Vincolo.FABBRICARE, 29.2F, 35.4F);
        hat(bb, Vincolo.USARE, 30.0F, 38.0F, "elica");
        hat(bb, Vincolo.APRIRE, 30.0F, 36.4F, "chiave");
        shoeRight = piece(bb, "scarpa_cemento_dx");
        shoeLeft = piece(bb, "scarpa_cemento_sx");
        shell = piece(bb, "guscio");
        feelers = piece(bb, "antenne", "antenna_dx", "antenna_sx");
        wrists = piece(bb, "corda_polsi");
        blindfold = piece(bb, "benda");
        wide = over(false);
        slim = over(true);
    }

    private static void hat(BbModel bb, Vincolo v, float brim, float top, String... bones) {
        Piece p = piece(bb, "cappello_" + v.id, bones);
        if (p != null) {
            HATS.put(v, new Hat(p, brim, top));
        }
    }

    private static @Nullable Piece piece(BbModel bb, String root, String... bones) {
        ModelPart p = bb.find(root);
        if (p == null) {
            Vincoli.LOG.error("corpo.bbmodel has no bone {}", root);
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

    /** The player's body and legs a hair bigger, for the underwear over his skin. */
    private static PlayerModel over(boolean slim) {
        MeshDefinition mesh = PlayerModel.createMesh(new CubeDeformation(0.32F), slim);
        PartDefinition root = mesh.getRoot();
        PartDefinition head = root.addOrReplaceChild("head", CubeListBuilder.create(), PartPose.ZERO);
        head.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO);
        root.getChild("body").addOrReplaceChild("jacket", CubeListBuilder.create(), PartPose.ZERO);
        root.getChild("left_leg").addOrReplaceChild("left_pants", CubeListBuilder.create(), PartPose.ZERO);
        root.getChild("right_leg").addOrReplaceChild("right_pants", CubeListBuilder.create(), PartPose.ZERO);
        root.getChild("left_arm").addOrReplaceChild("left_sleeve", CubeListBuilder.create(), PartPose.ZERO);
        root.getChild("right_arm").addOrReplaceChild("right_sleeve", CubeListBuilder.create(), PartPose.ZERO);
        return new PlayerModel(LayerDefinition.create(mesh, 64, 64).bakeRoot(), slim);
    }

    // ------------------------------------------------------------------ drawing

    private static final float[] STILL = new float[0];

    @Override
    public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, AvatarRenderState state, float yRot, float xRot) {
        BodyVisual v = state.getData(BodyVisual.KEY);
        if (v == null || state.isInvisible) {
            return;
        }
        int overlay = LivingEntityRenderer.getOverlayCoords(state, 0.0F);
        PlayerModel model = this.getParentModel();
        if (v.has(Vincolo.IN_MUTANDE)) {
            PlayerModel over = state.skin.model() == PlayerModelType.SLIM ? slim : wide;
            if (over != null) {
                collector.submitModel(over, state, poseStack, RenderTypes.entityCutout(BARE), light, overlay, SkinTone.of(state.skin.body().texturePath()), null, 0);
                collector.submitModel(over, state, poseStack, RenderTypes.entityCutout(UNDIES), light, overlay, -1, null, 0);
            }
        }
        if ((v.mask & Vincolo.JOBS) != 0 && !v.bare) {
            poseStack.pushPose();
            model.root().translateAndRotate(poseStack);
            model.head.translateAndRotate(poseStack);
            hats(poseStack, collector, v.mask, v.spin, v.swing, light, overlay);
            poseStack.popPose();
        }
        if (v.has(Vincolo.CIECO)) {
            on(poseStack, collector, model, model.head, blindfold, STILL, light, overlay);
        }
        if (v.has(Vincolo.LUMACA)) {
            on(poseStack, collector, model, model.body, shell, STILL, light, overlay);
            float a = Mth.sin(v.time * 0.09F) * 0.12F;
            float b = Mth.sin(v.time * 0.11F + 2.0F) * 0.12F;
            on(poseStack, collector, model, model.head, feelers, new float[]{-v.swing * 0.4F + a, 0.0F, b, -v.swing * 0.4F + b, 0.0F, a}, light, overlay);
        }
        if (v.has(Vincolo.NIENTE_SALTO)) {
            on(poseStack, collector, model, model.rightLeg, shoeRight, STILL, light, overlay);
            on(poseStack, collector, model, model.leftLeg, shoeLeft, STILL, light, overlay);
        }
        if (v.has(Vincolo.MANI_LEGATE)) {
            on(poseStack, collector, model, model.rightArm, wrists, STILL, light, overlay);
        }
    }

    private static void on(PoseStack poseStack, SubmitNodeCollector collector, PlayerModel model, ModelPart limb, @Nullable Piece piece, float[] turns, int light, int overlay) {
        if (piece == null) {
            return;
        }
        poseStack.pushPose();
        model.root().translateAndRotate(poseStack);
        limb.translateAndRotate(poseStack);
        collector.submitModel(piece, turns, poseStack, RenderTypes.entityCutout(BODY), light, overlay, -1, null, 0);
        poseStack.popPose();
    }

    /** How high he is with what he has on his head (pixels of the model; a bare head is 32). */
    public static float top(int mask) {
        float top = Float.NaN;
        for (Vincolo v : PILE) {
            Hat hat = v.in(mask) ? HATS.get(v) : null;
            if (hat != null) {
                top = Float.isNaN(top) ? hat.top : hat.top + top - hat.brim + 0.4F;
            }
        }
        return Math.max(Float.isNaN(top) ? 32.0F : top, Vincolo.LUMACA.in(mask) ? 40.4F : 32.0F);
    }

    /** All the hats of {@code mask}, the pose stack being at the neck of the head that wears them. */
    static void hats(PoseStack poseStack, SubmitNodeCollector collector, int mask, float spin, float swing, int light, int overlay) {
        List<Vincolo> pile = new ArrayList<>(2);
        for (Vincolo v : PILE) {
            if (v.in(mask) && HATS.containsKey(v)) {
                pile.add(v);
            }
        }
        float top = Float.NaN;
        for (int i = 0; i < pile.size(); i++) {
            Vincolo v = pile.get(i);
            Hat hat = HATS.get(v);
            poseStack.pushPose();
            if (i > 0) {
                // on top of the other, a little crooked: like somebody who has two jobs and one head
                float up = top - hat.brim + 0.4F;
                poseStack.translate(0.0F, -up / 16.0F, 0.0F);
                poseStack.rotateAround(new org.joml.Quaternionf().rotateZ(i % 2 == 0 ? -0.07F : 0.09F), 0.0F, -(hat.brim - 24.0F) / 16.0F, 0.0F);
                top = hat.top + up;
            } else {
                top = hat.top;
            }
            float[] turns = v == Vincolo.USARE ? new float[]{0.0F, spin, 0.0F} : v == Vincolo.APRIRE ? new float[]{swing * 0.9F, 0.0F, 0.0F} : STILL;
            collector.submitModel(hat.piece, turns, poseStack, RenderTypes.entityCutout(BODY), light, overlay, -1, null, 0);
            if (v == Vincolo.ROMPERE) {
                // the lamp of the miner
                collector.submitModel(hat.piece, turns, poseStack, RenderTypes.eyes(GLOW), LightCoordsUtil.FULL_BRIGHT, overlay, -1, null, 0);
            }
            poseStack.popPose();
        }
    }

    /** The hats of {@code mask} in the air, the pose stack being where the neck of a player would be, turned like him. */
    public static void flying(PoseStack poseStack, SubmitNodeCollector collector, int mask, float time, int light) {
        poseStack.pushPose();
        poseStack.scale(-0.9375F, -0.9375F, 0.9375F);
        hats(poseStack, collector, mask, time * 1.3F, 0.4F, light, OverlayTexture.NO_OVERLAY);
        poseStack.popPose();
    }
}
