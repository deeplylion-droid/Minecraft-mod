package com.letale.client.render;

import com.letale.Letale;
import com.letale.data.Look;
import com.letale.data.ModData;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.PlayerModelType;
import org.jspecify.annotations.Nullable;

/**
 * What the others see of a player's wounds: the splinters stuck in the right hand (each with its drop
 * of blood), the leeches on legs, belly, arm and back, the splint on the broken leg, and the green
 * blotches of the infection (darker when it is about to turn). Also on your own arm in first person.
 */
public final class AfflictionLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    private static final Identifier TEXTURE = Letale.id("textures/entity/afflictions.png");
    private static final Identifier INFECTED = Letale.id("textures/entity/player/infected.png");
    private static final Identifier INFECTED_SLIM = Letale.id("textures/entity/player/infected_slim.png");
    public static final int MOST = 5;

    private static final @Nullable Piece[] SPLINTERS = new Piece[MOST];
    private static final @Nullable Piece[] LEECHES = new Piece[MOST];
    private static @Nullable Piece splint;
    private static boolean loaded;

    public AfflictionLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent) {
        super(parent);
    }

    private static void load() {
        if (loaded) {
            return;
        }
        loaded = true;
        BbModel bb = Models.afflictions();
        if (bb == null) {
            return;
        }
        for (int i = 0; i < MOST; i++) {
            SPLINTERS[i] = Piece.of(bb, "splinter_" + i);
            LEECHES[i] = Piece.of(bb, "leech_" + i);
        }
        splint = Piece.of(bb, "splint");
    }

    /** The parts the leeches hang on, in the order they come: right leg, left leg, belly, left arm, back. */
    private static ModelPart leechPart(PlayerModel m, int i) {
        return switch (i) {
            case 0 -> m.rightLeg;
            case 1 -> m.leftLeg;
            case 3 -> m.leftArm;
            default -> m.body;
        };
    }

    @Override
    public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, AvatarRenderState state, float yRot, float xRot) {
        Look look = state.getData(States.LOOK);
        if (look == null || state.isInvisible || look.flags() == 0 && look.splinters() == 0 && look.leeches() == 0) {
            return;
        }
        load();
        PlayerModel m = this.getParentModel();
        int overlay = LivingEntityRenderer.getOverlayCoords(state, 0.0F);
        if (look.has(Look.INFECTED)) {
            RenderType skin = RenderTypes.entityTranslucent(state.skin.model() == PlayerModelType.SLIM ? INFECTED_SLIM : INFECTED);
            collector.submitModel(m, state, poseStack, skin, light, overlay, -1, null, state.outlineColor);
            if (look.has(Look.TURNING)) {
                collector.submitModel(m, state, poseStack, skin, light, overlay, -1, null, state.outlineColor);
            }
        }
        RenderType type = RenderTypes.entityCutout(TEXTURE);
        int splinters = Math.min(MOST, look.splinters());
        for (int i = 0; i < splinters; i++) {
            Piece.submit(poseStack, collector, m.root(), m.rightArm, SPLINTERS[i], Piece.NONE, type, light, overlay);
        }
        int leeches = Math.min(MOST, look.leeches());
        for (int i = 0; i < leeches; i++) {
            Piece.submit(poseStack, collector, m.root(), leechPart(m, i), LEECHES[i], Piece.NONE, type, light, overlay);
        }
        if (look.has(Look.SPLINT)) {
            Piece.submit(poseStack, collector, m.root(), m.rightLeg, splint, Piece.NONE, type, light, overlay);
        }
    }

    /** Your own arm in first person: the splinters in the right hand, the leech on the left arm, the green skin. */
    public static void firstPerson(AvatarRenderer<?> renderer, PoseStack poseStack, SubmitNodeCollector collector, int light, ModelPart arm) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return;
        }
        Look look = ModData.look(mc.player);
        if (look.flags() == 0 && look.splinters() == 0 && look.leeches() == 0) {
            return;
        }
        load();
        PlayerModel m = renderer.getModel();
        boolean right = arm == m.rightArm;
        RenderType type = RenderTypes.entityCutout(TEXTURE);
        if (look.has(Look.INFECTED)) {
            // like vanilla's own arm: the part applies its pose when it is drawn
            boolean slim = mc.player.getSkin().model() == PlayerModelType.SLIM;
            RenderType skin = RenderTypes.entityTranslucent(slim ? INFECTED_SLIM : INFECTED);
            collector.submitModelPart(arm, poseStack, skin, light, OverlayTexture.NO_OVERLAY, null);
            if (look.has(Look.TURNING)) {
                collector.submitModelPart(arm, poseStack, skin, light, OverlayTexture.NO_OVERLAY, null);
            }
        }
        poseStack.pushPose();
        arm.translateAndRotate(poseStack);
        if (right) {
            for (int i = 0; i < Math.min(MOST, look.splinters()); i++) {
                submitHere(poseStack, collector, SPLINTERS[i], type, light);
            }
        } else if (look.leeches() > 3) {
            submitHere(poseStack, collector, LEECHES[3], type, light);
        }
        poseStack.popPose();
    }

    private static void submitHere(PoseStack poseStack, SubmitNodeCollector collector, @Nullable Piece piece, RenderType type, int light) {
        if (piece != null) {
            collector.submitModel(piece, Piece.NONE, poseStack, type, light, OverlayTexture.NO_OVERLAY, -1, null, 0);
        }
    }
}
