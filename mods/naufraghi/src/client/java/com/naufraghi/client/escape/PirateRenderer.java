package com.naufraghi.client.escape;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.naufraghi.Naufraghi;
import com.naufraghi.client.render.BbModel;
import com.naufraghi.entity.Pirate;
import com.naufraghi.item.ModItems;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * Tobia's old crew: the same skeleton and the same clips as Tobia, plus their own (the rolling walk,
 * the cutlass slash, the pistol shot and reload, the taunt, falling dead on the back, swimming, the
 * parrot's wings). Which pieces show depends on who it is: the captain has the tricorn and the
 * parrot, a sailor may have a patch, a hook instead of the left hand or a peg leg.
 */
public class PirateRenderer extends MobRenderer<Pirate, PirateRenderer.State, PirateRenderer.Model> {
    private static final Identifier CAPTAIN = Naufraghi.id("textures/entity/pirate/captain.png");
    private static final Identifier[] CREW = {
            Naufraghi.id("textures/entity/pirate/crew_1.png"), Naufraghi.id("textures/entity/pirate/crew_2.png"),
            Naufraghi.id("textures/entity/pirate/crew_3.png"), Naufraghi.id("textures/entity/pirate/crew_4.png")};
    private static final Identifier TOBIA = Naufraghi.id("textures/entity/tobia.png");
    /** Per crew face (look 0..3): an eye patch, a hook for the left hand, a peg for the right leg. */
    public static final boolean[] PATCH = {false, false, true, false};
    public static final boolean[] HOOK = {false, true, false, false};
    public static final boolean[] PEG = {false, false, false, true};

    public static class State extends LivingEntityRenderState {
        public int kind;
        public int look;
        public int action;
        public float actionAge;
        public boolean swimming;
        public boolean drinking;
        public final ItemStackRenderState bottle = new ItemStackRenderState();
    }

    /** Made the first time it is needed (an ItemStack made while the class loads breaks the resource reload). */
    private static @Nullable ItemStack rum;

    private static ItemStack rum() {
        if (rum == null) {
            rum = new ItemStack(ModItems.RUM);
        }
        return rum;
    }

    private final boolean ownModel;

    public PirateRenderer(EntityRendererProvider.Context context) {
        super(context, load(context), 0.45F);
        this.ownModel = this.model.own;
        // the bottle of rum in the left hand while the captain drinks
        this.addLayer(new RenderLayer<>(this) {
            @Override
            public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, State s, float yRot, float xRot) {
                if (!s.drinking) {
                    return;
                }
                poseStack.pushPose();
                if (this.getParentModel().leftHand(poseStack)) {
                    poseStack.translate(0.0F, 0.55F, -0.05F);
                    poseStack.rotateDegrees(Axis.XP, -90.0F);
                    poseStack.scale(0.55F, 0.55F, 0.55F);
                    s.bottle.submit(poseStack, collector, light, OverlayTexture.NO_OVERLAY, s.outlineColor);
                }
                poseStack.popPose();
            }
        });
    }

    private static Model load(EntityRendererProvider.Context context) {
        try {
            return new Model(BbModel.load(context.getResourceManager(), Naufraghi.id("geometry/pirate.bbmodel")), true);
        } catch (RuntimeException e) {
            Naufraghi.LOGGER.warn("No pirate model: the pirates are drawn with Tobia's");
            return new Model(BbModel.load(context.getResourceManager(), Naufraghi.id("geometry/tobia.bbmodel")), false);
        }
    }

    @Override
    public Identifier getTextureLocation(State s) {
        if (!this.ownModel) {
            return TOBIA;
        }
        return s.kind == Pirate.CAPTAIN ? CAPTAIN : CREW[Math.floorMod(s.look, CREW.length)];
    }

    @Override
    protected float getFlipDegrees() {
        // the death clip lays the body on the ground by itself
        return this.ownModel ? 0.0F : 90.0F;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(Pirate e, State s, float partial) {
        super.extractRenderState(e, s, partial);
        s.kind = e.kind();
        s.look = e.look();
        s.action = e.action();
        s.actionAge = e.actionAge(partial);
        s.swimming = e.swimming() || e.isInWater();
        s.drinking = s.action == Pirate.A_DRINK && s.actionAge < Pirate.ACTION_TICKS[Pirate.A_DRINK] && s.deathTime <= 0.0F;
        if (s.drinking) {
            this.itemModelResolver.updateForLiving(s.bottle, rum(), ItemDisplayContext.FIXED, e);
        }
    }

    public static final class Model extends EntityModel<State> {
        private final BbModel bb;
        final boolean own;
        private final @Nullable ModelPart top, body, torso, head, jaw, armL, foreL, handL, armR, foreR;
        private final @Nullable ModelPart hat, patch, hook, cutlass, pistol, parrot, parrotHead;
        private final @Nullable ModelPart peg, shinR, footR, bandanaFront, bandanaTail, crab, stick, beard;

        Model(BbModel bb, boolean own) {
            super(bb.root, RenderTypes::entityCutout);
            this.bb = bb;
            this.own = own;
            this.top = bb.find("root");
            this.body = bb.find("body");
            this.torso = bb.find("torso");
            this.head = bb.find("head");
            this.jaw = bb.find("jaw");
            this.armL = bb.find("arm_l");
            this.foreL = bb.find("forearm_l");
            this.handL = bb.find("hand_l");
            this.armR = bb.find("arm_r");
            this.foreR = bb.find("forearm_r");
            this.hat = bb.find("hat");
            this.patch = bb.find("patch");
            this.hook = bb.find("hook");
            this.cutlass = bb.find("cutlass");
            this.pistol = bb.find("pistol");
            this.parrot = bb.find("parrot");
            this.parrotHead = bb.find("parrot_head");
            this.peg = bb.find("peg");
            this.shinR = bb.find("shin_r");
            this.footR = bb.find("foot_r");
            this.bandanaFront = bb.find("bandana_front");
            this.bandanaTail = bb.find("bandana_tail_1");
            this.crab = bb.find("crab");
            this.stick = bb.find("stick");
            this.beard = bb.find("beard_1");
        }

        /** From the model's origin to the left wrist (false if the model lacks a bone of the way). */
        boolean leftHand(PoseStack poseStack) {
            if (this.top == null || this.body == null || this.torso == null || this.armL == null || this.foreL == null) {
                return false;
            }
            this.root().translateAndRotate(poseStack);
            this.top.translateAndRotate(poseStack);
            this.body.translateAndRotate(poseStack);
            this.torso.translateAndRotate(poseStack);
            this.armL.translateAndRotate(poseStack);
            this.foreL.translateAndRotate(poseStack);
            return true;
        }

        private static void show(@Nullable ModelPart p, boolean visible) {
            if (p != null) {
                p.visible = visible;
            }
        }

        private boolean has(String clip) {
            return this.bb.animations.containsKey(clip);
        }

        private float length(String clip) {
            BbModel.Animation a = this.bb.animations.get(clip);
            return a != null ? a.length : 0.0F;
        }

        private void play(String clip, float seconds, float weight) {
            BbModel.Animation a = this.bb.animations.get(clip);
            if (a != null && weight > 0.001F) {
                a.apply(seconds, weight);
            }
        }

        /** 0..1 weight of an action that is {@code age} ticks in and lasts {@code len}: in and out over 3 ticks. */
        private static float envelope(float age, float len) {
            if (age < 0.0F || age >= len) {
                return 0.0F;
            }
            return Mth.clamp(Math.min(age / 3.0F, (len - age) / 3.0F), 0.0F, 1.0F);
        }

        @Override
        public void setupAnim(State s) {
            super.setupAnim(s);
            boolean captain = s.kind == Pirate.CAPTAIN;
            boolean gunner = s.kind == Pirate.GUNNER;
            int look = Math.floorMod(s.look, 4);
            boolean dying = s.deathTime > 0.0F;
            // who it is: the pieces each one has
            boolean hook = !captain && !gunner && HOOK[look] && this.hook != null;
            boolean peg = !captain && PEG[look] && this.peg != null && this.shinR != null;
            show(this.hat, captain);
            show(this.bandanaFront, !captain);
            show(this.bandanaTail, !captain);
            show(this.patch, !captain && PATCH[look]);
            show(this.hook, hook);
            show(this.handL, !hook);
            show(this.parrot, captain && !dying);
            show(this.peg, peg || this.shinR == null);
            show(this.shinR, !peg);
            show(this.footR, !peg);
            show(this.cutlass, true);
            show(this.pistol, (captain || gunner) && !s.drinking);
            show(this.crab, false);
            show(this.stick, false);

            float t = s.ageInTicks / 20.0F;
            if (dying) {
                float len = this.length("death");
                this.play("death", Math.min((s.deathTime - 1.0F) / 20.0F, Math.max(0.0F, len - 0.001F)), 1.0F);
                return;
            }
            if (s.swimming && this.has("swim")) {
                this.play("swim", t, 1.0F);
            } else {
                float walk = Math.min(1.0F, s.walkAnimationSpeed * 2.2F);
                this.play("idle", t, 1.0F - walk);
                // the peg legs keep Tobia's limp; the others roll like sailors. A loop of walk_crew covers
                // 24 px of ground, one of Tobia's walk 18 px: so the feet stay planted
                String gait = peg || !this.has("walk_crew") ? "walk" : "walk_crew";
                float gaitLen = Math.max(0.1F, this.length(gait));
                this.play(gait, s.walkAnimationPos / ("walk".equals(gait) ? 4.5F : 6.0F) * gaitLen, walk);
            }
            float age = s.actionAge;
            int len = s.action > 0 && s.action < Pirate.ACTION_TICKS.length ? Pirate.ACTION_TICKS[s.action] : 0;
            float w = envelope(age, len);
            boolean open = false;
            // how much of the head's own look is left while an action moves the body (none of the clips
            // leaves room for the full look: the beard would go into the chest, the head into the parrot)
            float gaze = s.swimming ? 0.4F : 1.0F;
            switch (s.action) {
                // the slash is short: the clip plays whole, at full weight, wind-up included
                case Pirate.A_SLASH -> {
                    this.play("attack", age / 20.0F, age < len ? 1.0F : 0.0F);
                    gaze *= age < len ? 0.25F : 1.0F;
                }
                case Pirate.A_SHOOT -> {
                    this.play("shoot", age / 20.0F, w);
                    gaze *= 1.0F - 0.75F * w;
                }
                case Pirate.A_RELOAD -> {
                    this.play("reload", age / 20.0F, w);
                    gaze *= 1.0F - 0.75F * w;
                }
                case Pirate.A_TAUNT -> {
                    this.play("taunt", age / 20.0F, w);
                    open = w > 0.0F && Mth.sin(age * 0.9F) > 0.0F;
                    gaze *= 1.0F - 0.75F * w;
                }
                case Pirate.A_CHEER -> {
                    this.play(this.has("cheer") ? "cheer" : "taunt", age / 20.0F, w);
                    open = w > 0.0F;
                    gaze *= 1.0F - 0.75F * w;
                }
                case Pirate.A_SHOUT -> {
                    this.play("point", age / 20.0F * this.length("point") / 1.5F, w);
                    open = w > 0.0F && age > 4.0F && age < 24.0F;
                    gaze *= 1.0F - 0.75F * w;
                }
                case Pirate.A_DRINK -> this.drink(age, w);
                default -> {
                }
            }
            // the parrot flaps in bursts (all the time it looked busy): now and then, and whenever the
            // captain shouts, laughs, cheers or drinks (then it hops off his shoulder)
            float flap = 0.0F;
            if (captain && this.has("parrot_flap")) {
                float cycle = (s.ageInTicks + 37.0F * look) % 130.0F;
                flap = Math.max(envelope(cycle, 26.0F), s.action == Pirate.A_TAUNT || s.action == Pirate.A_CHEER
                        || s.action == Pirate.A_SHOUT || s.action == Pirate.A_DRINK ? w : 0.0F);
                this.play("parrot_flap", t, flap);
            }
            if (this.parrotHead != null && flap < 1.0F) {
                this.parrotHead.yRot += Mth.sin(s.ageInTicks * 0.13F) * 0.5F * (1.0F - flap);
            }
            if (this.jaw != null) {
                this.jaw.resetPose();
                if (open) {
                    this.jaw.xRot += 0.16F;
                    this.jaw.y += 0.6F;
                }
            }
            if (this.head != null) {
                // up 6 degrees, down 10, 25 to each side: further the beard goes into the chest and the head
                // into the sleeves and the parrot
                float yaw = Mth.clamp(s.yRot, -25.0F, 25.0F) * Mth.DEG_TO_RAD * gaze;
                float pitch = Mth.clamp(s.xRot, -6.0F, 10.0F) * Mth.DEG_TO_RAD * gaze;
                this.head.yRot += yaw;
                this.head.xRot += pitch;
                if (this.beard != null) {
                    this.beard.xRot -= 0.8F * pitch;
                }
            }
        }

        /** The bottle to the mouth with the left hand, the head thrown back, two long swigs. */
        private void drink(float age, float w) {
            if (w <= 0.0F) {
                return;
            }
            // numbers from a check of every half tick against the model: the fist stops short of the braided
            // beard, and the parrot hops up off the shoulder out of the arm's way
            float swig = 0.12F * Mth.sin(age * 0.35F);
            if (this.armL != null) {
                this.armL.xRot += (-1.5F + swig) * w;
                this.armL.zRot += -0.2F * w;
            }
            if (this.foreL != null) {
                this.foreL.xRot += -1.15F * w;
            }
            if (this.head != null) {
                this.head.xRot += (-0.5F + swig) * w;
            }
            if (this.parrot != null) {
                this.parrot.y -= 5.0F * w;
            }
        }
    }
}
