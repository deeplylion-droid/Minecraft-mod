package com.naufraghi.client.critter;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.naufraghi.Naufraghi;
import com.naufraghi.client.render.BbModel;
import com.naufraghi.entity.Seagull;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/** The seagull: wings beating or spread in a glide, banking into turns; folded when it stands. */
public class SeagullRenderer extends MobRenderer<Seagull, SeagullRenderer.State, SeagullRenderer.Model> {
    private static final Identifier TEXTURE = Naufraghi.id("textures/entity/seagull.png");

    public static class State extends LivingEntityRenderState {
        public boolean flying;
        public float flap;
        public float glide;
        public float bank;
        public int seed;
        public final net.minecraft.client.renderer.item.ItemStackRenderState carried = new net.minecraft.client.renderer.item.ItemStackRenderState();
        public boolean hasCarried;
    }

    public SeagullRenderer(EntityRendererProvider.Context context) {
        super(context, new Model(BbModel.load(context.getResourceManager(), Naufraghi.id("geometry/seagull.bbmodel"))), 0.25F);
        // what it stole, in its beak
        this.addLayer(new net.minecraft.client.renderer.entity.layers.RenderLayer<>(this) {
            @Override
            public void submit(PoseStack poseStack, net.minecraft.client.renderer.SubmitNodeCollector collector, int light, State s, float yRot,
                               float xRot) {
                if (!s.hasCarried) {
                    return;
                }
                poseStack.pushPose();
                this.getParentModel().beak(poseStack);
                poseStack.rotateDegrees(Axis.ZP, 180.0F);
                poseStack.rotateDegrees(Axis.YP, 90.0F);
                poseStack.scale(0.8F, 0.8F, 0.8F);
                s.carried.submit(poseStack, collector, light, net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY, s.outlineColor);
                poseStack.popPose();
            }
        });
    }

    @Override
    public Identifier getTextureLocation(State state) {
        return TEXTURE;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(Seagull e, State s, float partial) {
        super.extractRenderState(e, s, partial);
        s.flying = e.flying();
        s.flap = Mth.lerp(partial, e.flapO, e.flap);
        s.glide = e.glide;
        s.bank = Mth.wrapDegrees(e.getYRot() - e.yRotO) * 4.0F;
        s.seed = e.getId();
        s.hasCarried = !e.carried().isEmpty();
        if (s.hasCarried) {
            this.itemModelResolver.updateForLiving(s.carried, e.carried(), net.minecraft.world.item.ItemDisplayContext.GROUND, e);
        }
    }

    @Override
    protected void setupRotations(State s, PoseStack poseStack, float bodyRot, float scale) {
        super.setupRotations(s, poseStack, bodyRot, scale);
        if (s.flying) {
            poseStack.translate(0.0F, 0.3F, 0.0F);
            poseStack.rotateDegrees(Axis.ZP, Mth.clamp(s.bank, -35.0F, 35.0F));
            poseStack.rotateDegrees(Axis.XP, -s.xRot);
            poseStack.translate(0.0F, -0.3F, 0.0F);
        }
    }

    public static final class Model extends EntityModel<State> {
        private final ModelPart head;
        private final ModelPart wingR;
        private final ModelPart wingL;
        private final ModelPart tipR;
        private final ModelPart tipL;
        /** The wing tips of the newer model rest rolled a quarter turn: they fold about another axis. */
        private final boolean rolledTips;
        private final ModelPart legR;
        private final ModelPart legL;
        private final ModelPart body;
        private final ModelPart whole;

        Model(BbModel bb) {
            super(bb.root, RenderTypes::entityCutout);
            this.whole = bb.bone("seagull");
            this.body = bb.bone("body");
            this.head = bb.bone("head");
            this.wingR = bb.bone("wing_r");
            this.wingL = bb.bone("wing_l");
            this.tipR = bb.bone("wingtip_r");
            this.tipL = bb.bone("wingtip_l");
            this.rolledTips = Math.abs(this.tipR.getInitialPose().zRot()) > 1.0F;
            this.legR = bb.bone("leg_r");
            this.legL = bb.bone("leg_l");
        }

        /** From the model's origin to the tip of the beak (where it holds what it stole). */
        void beak(PoseStack poseStack) {
            this.root().translateAndRotate(poseStack);
            this.whole.translateAndRotate(poseStack);
            this.body.translateAndRotate(poseStack);
            this.head.translateAndRotate(poseStack);
            // the tip of the beak: 4.5 pixels in front of the head pivot, a little below it
            poseStack.translate(0.0F, 0.06F, -4.6F / 16.0F);
        }

        private static void rot(ModelPart p, float rx, float ry, float rz) {
            p.xRot += -rx * Mth.DEG_TO_RAD;
            p.yRot += -ry * Mth.DEG_TO_RAD;
            p.zRot += rz * Mth.DEG_TO_RAD;
        }

        @Override
        public void setupAnim(State s) {
            super.setupAnim(s);
            float t = s.ageInTicks;
            if (s.flying) {
                float beat = 1.0F - s.glide;
                float a = Mth.sin(s.flap) * 38.0F * beat + 4.0F * s.glide;
                float b = Mth.sin(s.flap - 0.9F) * 22.0F * beat - 3.0F * s.glide;
                rot(this.wingR, 0, 0, a);
                rot(this.wingL, 0, 0, -a);
                rot(this.tipR, 0, 0, b);
                rot(this.tipL, 0, 0, -b);
                // legs tucked back
                rot(this.legR, -70.0F, 0, 0);
                rot(this.legL, -70.0F, 0, 0);
                rot(this.head, -s.xRot * 0.5F, 0, 0);
            } else {
                // wings folded along the body
                rot(this.wingR, 0, -78.0F, -8.0F);
                rot(this.wingL, 0, 78.0F, 8.0F);
                if (this.rolledTips) {
                    // the same fold as below, for tips that rest rolled -90 / +90 degrees
                    rot(this.tipR, -172.0F, 0, 4.0F);
                    rot(this.tipL, -172.0F, 0, -4.0F);
                } else {
                    rot(this.tipR, 0, 172.0F, 4.0F);
                    rot(this.tipL, 0, -172.0F, -4.0F);
                }
                float walk = s.walkAnimationSpeed;
                rot(this.legR, Mth.sin(s.walkAnimationPos * 1.6F) * 35.0F * walk, 0, 0);
                rot(this.legL, -Mth.sin(s.walkAnimationPos * 1.6F) * 35.0F * walk, 0, 0);
                // looking around, a peck now and then
                float peck = Math.max(0.0F, Mth.sin(t * 0.13F + s.seed) - 0.85F) / 0.15F;
                rot(this.head, -peck * 45.0F, Mth.sin(t * 0.05F + s.seed) * 35.0F, 0);
                this.body.y += -Mth.sin(s.walkAnimationPos * 3.2F) * 0.3F * walk;
            }
        }
    }
}
