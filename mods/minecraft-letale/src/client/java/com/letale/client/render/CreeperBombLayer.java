package com.letale.client.render;

import com.letale.Letale;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.monster.creeper.CreeperModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.CreeperRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;

/**
 * The atomic bomb strapped to every creeper's back: harness, radiation plate, detonator with red
 * digits and a light that blinks, faster and faster while the creeper swells (and the bomb rattles).
 */
public final class CreeperBombLayer extends RenderLayer<CreeperRenderState, CreeperModel> {
    private static final Identifier TEXTURE = Letale.id("textures/entity/nuke_pack.png");
    private static final Identifier GLOW = Letale.id("textures/entity/nuke_pack_glow.png");

    /** {bomb pitch, bomb roll, light on (1) or off (0)}. */
    static final class Bomb extends Model<float[]> {
        private final @Nullable ModelPart bomb;
        private final @Nullable ModelPart light;

        Bomb(ModelPart root, @Nullable ModelPart bomb, @Nullable ModelPart light) {
            super(root, RenderTypes::entityCutout);
            this.bomb = bomb;
            this.light = light;
        }

        @Override
        public void setupAnim(float[] s) {
            this.resetPose();
            if (this.bomb != null) {
                this.bomb.xRot += s[0];
                this.bomb.zRot += s[1];
            }
            if (this.light != null) {
                this.light.visible = s[2] > 0.5F;
            }
        }
    }

    private static @Nullable Bomb model;
    private static boolean tried;

    private static @Nullable Bomb model() {
        if (!tried) {
            tried = true;
            BbModel bb = Models.nuke();
            ModelPart root = bb == null ? null : bb.find("nuke_pack");
            if (root != null) {
                root.setInitialPose(PartPose.ZERO);
                root.resetPose();
                model = new Bomb(root, bb.find("bomb"), bb.find("light"));
            }
        }
        return model;
    }

    public CreeperBombLayer(RenderLayerParent<CreeperRenderState, CreeperModel> parent) {
        super(parent);
    }

    /** Is the light on now? Slow blinks when calm, frantic when swelling. */
    static boolean lightOn(float age, float swell) {
        if (swell > 0.01F) {
            float period = Mth.lerp(swell, 8.0F, 2.0F);
            return (age % period) < period * 0.5F;
        }
        return (age % 30.0F) < 3.0F;
    }

    @Override
    public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, CreeperRenderState state, float yRot, float xRot) {
        if (state.isInvisible) {
            return;
        }
        Bomb m = model();
        if (m == null) {
            return;
        }
        float swell = state.swelling;
        float age = state.ageInTicks;
        // it rattles in its straps while the creeper swells
        float rattle = swell * swell * 0.09F;
        float pitch = Mth.sin(age * 2.7F) * rattle;
        float roll = Mth.cos(age * 3.3F) * rattle;
        boolean on = lightOn(age, swell);
        int overlay = LivingEntityRenderer.getOverlayCoords(state, 0.0F);
        ModelPart root = this.getParentModel().root();
        ModelPart body = root.getChild("body");
        poseStack.pushPose();
        root.translateAndRotate(poseStack);
        body.translateAndRotate(poseStack);
        collector.submitModel(m, new float[]{pitch, roll, 1.0F}, poseStack, RenderTypes.entityCutout(TEXTURE), light, overlay,
                state.outlineColor);
        collector.order(1).submitModel(m, new float[]{pitch, roll, on ? 1.0F : 0.0F}, poseStack, RenderTypes.eyes(GLOW), light,
                OverlayTexture.NO_OVERLAY, EntityRenderState.NO_OUTLINE);
        poseStack.popPose();
    }
}
