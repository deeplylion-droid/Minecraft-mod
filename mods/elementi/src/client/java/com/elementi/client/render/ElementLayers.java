package com.elementi.client.render;

import com.elementi.Elementi;
import com.elementi.element.Element;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.EnumMap;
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
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.PlayerModelType;
import org.jspecify.annotations.Nullable;

/**
 * The element on the player: its marks over his skin (embers under the skin, scales, cracks and moss...), and the pieces
 * that stick out: flames for hair, fins, clods and flowers, a ring of clouds, crackling spikes, clouds of stink; and the
 * clothes peg on the nose of who is too close to the last one.
 */
public class ElementLayers extends RenderLayer<AvatarRenderState, PlayerModel> {
    private static final Map<Element, Identifier> SKIN = new EnumMap<>(Element.class);
    private static final Map<Element, Identifier> SKIN_GLOW = new EnumMap<>(Element.class);
    private static final Identifier BODY = Elementi.id("textures/entity/corpo.png");
    private static final Identifier BODY_GLOW = Elementi.id("textures/entity/corpo_glow.png");

    static {
        for (Element e : Element.values()) {
            SKIN.put(e, Elementi.id("textures/entity/pelle/" + e.id + ".png"));
            SKIN_GLOW.put(e, Elementi.id("textures/entity/pelle/" + e.id + "_glow.png"));
        }
    }

    /** One piece as a model of its own: drawing is deferred and the parts are shared, so the turns travel in the state. */
    static final class Piece extends Model<float[]> {
        private final @Nullable ModelPart[] bones;

        Piece(ModelPart root, @Nullable ModelPart... bones) {
            super(root, RenderTypes::entityCutout);
            this.bones = bones;
        }

        /** For each bone: turns x y z (radians) and its height (1 = as it is). */
        @Override
        public void setupAnim(float[] turns) {
            this.resetPose();
            for (int i = 0; i < this.bones.length && 4 * i + 3 < turns.length; i++) {
                ModelPart b = this.bones[i];
                if (b != null) {
                    b.xRot += turns[4 * i];
                    b.yRot += turns[4 * i + 1];
                    b.zRot += turns[4 * i + 2];
                    b.yScale = turns[4 * i + 3];
                }
            }
        }
    }

    private static final Map<Element, @Nullable Piece> HEAD = new EnumMap<>(Element.class);
    private static final Map<Element, @Nullable Piece> CHEST = new EnumMap<>(Element.class);
    private static final Map<Element, @Nullable Piece> RIGHT = new EnumMap<>(Element.class);
    private static final Map<Element, @Nullable Piece> LEFT = new EnumMap<>(Element.class);
    private static @Nullable Piece peg;
    private static @Nullable PlayerModel wide;
    private static @Nullable PlayerModel slim;
    /** The arms alone, for the first person (their pose never changes). */
    private static final ModelPart[] ARMS = new ModelPart[4];

    public ElementLayers(AvatarRenderer<?> renderer, ResourceManager manager) {
        super(renderer);
        BbModel bb = BbModel.load(manager, Elementi.id("geometry/corpo.bbmodel"));
        HEAD.put(Element.FUOCO, piece(bb, "fuoco_testa", "fuoco_fiamma_1", "fuoco_fiamma_2", "fuoco_fiamma_3", "fuoco_fiamma_4", "fuoco_fiamma_5"));
        HEAD.put(Element.ACQUA, piece(bb, "acqua_testa", "acqua_pinna_dx", "acqua_pinna_sx", "acqua_cresta"));
        HEAD.put(Element.TERRA, piece(bb, "terra_testa", "terra_ciuffo"));
        HEAD.put(Element.ARIA, piece(bb, "aria_testa", "aria_anello"));
        HEAD.put(Element.FULMINE, piece(bb, "fulmine_testa", "fulmine_ciuffo_1", "fulmine_ciuffo_2", "fulmine_ciuffo_3", "fulmine_ciuffo_4"));
        HEAD.put(Element.PUZZA, piece(bb, "puzza_testa", "puzza_sbuffo_dx", "puzza_sbuffo_sx"));
        CHEST.put(Element.FUOCO, piece(bb, "fuoco_corpo"));
        CHEST.put(Element.TERRA, piece(bb, "terra_corpo"));
        CHEST.put(Element.ARIA, piece(bb, "aria_corpo", "aria_nastro_dx", "aria_nastro_dx_2", "aria_nastro_sx", "aria_nastro_sx_2"));
        CHEST.put(Element.FULMINE, piece(bb, "fulmine_corpo"));
        CHEST.put(Element.PUZZA, piece(bb, "puzza_corpo", "puzza_foglio"));
        for (Element e : new Element[]{Element.ACQUA, Element.TERRA}) {
            RIGHT.put(e, piece(bb, e.id + "_braccio_dx"));
            LEFT.put(e, piece(bb, e.id + "_braccio_sx"));
        }
        peg = piece(bb, "molletta");
        wide = over(false);
        slim = over(true);
        for (int i = 0; i < 4; i++) {
            boolean right = i < 2;
            ModelPart arm = skin(i % 2 == 1).getChild(right ? "right_arm" : "left_arm");
            arm.zRot = right ? 0.1F : -0.1F;
            ARMS[i] = arm;
        }
    }

    private static @Nullable Piece piece(BbModel bb, String root, String... bones) {
        ModelPart p = bb.find(root);
        if (p == null) {
            Elementi.LOG.error("corpo.bbmodel has no bone {}", root);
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

    /** The player's shape a hair bigger (more on the head, or the hat would hide it), without the outer layer. */
    private static ModelPart skin(boolean slim) {
        MeshDefinition mesh = PlayerModel.createMesh(new CubeDeformation(0.32F), slim);
        PartDefinition root = mesh.getRoot();
        PartDefinition head = root.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 0).addBox(-4.0F, -8.0F, -4.0F, 8.0F, 8.0F, 8.0F, new CubeDeformation(0.55F)),
                PartPose.ZERO);
        head.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO);
        root.getChild("body").addOrReplaceChild("jacket", CubeListBuilder.create(), PartPose.ZERO);
        root.getChild("left_arm").addOrReplaceChild("left_sleeve", CubeListBuilder.create(), PartPose.ZERO);
        root.getChild("right_arm").addOrReplaceChild("right_sleeve", CubeListBuilder.create(), PartPose.ZERO);
        root.getChild("left_leg").addOrReplaceChild("left_pants", CubeListBuilder.create(), PartPose.ZERO);
        root.getChild("right_leg").addOrReplaceChild("right_pants", CubeListBuilder.create(), PartPose.ZERO);
        return LayerDefinition.create(mesh, 64, 64).bakeRoot();
    }

    private static PlayerModel over(boolean slim) {
        return new PlayerModel(skin(slim), slim);
    }

    // ------------------------------------------------------------------ drawing

    @Override
    public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, AvatarRenderState state, float yRot, float xRot) {
        ElementVisual v = state.getData(ElementVisual.KEY);
        if (v == null || state.isInvisible) {
            return;
        }
        int overlay = LivingEntityRenderer.getOverlayCoords(state, 0.0F);
        PlayerModel model = this.getParentModel();
        if (v.element != null) {
            boolean thin = state.skin.model() == PlayerModelType.SLIM;
            PlayerModel over = thin ? slim : wide;
            if (over != null) {
                collector.submitModel(over, state, poseStack, RenderTypes.entityTranslucent(SKIN.get(v.element)), light, overlay, -1, null, 0);
                collector.submitModel(over, state, poseStack, RenderTypes.eyes(SKIN_GLOW.get(v.element)), LightCoordsUtil.FULL_BRIGHT, overlay, glow(v), null, 0);
            }
            this.on(poseStack, collector, model, model.head, HEAD.get(v.element), head(v), light, overlay, v);
            this.on(poseStack, collector, model, model.body, CHEST.get(v.element), chest(v), light, overlay, v);
            this.on(poseStack, collector, model, model.rightArm, RIGHT.get(v.element), NOTHING, light, overlay, v);
            this.on(poseStack, collector, model, model.leftArm, LEFT.get(v.element), NOTHING, light, overlay, v);
        }
        if (v.peg) {
            this.on(poseStack, collector, model, model.head, peg, NOTHING, light, overlay, v);
        }
    }

    private static final float[] NOTHING = new float[0];

    private void on(PoseStack poseStack, SubmitNodeCollector collector, PlayerModel model, ModelPart limb, @Nullable Piece piece, float[] turns, int light, int overlay,
                    ElementVisual v) {
        if (piece == null) {
            return;
        }
        poseStack.pushPose();
        model.root().translateAndRotate(poseStack);
        limb.translateAndRotate(poseStack);
        draw(poseStack, collector, piece, turns, light, overlay, v.element == null ? -1 : glow(v));
        poseStack.popPose();
    }

    private static void draw(PoseStack poseStack, SubmitNodeCollector collector, Piece piece, float[] turns, int light, int overlay, int glow) {
        collector.submitModel(piece, turns, poseStack, RenderTypes.entityCutout(BODY), light, overlay, -1, null, 0);
        collector.submitModel(piece, turns, poseStack, RenderTypes.eyes(BODY_GLOW), LightCoordsUtil.FULL_BRIGHT, overlay, glow, null, 0);
    }

    /** How strong the light is now: fire breathes, thunder flickers and is dazzling when it is charged, everything dims in the pain. */
    private static int glow(ElementVisual v) {
        float k = switch (v.element) {
            case FUOCO -> 0.82F + 0.18F * Mth.sin(v.time * 0.21F) * Mth.sin(v.time * 0.13F + 1.0F);
            case FULMINE -> (v.charged ? 1.0F : 0.6F) * (hash((int) (v.time / 2.0F) + v.id) < 0.16F ? 0.35F : 1.0F);
            case ACQUA -> 0.8F + 0.2F * Mth.sin(v.time * 0.08F);
            default -> 0.9F;
        };
        if (v.pain) {
            k *= v.element == Element.FULMINE ? 1.0F : 0.45F;
        }
        int c = Mth.clamp((int) (255 * k), 0, 255);
        return 0xFF000000 | c << 16 | c << 8 | c;
    }

    static float hash(int i) {
        int h = i * 374761393;
        h = (h ^ h >>> 13) * 1274126177;
        return ((h ^ h >>> 16) & 0xFFFF) / 65536.0F;
    }

    /** The loose pieces of the head: x y z (radians) and height for each. The limits are those of the model (22 degrees the flames). */
    private static float[] head(ElementVisual v) {
        float t = v.time;
        return switch (v.element) {
            case FUOCO -> {
                float[] f = new float[20];
                float small = v.pain ? 0.45F : 1.0F;
                for (int i = 0; i < 5; i++) {
                    f[4 * i] = Mth.clamp(-v.back * 0.3F + Mth.sin(t * 0.33F + i * 1.7F) * 0.09F, -0.36F, 0.36F);
                    f[4 * i + 2] = Mth.clamp(v.side * 0.25F + Mth.sin(t * 0.27F + i * 2.3F) * 0.1F, -0.36F, 0.36F);
                    f[4 * i + 3] = small * (0.95F + 0.17F * Mth.sin(t * 0.45F + i * 2.1F) + 0.1F * Mth.sin(t * 0.91F + i));
                }
                yield f;
            }
            case ACQUA -> new float[]{0, -0.12F - 0.1F * Mth.sin(t * 0.12F), 0, 1, 0, 0.12F + 0.1F * Mth.sin(t * 0.12F), 0, 1,
                    Mth.clamp(-v.back * 0.12F, -0.16F, 0.16F), 0, Mth.clamp(v.side * 0.3F + Mth.sin(t * 0.1F) * 0.06F, -0.4F, 0.4F), 1};
            case TERRA -> new float[]{Mth.clamp(-v.back * 0.4F + Mth.sin(t * 0.09F) * 0.05F, -0.6F, 0.6F), 0, Mth.clamp(v.side * 0.4F + Mth.sin(t * 0.07F) * 0.06F, -0.6F, 0.6F), 1};
            case ARIA -> new float[]{0, t * (v.pain ? 0.02F : 0.055F), 0, 1};
            case FULMINE -> {
                float[] f = new float[16];
                for (int i = 0; i < 4; i++) {
                    float jump = hash((int) (t / 3.0F) * 5 + i + v.id) - 0.5F;
                    f[4 * i] = Mth.clamp(-v.back * 0.1F, -0.12F, 0.12F) + jump * 0.08F;
                    f[4 * i + 2] = jump * 0.12F;
                    f[4 * i + 3] = v.charged ? 1.12F + 0.12F * jump : 1.0F;
                }
                yield f;
            }
            case PUZZA -> new float[]{Mth.clamp(-v.back * 0.25F, -0.36F, 0.36F) + 0.06F * Mth.sin(t * 0.08F), 0, 0.12F * Mth.sin(t * 0.11F), 1.0F + 0.08F * Mth.sin(t * 0.17F),
                    Mth.clamp(-v.back * 0.25F, -0.36F, 0.36F) + 0.06F * Mth.sin(t * 0.09F + 2.0F), 0, -0.12F * Mth.sin(t * 0.1F + 1.0F), 1.0F + 0.08F * Mth.sin(t * 0.15F + 1.5F)};
        };
    }

    private static float[] chest(ElementVisual v) {
        float t = v.time;
        return switch (v.element) {
            // the ribbons: up and back when he runs, hanging when he is still
            case ARIA -> {
                float up = Mth.clamp(v.back * 0.9F, -0.35F, 1.1F);
                yield new float[]{up + 0.07F * Mth.sin(t * 0.11F), 0, v.side * 0.2F + 0.07F * Mth.sin(t * 0.09F), 1, up * 0.4F + 0.12F * Mth.sin(t * 0.13F - 0.8F), 0, 0.08F * Mth.sin(t * 0.12F), 1,
                        up + 0.07F * Mth.sin(t * 0.1F + 1.3F), 0, v.side * 0.2F - 0.07F * Mth.sin(t * 0.085F + 0.6F), 1, up * 0.4F + 0.12F * Mth.sin(t * 0.12F + 0.5F), 0,
                        -0.08F * Mth.sin(t * 0.11F), 1};
            }
            case PUZZA -> new float[]{Mth.clamp(v.back * 0.5F, 0.0F, 0.7F) + 0.05F * Mth.sin(t * 0.1F), 0, 0.05F * Mth.sin(t * 0.07F), 1};
            default -> NOTHING;
        };
    }

    // ------------------------------------------------------------------ first person

    /** The element on the arm that vanilla has just drawn in first person. */
    public static void firstPerson(PoseStack poseStack, SubmitNodeCollector collector, int light, HumanoidArm arm, AvatarRenderState avatar, Element e, float time) {
        boolean right = arm == HumanoidArm.RIGHT;
        boolean thin = avatar.skin.model() == PlayerModelType.SLIM;
        ModelPart part = ARMS[(right ? 0 : 2) + (thin ? 1 : 0)];
        if (part == null) {
            return;
        }
        ElementVisual v = new ElementVisual();
        v.element = e;
        v.time = time;
        int overlay = net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY;
        RenderType skin = RenderTypes.entityTranslucent(SKIN.get(e));
        collector.submitModelPart(part, poseStack, skin, light, overlay, null);
        collector.submitModelPart(part, poseStack, RenderTypes.eyes(SKIN_GLOW.get(e)), LightCoordsUtil.FULL_BRIGHT, overlay, null, glow(v));
        Piece piece = (right ? RIGHT : LEFT).get(e);
        if (piece != null) {
            poseStack.pushPose();
            part.translateAndRotate(poseStack);
            draw(poseStack, collector, piece, NOTHING, light, overlay, glow(v));
            poseStack.popPose();
        }
    }
}
