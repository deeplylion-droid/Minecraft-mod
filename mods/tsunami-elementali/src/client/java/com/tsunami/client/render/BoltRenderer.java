package com.tsunami.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.tsunami.Tsunami;
import com.tsunami.element.Element;
import com.tsunami.entity.ElementBolt;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/** Shots of the elements: glowing balls in the element's colour (the trail is made of particles). */
public class BoltRenderer extends EntityRenderer<ElementBolt, BoltRenderer.State> {
    public static final Identifier GLOW = Tsunami.id("textures/entity/glow.png");
    public static final Identifier CORE = Tsunami.id("textures/entity/glow_core.png");
    /** A gold coin of the Golden King and of the gold cannon. */
    public static final Identifier COIN = Tsunami.id("textures/entity/moneta.png");

    public static class State extends EntityRenderState {
        public int kind;
        public int colour;
        public float size;
        public boolean glitch;
    }

    public BoltRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(ElementBolt e, State s, float partial) {
        super.extractRenderState(e, s, partial);
        Element el = e.element();
        s.kind = e.kind();
        s.colour = s.kind == ElementBolt.ENERGY ? 0x6FF6FF : el == null ? 0xFFFFFF : el.colour;
        s.size = e.size();
        s.glitch = el == Element.GLITCH;
        if (s.glitch && ((int) s.ageInTicks / 2) % 3 == 0) {
            // the glitch flickers between its two colours
            s.colour = 0x16F2FF;
        }
    }

    @Override
    public void submit(State s, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        float r = Math.max(0.2F, s.size);
        float pulse = 1.0F + 0.1F * Mth.sin(s.ageInTicks * 1.3F);
        poseStack.pushPose();
        poseStack.translate(0.0F, 0.25F, 0.0F);
        if (s.glitch) {
            // it jumps about by a pixel or two, like a broken frame
            int t = (int) s.ageInTicks;
            if ((t * 7) % 5 == 0) {
                poseStack.translate(((t * 13) % 3 - 1) * 0.12F, ((t * 5) % 3 - 1) * 0.12F, 0.0F);
            }
        }
        if (s.kind == ElementBolt.COIN) {
            Beams.billboard(poseStack, collector, GLOW, camera.orientation, 0.42F * pulse, 0x90000000 | 0xFFD54A, 0.0F, false);
            poseStack.pushPose();
            poseStack.rotateDegrees(com.mojang.math.Axis.YP, s.ageInTicks * 36.0F);
            float h = 0.2F;
            collector.submitCustomGeometry(poseStack, net.minecraft.client.renderer.rendertype.RenderTypes.entityCutout(COIN), (pose, buffer) -> {
                for (int side = 0; side < 2; side++) {
                    float z = side == 0 ? 0.01F : -0.01F;
                    float n = side == 0 ? 1.0F : -1.0F;
                    float[][] q = side == 0 ? new float[][] {{-h, -h, 0, 1}, {h, -h, 1, 1}, {h, h, 1, 0}, {-h, h, 0, 0}}
                            : new float[][] {{-h, h, 0, 0}, {h, h, 1, 0}, {h, -h, 1, 1}, {-h, -h, 0, 1}};
                    for (float[] v : q) {
                        buffer.addVertex(pose, v[0], v[1], z).setColor(-1).setUv(v[2], v[3])
                                .setOverlay(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY).setLight(Beams.FULL).setNormal(pose, 0, 0, n);
                    }
                }
            });
            poseStack.popPose();
        } else if (s.kind == ElementBolt.ORB) {
            // the void: a black heart with a violet halo
            Beams.billboard(poseStack, collector, GLOW, camera.orientation, r * 1.5F * pulse, 0xE0000000 | s.colour, s.ageInTicks * 0.1F, false);
            Beams.billboard(poseStack, collector, CORE, camera.orientation, r * 0.7F, 0xFF050008, 0.0F, false);
        } else {
            Beams.billboard(poseStack, collector, GLOW, camera.orientation, r * 1.4F * pulse, 0xD0000000 | s.colour, s.ageInTicks * 0.2F, false);
            int core = s.kind == ElementBolt.METEOR ? 0xFFFFE6A0 : 0xFFFFFFFF;
            Beams.billboard(poseStack, collector, CORE, camera.orientation, r * 0.55F, core, 0.0F, false);
        }
        poseStack.popPose();
        super.submit(s, poseStack, collector, camera);
    }
}
