package com.letale.client.render;

import com.letale.Letale;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;

/**
 * The glowing red eyes of a rabid farm animal, seen even in the dark. The eyes are drawn on the
 * animal's own model with a texture named like vanilla's (textures/entity/rabid/pig_temperate.png...).
 */
public final class RabidEyesLayer<S extends LivingEntityRenderState, M extends EntityModel<? super S>> extends RenderLayer<S, M> {
    private static final Map<Identifier, Identifier> EYES = new HashMap<>();
    private final LivingEntityRenderer<?, S, M> renderer;

    public RabidEyesLayer(LivingEntityRenderer<?, S, M> renderer) {
        super(renderer);
        this.renderer = renderer;
    }

    private static Identifier eyes(Identifier skin) {
        return EYES.computeIfAbsent(skin, s -> {
            String path = s.getPath();
            return Letale.id("textures/entity/rabid/" + path.substring(path.lastIndexOf('/') + 1));
        });
    }

    @Override
    public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, S state, float yRot, float xRot) {
        if (state.isInvisible || !States.is(state, States.RABID)) {
            return;
        }
        Identifier skin = this.renderer.getTextureLocation(state);
        collector.order(1).submitModel(this.getParentModel(), state, poseStack, RenderTypes.eyes(eyes(skin)), light, OverlayTexture.NO_OVERLAY,
                state.outlineColor);
    }
}
