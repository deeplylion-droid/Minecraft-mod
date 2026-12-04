package com.naufraghi.client.tobia;

import com.naufraghi.Naufraghi;
import com.naufraghi.client.render.BbModel;
import com.naufraghi.entity.Tobia;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;

/**
 * Old Tobia: the Blockbench model plays its own animations (idle, the limping walk, sitting, sleeping,
 * the jig) and one for the upper body on top (talking, waving, pointing, throwing, the angry stick).
 */
public class TobiaRenderer extends MobRenderer<Tobia, TobiaRenderer.State, TobiaRenderer.Model> {
    private static final Identifier TEXTURE = Naufraghi.id("textures/entity/tobia.png");
    private static final String[] OVERLAYS = {"", "talk", "wave", "point", "throw", "angry", "nod", "sad"};

    public static class State extends LivingEntityRenderState {
        public float sit;
        public float sleep;
        public float cheer;
        public int overlay;
        public float overlayAge;
        public int prevOverlay;
        public float prevOverlayAge;
        public float blend;
    }

    public TobiaRenderer(EntityRendererProvider.Context context) {
        super(context, new Model(BbModel.load(context.getResourceManager(), Naufraghi.id("geometry/tobia.bbmodel"))), 0.4F);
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
    public void extractRenderState(Tobia e, State s, float partial) {
        super.extractRenderState(e, s, partial);
        s.sit = Mth.lerp(partial, e.sitO, e.sit);
        s.sleep = Mth.lerp(partial, e.sleepO, e.sleep);
        s.cheer = Mth.lerp(partial, e.cheerO, e.cheer);
        s.overlay = e.shownOverlay;
        s.overlayAge = e.overlayAge(partial);
        s.prevOverlay = e.prevOverlay;
        s.prevOverlayAge = e.prevOverlayAge;
        s.blend = Mth.clamp((e.tickCount + partial - e.overlaySwitch) / 4.0F, 0.0F, 1.0F);
    }

    public static final class Model extends EntityModel<State> {
        private final BbModel bb;
        private final @Nullable ModelPart head;
        private final @Nullable ModelPart beard;

        Model(BbModel bb) {
            super(bb.root, RenderTypes::entityCutout);
            this.bb = bb;
            this.head = bb.find("head");
            this.beard = bb.find("beard_1");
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

        /** A gesture of the upper body: sitting, its seated twin (the arms rest somewhere else). */
        private void gesture(int overlay, float age, float weight, boolean seated) {
            if (overlay <= 0 || overlay >= OVERLAYS.length) {
                return;
            }
            String name = OVERLAYS[overlay];
            if (seated && this.bb.animations.containsKey(name + "_sit")) {
                name += "_sit";
            }
            this.play(name, age / 20.0F, weight);
        }

        @Override
        public void setupAnim(State s) {
            super.setupAnim(s);
            float t = s.ageInTicks / 20.0F;
            float standing = (1.0F - s.sit) * (1.0F - s.cheer);
            float walk = Math.min(1.0F, s.walkAnimationSpeed * 2.4F) * standing;
            this.play("idle", t, standing * (1.0F - walk) + s.sit * (1.0F - s.sleep) * 0.35F);
            // one turn of the limp is 1.125 blocks of ground
            float walkLen = Math.max(0.1F, this.length("walk"));
            this.play("walk", s.walkAnimationPos / 4.5F * walkLen, walk);
            // sitting down is the clip itself, as far as he has got; asleep is a pose of its own
            this.play("sit", s.sit * this.length("sit"), s.sit > 0.0F ? (1.0F - s.sleep) * (1.0F - s.cheer) : 0.0F);
            this.play("sleep", t, s.sleep * (1.0F - s.cheer));
            this.play("cheer", t, s.cheer);
            boolean seated = s.sit > 0.5F;
            float awake = 1.0F - s.sleep;
            this.gesture(s.overlay, s.overlayAge, s.blend * awake, seated);
            if (s.blend < 1.0F) {
                this.gesture(s.prevOverlay, s.prevOverlayAge, (1.0F - s.blend) * awake, seated);
            }
            if (this.head != null) {
                // no further than the beard and the sleeves allow, less when he sits
                float yaw = Mth.clamp(s.yRot, -40.0F, 40.0F) * Mth.DEG_TO_RAD * awake * (1.0F - 0.6F * s.sit);
                float pitch = Mth.clamp(s.xRot, -15.0F, 15.0F) * Mth.DEG_TO_RAD * awake * (1.0F - 0.35F * s.sit);
                this.head.yRot += yaw;
                this.head.xRot += pitch;
                if (this.beard != null) {
                    // the beard hangs back
                    this.beard.yRot -= 0.6F * yaw;
                    this.beard.xRot -= 0.8F * pitch;
                }
            }
        }
    }
}
