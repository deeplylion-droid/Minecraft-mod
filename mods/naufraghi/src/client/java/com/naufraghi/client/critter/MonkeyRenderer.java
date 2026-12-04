package com.naufraghi.client.critter;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.naufraghi.Naufraghi;
import com.naufraghi.client.render.BbModel;
import com.naufraghi.entity.Monkey;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The monkey: the Blockbench model plays its own animations (idle, walk, sit, leap and, on top,
 * laugh, eat, hold, throw, steal); what it stole is in its hands, a straw hat on its head when it
 * has one; on its owner's shoulder it is drawn exactly there, whatever the lag.
 */
public class MonkeyRenderer extends MobRenderer<Monkey, MonkeyRenderer.State, MonkeyRenderer.Model> {
    private static final Identifier TEXTURE = Naufraghi.id("textures/entity/monkey.png");
    /** Where the hands hold a thing if the model has no {@code item} bone: from the chest pivot, in model pixels (right, down, towards the front). */
    public static final float HOLD_X = 0.0F;
    public static final float HOLD_Y = 1.5F;
    public static final float HOLD_Z = -4.2F;
    public static final float HOLD_SCALE = 0.5F;
    /** How fast the walk plays for the ground covered (the feet must not slide). */
    public static final float WALK_RATE = 2.0F;
    /** Up a trunk the body turns this far nose up (degrees), about a point this high (blocks). */
    public static final float CLIMB_PITCH = 78.0F;
    public static final float CLIMB_PIVOT = 0.32F;

    public static class State extends LivingEntityRenderState {
        public float sit;
        public float sleep;
        public float laugh;
        public float eat;
        public float climb;
        public float hold;
        public float air;
        public int act;
        public float actAge;
        public boolean hat;
        public boolean perched;
        public final ItemStackRenderState held = new ItemStackRenderState();
        public boolean hasHeld;
    }

    public MonkeyRenderer(EntityRendererProvider.Context context) {
        super(context, new Model(BbModel.load(context.getResourceManager(), Naufraghi.id("geometry/monkey.bbmodel"))), 0.28F);
        // what it holds, in front of its chest
        this.addLayer(new RenderLayer<>(this) {
            @Override
            public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, State s, float yRot, float xRot) {
                if (!s.hasHeld) {
                    return;
                }
                poseStack.pushPose();
                this.getParentModel().hands(poseStack);
                poseStack.rotateDegrees(Axis.ZP, 180.0F);
                poseStack.scale(HOLD_SCALE, HOLD_SCALE, HOLD_SCALE);
                s.held.submit(poseStack, collector, light, OverlayTexture.NO_OVERLAY, s.outlineColor);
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
    public boolean shouldRender(Monkey e, Frustum frustum, double camX, double camY, double camZ, float partial) {
        // on your own shoulder it would fill the view
        Minecraft mc = Minecraft.getInstance();
        if (e.perchedOn() >= 0 && mc.getCameraEntity() != null && mc.getCameraEntity().getId() == e.perchedOn()
                && mc.options.getCameraType().isFirstPerson()) {
            return false;
        }
        return super.shouldRender(e, frustum, camX, camY, camZ, partial);
    }

    @Override
    public void extractRenderState(Monkey e, State s, float partial) {
        super.extractRenderState(e, s, partial);
        s.sit = Mth.lerp(partial, e.sitO, e.sit);
        s.sleep = Mth.lerp(partial, e.sleepO, e.sleep);
        s.laugh = Mth.lerp(partial, e.laughO, e.laugh);
        s.eat = Mth.lerp(partial, e.eatO, e.eat);
        s.climb = Mth.lerp(partial, e.climbO, e.climb);
        s.hold = Mth.lerp(partial, e.holdO, e.hold);
        s.air = Mth.lerp(partial, e.airO, e.air);
        s.act = e.act();
        s.actAge = e.actAge(partial);
        s.hat = e.hasHat();
        s.hasHeld = !e.held().isEmpty();
        if (s.hasHeld) {
            this.itemModelResolver.updateForLiving(s.held, e.held(), ItemDisplayContext.GROUND, e);
        }
        s.perched = false;
        if (e.perchedOn() >= 0 && e.level().getEntity(e.perchedOn()) instanceof Player p) {
            // exactly on the shoulder of who carries it, this very frame
            float body = Mth.rotLerp(partial, p.yBodyRotO, p.yBodyRot);
            Vec3 at = Monkey.perchPoint(Mth.lerp(partial, p.xOld, p.getX()), Mth.lerp(partial, p.yOld, p.getY()), Mth.lerp(partial, p.zOld, p.getZ()),
                    body, p.isCrouching());
            s.x = at.x;
            s.y = at.y;
            s.z = at.z;
            s.bodyRot = body;
            s.yRot = Mth.clamp(Mth.wrapDegrees(Mth.rotLerp(partial, p.yHeadRotO, p.yHeadRot) - body), -60.0F, 60.0F);
            s.xRot = Mth.lerp(partial, p.xRotO, p.getXRot()) * 0.5F;
            s.walkAnimationSpeed = 0.0F;
            s.perched = true;
            s.sit = 1.0F;
        }
    }

    @Override
    protected void setupRotations(State s, PoseStack poseStack, float bodyRot, float scale) {
        super.setupRotations(s, poseStack, bodyRot, scale);
        if (s.climb > 0.001F) {
            poseStack.translate(0.0F, CLIMB_PIVOT, 0.0F);
            poseStack.rotateDegrees(Axis.XP, CLIMB_PITCH * s.climb);
            poseStack.translate(0.0F, -CLIMB_PIVOT, 0.0F);
        }
    }

    public static final class Model extends EntityModel<State> {
        private static final String[] CHAIN = {"root", "body", "chest"};
        private final BbModel bb;
        private final @Nullable ModelPart head;
        private final @Nullable ModelPart hat;
        private final @Nullable ModelPart item;

        Model(BbModel bb) {
            super(bb.root, RenderTypes::entityCutout);
            this.bb = bb;
            this.head = bb.find("head");
            this.hat = bb.find("hat");
            this.item = bb.find("item");
        }

        /**
         * From the model's origin to where the hands hold a thing: the model's own locator bone
         * {@code item} (the animations move it with the hands), or a point in front of the chest.
         */
        void hands(PoseStack poseStack) {
            this.root().translateAndRotate(poseStack);
            for (String name : CHAIN) {
                ModelPart p = this.bb.find(name);
                if (p != null) {
                    p.translateAndRotate(poseStack);
                }
            }
            if (this.item != null) {
                this.item.translateAndRotate(poseStack);
            } else {
                poseStack.translate(HOLD_X / 16.0F, HOLD_Y / 16.0F, HOLD_Z / 16.0F);
            }
        }

        private void play(String name, float seconds, float weight) {
            BbModel.Animation a = this.bb.animations.get(name);
            if (a != null && weight > 0.001F) {
                a.apply(seconds, weight);
            }
        }

        private float length(String name) {
            BbModel.Animation a = this.bb.animations.get(name);
            return a != null ? a.length : 0.0F;
        }

        @Override
        public void setupAnim(State s) {
            super.setupAnim(s);
            if (this.hat != null) {
                this.hat.visible = s.hat;
            }
            float t = s.ageInTicks / 20.0F;
            float climb = s.climb;
            float ground = (1.0F - climb) * (1.0F - s.sit);
            float air = s.air * ground;
            float walk = Math.min(1.0F, s.walkAnimationSpeed * 2.2F) * ground * (1.0F - air);
            this.play("idle", t, ground * (1.0F - walk) * (1.0F - air) + s.sit * 0.3F);
            float walkLen = Math.max(0.1F, this.length("walk"));
            // the loop is drawn for a block of ground
            this.play("walk", s.walkAnimationPos * 0.6662F / Mth.TWO_PI * walkLen * WALK_RATE, walk);
            // scrambling up a trunk: the walk, fast
            this.play("walk", t * 2.4F, climb);
            this.play("leap", this.length("leap") * 0.5F, air);
            this.play("sit", t, s.sit * (1.0F - climb));
            this.play("laugh", t, s.laugh);
            this.play("eat", t, s.eat);
            this.play("hold", t, s.hold * (1.0F - s.eat));
            String act = s.act == Monkey.ACT_THROW ? "throw" : s.act == Monkey.ACT_STEAL ? "steal" : null;
            if (act != null) {
                float len = this.length(act);
                float at = s.actAge / 20.0F;
                if (at < len) {
                    // in over two ticks, out over the last three
                    float w = Math.min(1.0F, Math.min(at / 0.1F, (len - at) / 0.15F));
                    this.play(act, at, w);
                }
            }
            if (this.head != null) {
                float awake = 1.0F - s.sleep;
                this.head.yRot += s.yRot * Mth.DEG_TO_RAD * awake;
                this.head.xRot += s.xRot * Mth.DEG_TO_RAD * awake + 0.55F * s.sleep;
            }
        }
    }
}
