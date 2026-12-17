package com.prigioni.client.npc;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.prigioni.Prigioni;
import com.prigioni.npc.Bandit;
import com.prigioni.npc.Guard;
import com.prigioni.npc.Npc;
import com.prigioni.npc.Prisoner;
import com.prigioni.npc.Worker;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/**
 * Every person of the prisons (prisoners, guards, the market's seller, drivers, pilots, firefighters, bandits):
 * the vanilla player model with their skin, wide or slim, posed by what they do, with their hats, cuffs and
 * jetpack on top (NpcGearLayer). Lying down (asleep, knocked out, on the bench) and face down (push-ups) are
 * turned here.
 */
public class NpcRenderer extends LivingEntityRenderer<Npc, NpcRenderState, NpcModel> {
    private static final Map<String, Identifier> TEXTURES = new HashMap<>();
    private final NpcModel wide;
    private final NpcModel slim;

    public NpcRenderer(EntityRendererProvider.Context context) {
        super(context, NpcModel.create(false), 0.5F);
        this.wide = this.model;
        this.slim = NpcModel.create(true);
        this.addLayer(new ItemInHandLayer<>(this));
        this.addLayer(new NpcGearLayer(this, context.getResourceManager()));
    }

    public static Identifier texture(String skin) {
        return TEXTURES.computeIfAbsent(skin, k -> Prigioni.id("textures/entity/" + k + ".png"));
    }

    @Override
    public NpcRenderState createRenderState() {
        return new NpcRenderState();
    }

    @Override
    public Identifier getTextureLocation(NpcRenderState s) {
        return s.texture;
    }

    @Override
    public void extractRenderState(Npc e, NpcRenderState s, float partial) {
        super.extractRenderState(e, s, partial);
        HumanoidMobRenderer.extractHumanoidRenderState(e, s, partial, this.itemModelResolver);
        s.texture = texture(e.skin());
        s.slim = e.slim();
        s.action = e.action();
        s.actionAge = Math.max(0.0F, e.actionAge() + partial);
        s.stunned = e.isStunned();
        s.side = e.side().ordinal();
        s.seed = e.getId();
        s.riding = e.isPassenger();
        s.armed = false;
        s.cuffed = false;
        s.flying = false;
        s.prisonerKind = 0;
        s.job = 0;
        if (e instanceof Prisoner p) {
            s.kind = NpcRenderState.PRISONER;
            s.prisonerKind = p.kind().ordinal();
            s.cuffed = s.action == Npc.CUFFED || p.state() == Prisoner.State.CUFFED;
            s.flying = s.action == Npc.FLY || p.state() == Prisoner.State.FLYING;
        } else if (e instanceof Guard g) {
            s.kind = NpcRenderState.GUARD;
            s.armed = g.armed();
        } else if (e instanceof Worker w) {
            s.kind = NpcRenderState.WORKER;
            s.job = w.job().ordinal();
        } else if (e instanceof Bandit) {
            s.kind = NpcRenderState.BANDIT;
        }
        s.lying = s.action == Npc.SLEEP || s.action == Npc.BENCH || s.action == Npc.PUSHUPS;
        s.faceDown = s.action == Npc.PUSHUPS;
        if (s.lying || s.riding && s.action == Npc.SIT) {
            s.walkAnimationSpeed = 0.0F;
        }
        if (s.action == Npc.PLANT) {
            s.isCrouching = true;
        }
    }

    @Override
    public void submit(NpcRenderState s, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        this.model = s.slim ? this.slim : this.wide;
        super.submit(s, poseStack, collector, camera);
    }

    @Override
    protected void setupRotations(NpcRenderState s, PoseStack poseStack, float bodyRot, float entityScale) {
        super.setupRotations(s, poseStack, bodyRot, entityScale);
        if (s.deathTime > 0.0F) {
            return;
        }
        if (s.faceDown) {
            // push-ups: pivot on the toes, the body goes up and down a little
            float up = (Mth.sin(s.actionAge * 0.25F) + 1.0F) * 0.5F;
            float tilt = 14.0F + 8.0F * up;
            poseStack.rotate(Axis.XP.rotationDegrees(-(90.0F - tilt)));
        } else if (s.lying) {
            // on the back, the middle of the body where the person is
            poseStack.translate(0.0F, 0.16F, -0.9F);
            poseStack.rotate(Axis.XP.rotationDegrees(90.0F));
        } else if (s.stunned) {
            poseStack.rotate(Axis.ZP.rotationDegrees(Mth.sin(s.ageInTicks * 0.4F + s.seed) * 4.0F));
        }
    }

    @Override
    protected boolean shouldShowName(Npc entity, double distanceToCameraSq) {
        return super.shouldShowName(entity, distanceToCameraSq) && !(entity instanceof Guard);
    }
}
