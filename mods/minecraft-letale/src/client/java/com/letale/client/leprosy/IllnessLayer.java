package com.letale.client.leprosy;

import com.letale.Letale;
import com.letale.client.render.States;
import com.letale.data.Leper;
import com.letale.data.Look;
import com.letale.data.ModData;
import com.letale.leprosy.LeperPart;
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
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.PlayerModelType;

/**
 * What the others see of the illnesses on a player: the red nose of a cold, the spots of chickenpox,
 * the calluses on the hands, the lice running in the hair, the paper mask; and a leper's cartoon bits
 * (ears, nose, buck teeth, a googly eye, stubby fingers, the bell on his belt), or the smooth holes
 * where they were. Also on your own arm in first person.
 */
public final class IllnessLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    private static final Identifier POX = Letale.id("textures/entity/player/pox.png");
    private static final Identifier POX_SLIM = Letale.id("textures/entity/player/pox_slim.png");
    private static final Identifier CALLUSES = Letale.id("textures/entity/player/calluses.png");
    private static final Identifier CALLUSES_SLIM = Letale.id("textures/entity/player/calluses_slim.png");
    private static final Identifier[] LICE = {Letale.id("textures/entity/player/lice_0.png"), Letale.id("textures/entity/player/lice_1.png"),
            Letale.id("textures/entity/player/lice_2.png")};
    private static final Identifier MASK = Letale.id("textures/entity/player/mask.png");

    /** The tint of a nose with a cold. */
    private static final int COLD_RED = 0xFFE85050;

    public IllnessLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent) {
        super(parent);
    }

    @Override
    public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, AvatarRenderState state, float yRot, float xRot) {
        if (state.isInvisible) {
            return;
        }
        Look look = state.getData(States.LOOK);
        Integer lost = state.getData(States.LEPER);
        boolean mask = States.is(state, States.MASK);
        if (look == null && lost == null && !mask) {
            return;
        }
        PlayerModel m = this.getParentModel();
        int overlay = LivingEntityRenderer.getOverlayCoords(state, 0.0F);
        boolean slim = state.skin.model() == PlayerModelType.SLIM;
        if (look != null) {
            if (look.has(Look.POX)) {
                skin(collector, poseStack, m, state, slim ? POX_SLIM : POX, light, overlay);
            }
            if (look.has(Look.CALLUSES)) {
                skin(collector, poseStack, m, state, slim ? CALLUSES_SLIM : CALLUSES, light, overlay);
            }
            if (look.has(Look.LICE)) {
                skin(collector, poseStack, m, state, LICE[(int) (state.ageInTicks / 3.0F) % LICE.length], light, overlay);
            }
        }
        if (mask) {
            skin(collector, poseStack, m, state, MASK, light, overlay);
        }
        boolean cold = look != null && look.has(Look.COLD);
        if (lost != null) {
            int tone = SkinTone.of(state.skin.body().texturePath());
            leper(poseStack, collector, m, state, lost, tone, cold, mask, slim, light, overlay);
        } else if (cold && m.head.visible) {
            // a red clown nose, in 3D: an overlay on the skin landed on the eyes of some skins
            poseStack.pushPose();
            m.root().translateAndRotate(poseStack);
            m.head.translateAndRotate(poseStack);
            bit(collector, poseStack, LeperBits.COLD_NOSE, RenderTypes.entityCutout(LeperBits.TEXTURE), light, overlay, COLD_RED);
            poseStack.popPose();
        }
    }

    private static void skin(SubmitNodeCollector collector, PoseStack poseStack, PlayerModel m, AvatarRenderState state, Identifier tex, int light, int overlay) {
        collector.submitModel(m, state, poseStack, RenderTypes.entityTranslucent(tex), light, overlay, -1, null, EntityRenderState.NO_OUTLINE);
    }

    private static void bit(SubmitNodeCollector collector, PoseStack poseStack, ModelPart part, RenderType type, int light, int overlay, int tint) {
        collector.submitModelPart(part, poseStack, type, light, overlay, null, tint);
    }

    private static void leper(PoseStack poseStack, SubmitNodeCollector collector, PlayerModel m, AvatarRenderState state, int lost, int tone, boolean cold,
                              boolean mask, boolean slim, int light, int overlay) {
        RenderType type = RenderTypes.entityCutout(LeperBits.TEXTURE);
        float t = state.ageInTicks;
        // the head: ears, nose, teeth, the googly eye, or their holes
        if (m.head.visible) {
            poseStack.pushPose();
            m.root().translateAndRotate(poseStack);
            m.head.translateAndRotate(poseStack);
            bit(collector, poseStack, has(lost, LeperPart.EAR_L) ? LeperBits.EAR_L : LeperBits.HOLE_EAR_L, type, light, overlay,
                    has(lost, LeperPart.EAR_L) ? tone : -1);
            bit(collector, poseStack, has(lost, LeperPart.EAR_R) ? LeperBits.EAR_R : LeperBits.HOLE_EAR_R, type, light, overlay,
                    has(lost, LeperPart.EAR_R) ? tone : -1);
            bit(collector, poseStack, has(lost, LeperPart.NOSE) ? LeperBits.NOSE : LeperBits.HOLE_NOSE, type, light, overlay,
                    has(lost, LeperPart.NOSE) ? (cold ? COLD_RED : tone) : -1);
            if (!mask) {
                // (under the mask: the teeth would go through it)
                bit(collector, poseStack, has(lost, LeperPart.TEETH) ? LeperBits.TEETH : LeperBits.GUM, type, light, overlay, -1);
            }
            if (has(lost, LeperPart.EYE)) {
                bit(collector, poseStack, LeperBits.EYE, type, light, overlay, -1);
                // the pupil rolls around by itself
                float seed = (state.id % 17) * 0.7F;
                float dx = 0.75F * Mth.sin(t * 0.31F + seed) + 0.25F * Mth.sin(t * 1.7F);
                float dy = 0.65F * Mth.sin(t * 0.47F + seed * 1.3F) + 0.35F * state.walkAnimationSpeed * Mth.sin(state.walkAnimationPos * 1.3F);
                poseStack.pushPose();
                poseStack.translate(Mth.clamp(dx, -0.9F, 0.9F) / 16.0F, Mth.clamp(dy, -0.9F, 0.9F) / 16.0F, 0.0F);
                bit(collector, poseStack, LeperBits.PUPIL, type, light, overlay, -1);
                poseStack.popPose();
            } else {
                bit(collector, poseStack, LeperBits.HOLE_EYE, type, light, overlay, -1);
            }
            poseStack.popPose();
        }
        // the fingers under the right hand
        if (has(lost, LeperPart.FINGERS) && m.rightArm.visible) {
            poseStack.pushPose();
            m.root().translateAndRotate(poseStack);
            m.rightArm.translateAndRotate(poseStack);
            for (ModelPart f : slim ? LeperBits.FINGERS_SLIM : LeperBits.FINGERS) {
                bit(collector, poseStack, f, type, light, overlay, tone);
            }
            poseStack.popPose();
        }
        // the bell on the belt: it swings when he walks
        if (m.body.visible) {
            poseStack.pushPose();
            m.root().translateAndRotate(poseStack);
            m.body.translateAndRotate(poseStack);
            poseStack.translate(LeperBits.BELL_X / 16.0F, LeperBits.BELL_Y / 16.0F, LeperBits.BELL_Z / 16.0F);
            float swing = Mth.sin(state.walkAnimationPos * 0.6662F * 2.0F) * state.walkAnimationSpeed * 0.9F + Mth.sin(t * 0.2F) * 0.05F;
            poseStack.rotate(com.mojang.math.Axis.ZP, (swing));
            poseStack.rotate(com.mojang.math.Axis.XP, (-0.15F - 0.3F * state.walkAnimationSpeed));
            bit(collector, poseStack, LeperBits.CORD, type, light, overlay, -1);
            bit(collector, poseStack, LeperBits.BELL, type, light, overlay, -1);
            poseStack.popPose();
        }
    }

    /** True if the piece is still on. */
    private static boolean has(int lost, LeperPart part) {
        return (lost & part.bit()) == 0;
    }

    /** Your own right arm in first person: the leper's stubby fingers, the calluses. */
    public static void firstPerson(AvatarRenderer<?> renderer, PoseStack poseStack, SubmitNodeCollector collector, int light, ModelPart arm) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return;
        }
        PlayerModel m = renderer.getModel();
        boolean slim = mc.player.getSkin().model() == PlayerModelType.SLIM;
        Look look = ModData.look(mc.player);
        if (look.has(Look.CALLUSES)) {
            collector.submitModelPart(arm, poseStack, RenderTypes.entityTranslucent(slim ? CALLUSES_SLIM : CALLUSES), light, OverlayTexture.NO_OVERLAY, null);
        }
        if (look.has(Look.POX)) {
            collector.submitModelPart(arm, poseStack, RenderTypes.entityTranslucent(slim ? POX_SLIM : POX), light, OverlayTexture.NO_OVERLAY, null);
        }
        Leper leper = ModData.leper(mc.player);
        if (leper != null && arm == m.rightArm && !leper.lost(LeperPart.FINGERS.bit())) {
            int tone = SkinTone.of(mc.player.getSkin().body().texturePath());
            poseStack.pushPose();
            arm.translateAndRotate(poseStack);
            for (ModelPart f : slim ? LeperBits.FINGERS_SLIM : LeperBits.FINGERS) {
                collector.submitModelPart(f, poseStack, RenderTypes.entityCutout(LeperBits.TEXTURE), light, OverlayTexture.NO_OVERLAY, null, tone);
            }
            poseStack.popPose();
        }
    }
}
