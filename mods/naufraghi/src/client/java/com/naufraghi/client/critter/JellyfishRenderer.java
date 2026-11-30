package com.naufraghi.client.critter;

import com.mojang.blaze3d.vertex.PoseStack;
import com.naufraghi.Naufraghi;
import com.naufraghi.client.render.BbModel;
import com.naufraghi.entity.Jellyfish;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/**
 * The jellyfish: a see-through bell that squeezes and relaxes, tentacles and frilly arms trailing and
 * swaying; the rim, the middle and the arms glow in the dark.
 */
public class JellyfishRenderer extends MobRenderer<Jellyfish, JellyfishRenderer.State, JellyfishRenderer.Model> {
    private static final String[] COLOURS = {"pink", "blue", "amber"};
    private static final Identifier[] TEXTURES = new Identifier[3];
    private static final Identifier[] GLOWS = new Identifier[3];

    static {
        for (int i = 0; i < 3; i++) {
            TEXTURES[i] = Naufraghi.id("textures/entity/jellyfish_" + COLOURS[i] + ".png");
            GLOWS[i] = Naufraghi.id("textures/entity/jellyfish_" + COLOURS[i] + "_glow.png");
        }
    }

    public static class State extends LivingEntityRenderState {
        public int colour;
        public float pulse;
        public float time;
        public float speed;
    }

    public JellyfishRenderer(EntityRendererProvider.Context context) {
        super(context, new Model(BbModel.load(context.getResourceManager(), Naufraghi.id("geometry/jellyfish.bbmodel"))), 0.0F);
        this.addLayer(new RenderLayer<>(this) {
            @Override
            public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, State s, float yRot, float xRot) {
                collector.submitModel(this.getParentModel(), s, poseStack, RenderTypes.eyes(GLOWS[s.colour]), light, OverlayTexture.NO_OVERLAY,
                        -1, null, s.outlineColor);
            }
        });
    }

    @Override
    public Identifier getTextureLocation(State s) {
        return TEXTURES[s.colour];
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(Jellyfish e, State s, float partial) {
        super.extractRenderState(e, s, partial);
        s.colour = Math.floorMod(e.colour(), 3);
        s.pulse = e.pulse(partial);
        s.time = e.tickCount + partial + e.getId() * 13;
        s.speed = (float) e.getDeltaMovement().length();
    }

    public static final class Model extends EntityModel<State> {
        private final ModelPart bell;
        private final ModelPart[] arms = new ModelPart[4];
        private final ModelPart[] tentacles = new ModelPart[8];
        private final ModelPart[] tips = new ModelPart[8];

        Model(BbModel bb) {
            super(bb.root, RenderTypes::entityTranslucent);
            this.bell = bb.bone("bell");
            for (int i = 0; i < 4; i++) {
                this.arms[i] = bb.bone("arm_" + i);
            }
            for (int i = 0; i < 8; i++) {
                this.tentacles[i] = bb.bone("tentacle_" + i);
                this.tips[i] = bb.bone("tentacle_" + i + "_b");
            }
        }

        @Override
        public void setupAnim(State s) {
            super.setupAnim(s);
            float p = s.pulse;
            // the bell squeezes in and stretches up, then relaxes
            this.bell.xScale = 1.0F - 0.16F * p;
            this.bell.zScale = 1.0F - 0.16F * p;
            this.bell.yScale = 1.0F + 0.12F * p;
            for (int i = 0; i < 8; i++) {
                float ph = s.time * 0.11F + i * 0.8F;
                // they trail behind when it swims up, and sway
                this.tentacles[i].xRot += (0.12F * Mth.sin(ph) - 0.25F * p) * (i % 2 == 0 ? 1 : -1);
                this.tentacles[i].zRot += 0.12F * Mth.cos(ph * 0.9F);
                this.tips[i].xRot += 0.25F * Mth.sin(ph - 0.9F);
                this.tips[i].zRot += 0.2F * Mth.cos(ph * 0.8F - 0.7F);
            }
            for (int i = 0; i < 4; i++) {
                this.arms[i].yRot += 0.3F * Mth.sin(s.time * 0.05F + i);
                this.arms[i].xRot += 0.1F * Mth.sin(s.time * 0.09F + i * 1.3F);
            }
        }
    }
}
