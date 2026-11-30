package com.naufraghi.client.sea;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.naufraghi.client.render.Ropes;
import com.naufraghi.entity.HookEntity;
import com.naufraghi.item.ModItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The hook (the item's model, spinning while it flies) and its rope back to the thrower's hand. */
public class HookRenderer extends EntityRenderer<HookEntity, HookRenderer.State> {
    private final ItemModelResolver items;

    public static class State extends EntityRenderState {
        public final ItemStackRenderState item = new ItemStackRenderState();
        public Vec3 pos = Vec3.ZERO;
        public Vec3 hand;
        public Vec3 cam = Vec3.ZERO;
        public float time;
        public int state;
    }

    public HookRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.items = context.getItemModelResolver();
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    protected AABB getBoundingBoxForCulling(HookEntity e, float partialTicks) {
        Entity o = e.getOwner();
        return o == null ? e.getBoundingBox() : e.getBoundingBox().minmax(o.getBoundingBox()).inflate(1.0);
    }

    @Override
    public void extractRenderState(HookEntity h, State s, float partial) {
        super.extractRenderState(h, s, partial);
        s.time = h.tickCount + partial;
        s.state = h.state();
        s.pos = h.getPosition(partial);
        this.items.updateForNonLiving(s.item, new ItemStack(ModItems.HOOK), ItemDisplayContext.GROUND, h);
        s.hand = null;
        Minecraft mc = Minecraft.getInstance();
        if (h.getOwner() instanceof Player p) {
            float yaw = Mth.lerp(partial, p.yBodyRotO, p.yBodyRot) * Mth.DEG_TO_RAD;
            Vec3 base = p.getPosition(partial);
            if (p == mc.player && mc.options.getCameraType().isFirstPerson()) {
                // first person: from low on the right of the view
                Vec3 eye = p.getEyePosition(partial);
                Vec3 look = p.getViewVector(partial);
                Vec3 right = look.cross(new Vec3(0, 1, 0)).normalize();
                s.hand = eye.add(look.scale(0.6)).add(right.scale(0.35)).add(0, -0.35, 0);
            } else {
                // the right hand of the model
                s.hand = base.add(-Math.cos(yaw) * 0.38, p.getBbHeight() * 0.55, -Math.sin(yaw) * 0.38);
            }
        }
        s.cam = mc.gameRenderer.mainCamera() != null ? mc.gameRenderer.mainCamera().position() : s.pos;
    }

    @Override
    public void submit(State s, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        poseStack.pushPose();
        poseStack.translate(0.0F, 0.15F, 0.0F);
        if (s.state == HookEntity.FLYING) {
            poseStack.rotateDegrees(Axis.YP, s.time * 30.0F);
            poseStack.rotateDegrees(Axis.XP, s.time * 18.0F);
        } else {
            poseStack.rotateDegrees(Axis.XP, 70.0F);
        }
        s.item.submit(poseStack, collector, s.lightCoords, OverlayTexture.NO_OVERLAY, s.outlineColor);
        poseStack.popPose();
        if (s.hand != null) {
            double dist = s.hand.distanceTo(s.pos);
            double sag = s.state == HookEntity.REELING || s.state == HookEntity.FLYING ? dist * 0.02 : dist * 0.08;
            Ropes.rope(collector, poseStack, s.pos, s.cam, Ropes.sag(s.hand, s.pos.add(0, 0.2, 0), sag, 16), 0.05F, s.lightCoords);
        }
        super.submit(s, poseStack, collector, camera);
    }
}
