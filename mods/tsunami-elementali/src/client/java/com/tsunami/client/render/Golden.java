package com.tsunami.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.tsunami.Tsunami;
import com.tsunami.data.ModData;
import com.tsunami.power.Gild;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;

/**
 * The Midas touch seen by everybody: a creature (or a player) hit by the gold gets more and more golden, and a
 * golden statue is all gold and does not move. The gold is the same model drawn again over the body with a
 * golden texture (which looks right on any model's texture layout: it is the same everywhere).
 */
public final class Golden {
    private Golden() {
    }

    public static final Identifier TEXTURE = Tsunami.id("textures/entity/gold_statue.png");
    /** 0..1 how golden; 1 = a statue. Null = not golden. */
    public static final RenderStateDataKey<Float> GOLD = RenderStateDataKey.create(() -> "tsunami:gold");

    /** Copies the gold into the render state; a statue's animation stops where it was. */
    public static void extract(LivingEntity e, LivingEntityRenderState s) {
        float g = Gild.goldness(e);
        s.setData(GOLD, g > 0.0F ? g : null);
        if (g >= 1.0F) {
            Long until = e.getAttached(ModData.STATUE);
            // frozen: the same instant of the idle until it ends
            s.ageInTicks = until == null ? 0.0F : (float) (until % 600L);
            s.walkAnimationSpeed = 0.0F;
        }
    }

    public static boolean statue(LivingEntityRenderState s) {
        Float g = s.getData(GOLD);
        return g != null && g >= 1.0F;
    }

    /** The golden coat, over every living creature's model. */
    public static final class Layer<S extends LivingEntityRenderState, M extends EntityModel<? super S>> extends RenderLayer<S, M> {
        public Layer(RenderLayerParent<S, M> parent) {
            super(parent);
        }

        @Override
        public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, S s, float yRot, float xRot) {
            Float g = s.getData(GOLD);
            if (g == null || s.isInvisible) {
                return;
            }
            int alpha = g >= 1.0F ? 255 : (int) (60.0F + 150.0F * g);
            // a statue shines a little in the dark
            int lit = g >= 1.0F ? Math.max(light, 0x00A000A0) : light;
            collector.order(3).submitModel(this.getParentModel(), s, poseStack, RenderTypes.entityTranslucent(TEXTURE), lit,
                    LivingEntityRenderer.getOverlayCoords(s, 0.0F), (alpha << 24) | 0xFFFFFF, null, s.outlineColor);
        }
    }
}
