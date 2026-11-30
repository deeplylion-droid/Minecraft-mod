package com.naufraghi.client.critter;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.naufraghi.Naufraghi;
import com.naufraghi.client.render.BbModel;
import com.naufraghi.entity.Crab;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/** The crab: scuttles sideways (it turns its body across the way it walks), claws up when angry. */
public class CrabRenderer extends MobRenderer<Crab, CrabRenderer.State, CrabRenderer.Model> {
    private static final Identifier TEXTURE = Naufraghi.id("textures/entity/crab.png");

    public static class State extends LivingEntityRenderState {
        public float side;
        public boolean angry;
        public int seed;
    }

    public CrabRenderer(EntityRendererProvider.Context context) {
        super(context, new Model(BbModel.load(context.getResourceManager(), Naufraghi.id("geometry/crab.bbmodel"))), 0.35F);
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
    public void extractRenderState(Crab e, State s, float partial) {
        super.extractRenderState(e, s, partial);
        s.side = Mth.lerp(partial, e.sideO, e.side);
        s.angry = e.isAggressive();
        s.seed = e.getId();
    }

    @Override
    protected void setupRotations(State s, PoseStack poseStack, float bodyRot, float scale) {
        // sideways: the body turns across the way it walks
        super.setupRotations(s, poseStack, bodyRot + 90.0F * s.side, scale);
    }

    public static final class Model extends EntityModel<State> {
        private final ModelPart body;
        private final ModelPart[] legs = new ModelPart[6];
        private final ModelPart armR;
        private final ModelPart armL;
        private final ModelPart fingerR;
        private final ModelPart fingerL;
        private final ModelPart eyeR;
        private final ModelPart eyeL;

        Model(BbModel bb) {
            super(bb.root, RenderTypes::entityCutout);
            this.body = bb.bone("body");
            for (int i = 0; i < 3; i++) {
                this.legs[i] = bb.bone("leg_r" + (i + 1));
                this.legs[3 + i] = bb.bone("leg_l" + (i + 1));
            }
            this.armR = bb.bone("arm_r");
            this.armL = bb.bone("arm_l");
            this.fingerR = bb.bone("finger_r");
            this.fingerL = bb.bone("finger_l");
            this.eyeR = bb.bone("eye_r");
            this.eyeL = bb.bone("eye_l");
        }

        private static void rot(ModelPart p, float rx, float ry, float rz) {
            p.xRot += -rx * Mth.DEG_TO_RAD;
            p.yRot += -ry * Mth.DEG_TO_RAD;
            p.zRot += rz * Mth.DEG_TO_RAD;
        }

        @Override
        public void setupAnim(State s) {
            super.setupAnim(s);
            float pos = s.walkAnimationPos * 2.6F;
            float spd = Math.min(1.0F, s.walkAnimationSpeed * 1.6F);
            float t = s.ageInTicks;
            for (int i = 0; i < 6; i++) {
                boolean right = i < 3;
                float ph = pos + i * 2.1F + (right ? 0.0F : (float) Math.PI);
                float lift = Math.max(0.0F, Mth.sin(ph)) * 22.0F * spd;
                rot(this.legs[i], 0, Mth.cos(ph) * 12.0F * spd, right ? lift : -lift);
            }
            this.body.y += -Math.abs(Mth.sin(pos)) * 0.35F * spd;
            rot(this.body, 0, 0, Mth.sin(pos) * 3.0F * spd);
            if (s.angry) {
                float snap = Math.abs(Mth.sin(t * 0.7F)) * 35.0F;
                rot(this.armR, 28.0F + Mth.sin(t * 0.3F) * 6.0F, -10.0F, 10.0F);
                rot(this.armL, 28.0F + Mth.cos(t * 0.3F) * 6.0F, 10.0F, -10.0F);
                rot(this.fingerR, snap, 0, 0);
                rot(this.fingerL, Math.abs(Mth.cos(t * 0.7F)) * 35.0F, 0, 0);
            } else {
                // a click now and then
                float k = Mth.sin(t * 0.11F + s.seed);
                float click = k > 0.92F ? (k - 0.92F) / 0.08F : 0.0F;
                rot(this.fingerR, click * 30.0F, 0, 0);
                rot(this.fingerL, Math.max(0.0F, Mth.sin(t * 0.09F + s.seed * 3) - 0.92F) / 0.08F * 30.0F, 0, 0);
                rot(this.armR, Mth.sin(t * 0.05F + s.seed) * 4.0F, 0, 0);
                rot(this.armL, Mth.cos(t * 0.05F + s.seed) * 4.0F, 0, 0);
            }
            rot(this.eyeR, Mth.sin(t * 0.2F + s.seed) * 6.0F, 0, 0);
            rot(this.eyeL, Mth.sin(t * 0.17F + s.seed * 2) * 6.0F, 0, 0);
        }
    }
}
