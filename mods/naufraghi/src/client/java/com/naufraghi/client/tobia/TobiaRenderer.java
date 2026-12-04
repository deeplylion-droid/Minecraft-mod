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

        Model(BbModel bb) {
            super(bb.root, RenderTypes::entityCutout);
            this.bb = bb;
            this.head = bb.find("head");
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
            float t = s.ageInTicks / 20.0F;
            float standing = (1.0F - s.sit) * (1.0F - s.cheer);
            float walk = Math.min(1.0F, s.walkAnimationSpeed * 2.4F) * standing;
            this.play("idle", t, standing * (1.0F - walk) + s.sit * (1.0F - s.sleep) * 0.35F);
            // one turn of the walk for every two steps of the vanilla limb swing
            float walkLen = Math.max(0.1F, this.length("walk"));
            this.play("walk", s.walkAnimationPos * 0.6662F / Mth.TWO_PI * walkLen, walk);
            this.play("sit", this.length("sit"), s.sit * (1.0F - s.sleep) * (1.0F - s.cheer));
            this.play("sleep", t, s.sleep * (1.0F - s.cheer));
            this.play("cheer", t, s.cheer);
            if (s.overlay > 0 && s.overlay < OVERLAYS.length) {
                this.play(OVERLAYS[s.overlay], s.overlayAge / 20.0F, s.blend);
            }
            if (s.prevOverlay > 0 && s.prevOverlay < OVERLAYS.length && s.blend < 1.0F) {
                this.play(OVERLAYS[s.prevOverlay], s.prevOverlayAge / 20.0F, 1.0F - s.blend);
            }
            if (this.head != null) {
                float look = 1.0F - s.sleep;
                this.head.yRot += s.yRot * Mth.DEG_TO_RAD * look;
                this.head.xRot += s.xRot * Mth.DEG_TO_RAD * look;
            }
        }
    }
}
