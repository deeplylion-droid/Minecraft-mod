package com.soldi.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.soldi.Soldi;
import com.soldi.entity.Collector;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/** The tax collector, from his Blockbench model: he walks, asks, shuts the case, stamps, tips his hat. */
public class CollectorRenderer extends EntityRenderer<Collector, CollectorRenderer.State> {
    private static final Identifier TEX = Soldi.id("textures/entity/esattore.png");
    /** Ticks to grow out of the puff. */
    private static final float APPEAR = 5.0F;

    public static class State extends EntityRenderState {
        float yaw;
        int action;
        float actionTime;
        float walked;
        boolean walking;
        float appear;
    }

    private final Model model;

    public CollectorRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.35F;
        this.model = new Model(BbModel.load(context.getResourceManager(), Soldi.id("geometry/esattore.bbmodel")));
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(Collector e, State s, float partial) {
        super.extractRenderState(e, s, partial);
        s.yaw = e.getYRot(partial);
        s.action = e.action();
        s.actionTime = e.tickCount - e.actionSince + partial;
        s.walking = e.walking();
        s.walked = Mth.lerp(partial, e.walkedO, e.walked);
        s.appear = Mth.clamp((e.tickCount + partial) / APPEAR, 0.0F, 1.0F);
    }

    @Override
    public void submit(State s, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        poseStack.pushPose();
        poseStack.rotateDegrees(Axis.YP, 180.0F - s.yaw);
        float k = s.appear;
        float grow = k >= 1.0F ? 1.0F : 0.4F + 0.6F * k + 0.18F * Mth.sin(k * Mth.PI);
        poseStack.scale(-grow, -grow, grow);
        poseStack.translate(0.0F, -1.501F, 0.0F);
        collector.submitModel(this.model, s, poseStack, this.model.renderType(TEX), s.lightCoords, OverlayTexture.NO_OVERLAY, s.outlineColor);
        poseStack.popPose();
        super.submit(s, poseStack, collector, camera);
    }

    /** The animations of the file: "idle" always, "walk" while he keeps up with somebody, and what he is doing. */
    static final class Model extends EntityModel<State> {
        private final BbModel bb;

        Model(BbModel bb) {
            super(bb.root, RenderTypes::entityCutout);
            this.bb = bb;
        }

        private static String animation(int action) {
            return switch (action) {
                case Collector.ASK -> "chiede";
                case Collector.TAKE -> "incassa";
                case Collector.GREET -> "saluta";
                case Collector.STAMP -> "timbra";
                default -> null;
            };
        }

        @Override
        public void setupAnim(State s) {
            super.setupAnim(s);
            BbModel.Animation act = this.bb.animations.get(String.valueOf(animation(s.action)));
            BbModel.Animation idle = this.bb.animations.get("idle");
            BbModel.Animation walk = this.bb.animations.get("walk");
            // one animation of the arms at a time: the action, or the walk, or the watch he looks at while he waits
            float steps = s.walked / 20.0F * 1.4F;
            if (act == null) {
                if (s.walking && walk != null) {
                    walk.apply(steps, 1.0F);
                } else if (idle != null) {
                    idle.apply(s.ageInTicks / 20.0F, 1.0F);
                }
            } else {
                act.apply(Math.min(s.actionTime / 20.0F, act.loop ? Float.MAX_VALUE : act.length), 1.0F);
                // he keeps up with somebody who runs: only his legs
                BbModel.Animation legs = this.bb.animations.get("passi");
                if (legs != null && s.walking && s.action != Collector.STAMP) {
                    legs.apply(steps, 1.0F);
                }
            }
            ModelPart stamp = this.bb.find("timbro");
            if (stamp != null) {
                stamp.visible = s.action == Collector.STAMP;
            }
        }
    }
}
