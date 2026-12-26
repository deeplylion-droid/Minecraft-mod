package com.troll.client.creature;

import com.mojang.blaze3d.vertex.PoseStack;
import com.troll.creature.CreatureAct;
import com.troll.creature.CreatureFile;
import com.troll.entity.Shark;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;

/** The sharks that swim by themselves: the arena's enemies and the creature's friends. */
public class SharkRenderer extends EntityRenderer<Shark, SharkRenderer.State> {
    public static class State extends EntityRenderState {
        final SharkPose pose = new SharkPose();
    }

    public SharkRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.0F;
        SharkModels.load(context.getResourceManager());
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(Shark e, State s, float partial) {
        super.extractRenderState(e, s, partial);
        CreatureFile f = CreatureFile.client();
        SharkPose p = s.pose;
        p.body = SharkModels.body(e.stage(), f.last());
        p.length = e.length();
        p.hostile = e.hostile();
        p.age = e.tickCount + partial;
        p.swim = Mth.lerp(partial, e.swimO, e.swim);
        p.going = 1.0F;
        p.bend = Mth.lerp(partial, e.bendO, e.bend);
        p.yaw = e.getYRot(partial);
        p.pitch = Mth.lerp(partial, e.pitchO, e.pitch);
        p.act = e.act();
        p.actAge = p.act == CreatureAct.NONE ? -1.0F : e.modeAge(partial);
        p.out = Mth.lerp(partial, e.dryO, e.dry);
        p.height = e.getBbHeight();
        p.red = e.hurtTime > 0 || e.deathTime > 0 ? 1.0F : 0.0F;
        p.dead = e.deathTime <= 0 ? 0.0F : Mth.clamp((e.deathTime + partial) / 20.0F, 0.01F, 1.0F);
        p.grown = -1.0F;
    }

    @Override
    public void submit(State s, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        SharkModels.submit(s.pose, poseStack, collector, s.lightCoords, s.outlineColor);
        super.submit(s, poseStack, collector, camera);
    }

    @Override
    protected AABB getBoundingBoxForCulling(Shark e, float partial) {
        return e.getBoundingBox().inflate(e.length() * 0.5);
    }
}
