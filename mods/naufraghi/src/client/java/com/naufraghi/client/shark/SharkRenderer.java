package com.naufraghi.client.shark;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.naufraghi.Naufraghi;
import com.naufraghi.client.render.BbModel;
import com.naufraghi.entity.Shark;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;

/** The great white: Blockbench model, every movement made in code from the shark's state. */
public class SharkRenderer extends MobRenderer<Shark, SharkRenderer.State, SharkModel> {
    public static final Identifier TEXTURE = Naufraghi.id("textures/entity/shark.png");
    public static final Identifier GLOW = Naufraghi.id("textures/entity/shark_glow.png");

    public static class State extends LivingEntityRenderState {
        public float swim;
        public float bend;
        public float pitch;
        public int mode;
        public float action;
        public boolean holding;
        public float time;
    }

    public SharkRenderer(EntityRendererProvider.Context context) {
        super(context, new SharkModel(BbModel.load(context.getResourceManager(), Naufraghi.id("geometry/shark.bbmodel"))), 1.1F);
        this.shadowStrength = 0.5F;
        this.addLayer(new EyesLayer<>(this) {
            @Override
            public RenderType renderType() {
                return RenderTypes.eyes(GLOW);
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
    public void extractRenderState(Shark e, State s, float partial) {
        super.extractRenderState(e, s, partial);
        s.swim = Mth.lerp(partial, e.swimO, e.swim);
        s.bend = Mth.lerp(partial, e.bendO, e.bend);
        s.pitch = Mth.lerp(partial, e.pitchSmoothO, e.pitchSmooth);
        s.mode = e.mode();
        s.action = e.actionAge(partial);
        s.holding = s.mode == Shark.RAFT && s.action >= 0 && s.action < 100000;
        s.time = e.tickCount + partial;
    }

    @Override
    protected AABB getBoundingBoxForCulling(Shark e, float partialTicks) {
        return e.getBoundingBox().inflate(4.8, 1.6, 4.8);
    }

    @Override
    protected void setupRotations(State s, PoseStack poseStack, float bodyRot, float entityScale) {
        poseStack.rotateDegrees(Axis.YP, 180.0F - bodyRot);
        float axis = (float) Shark.AXIS;
        poseStack.translate(0.0F, axis, 0.0F);
        poseStack.rotateDegrees(Axis.XP, -s.pitch);
        if (s.deathTime > 0.0F) {
            // rolls over, belly up
            float roll = Math.min(1.0F, s.deathTime / 28.0F);
            roll = roll * roll * (3.0F - 2.0F * roll);
            poseStack.rotateDegrees(Axis.ZP, roll * 180.0F);
        }
        poseStack.translate(0.0F, -axis, 0.0F);
    }

    @Override
    public void submit(State s, PoseStack poseStack, SubmitNodeCollector collector, net.minecraft.client.renderer.state.level.CameraRenderState camera) {
        super.submit(s, poseStack, collector, camera);
    }
}
