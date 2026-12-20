package com.disabilities.client.render;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;

/** How the accessories move: wheels spin with the distance travelled, crutches swing with the gait. */
final class Animations {
    private Animations() {
    }

    static AccessoryModel attach(String name, AccessoryModel model) {
        return switch (name) {
            case Accessories.WHEELCHAIR -> model.animate(Animations::wheelchair);
            case Accessories.CRUTCHES -> model.animate(Animations::crutches);
            case Accessories.CROSSED_EYES -> model.animate(Animations::crossedEyes);
            case Accessories.NIGHTCAP -> model.animate(Animations::nightcap);
            default -> model;
        };
    }

    private static void wheelchair(AccessoryModel model, AvatarRenderState state) {
        float spin = -state.walkAnimationPos * 0.55F;
        rotX(model.part("wheel_l"), spin);
        rotX(model.part("wheel_r"), spin);
        rotX(model.part("caster_l"), spin * 3.0F);
        rotX(model.part("caster_r"), spin * 3.0F);
    }

    private static void crutches(AccessoryModel model, AvatarRenderState state) {
        float swing = Poses.crutchSwing(state);
        ModelPart left = model.part("crutch_l");
        ModelPart right = model.part("crutch_r");
        if (left != null) {
            left.xRot = -swing - 0.08F;
            left.zRot = 0.07F;
        }
        if (right != null) {
            right.xRot = -swing - 0.08F;
            right.zRot = -0.07F;
        }
    }

    /**
     * Strabismus: both pupils turned towards the nose; one of them wanders off on its own now and
     * then, the other trembles a little.
     */
    private static void crossedEyes(AccessoryModel model, AvatarRenderState state) {
        float t = state.ageInTicks;
        ModelPart right = model.part("pupil_r");
        ModelPart left = model.part("pupil_l");
        if (right != null) {
            float wander = Mth.sin(t * 0.045F) * 0.5F + Mth.sin(t * 0.13F) * 0.25F;
            right.x += 0.85F - Math.max(0.0F, wander) * 1.1F;
            right.y += Mth.sin(t * 0.07F + 1.0F) * 0.45F;
        }
        if (left != null) {
            left.x += -0.85F + Mth.sin(t * 0.9F) * 0.06F;
            left.y += Mth.sin(t * 0.8F) * 0.05F;
        }
    }

    /** Sleepwalking: the tip of the nightcap swings with the steps, the pompom a little more. */
    private static void nightcap(AccessoryModel model, AvatarRenderState state) {
        float t = state.ageInTicks;
        float step = Mth.sin(state.walkAnimationPos * 0.6662F) * Math.min(1.0F, state.walkAnimationSpeed * 1.5F);
        float sway = Mth.sin(t * 0.08F) * 0.05F + step * 0.12F;
        String[] chain = {"cone1", "cone2", "cone3", "pom"};
        for (int i = 0; i < chain.length; i++) {
            ModelPart part = model.part(chain[i]);
            if (part != null) {
                part.zRot += sway * (0.5F + i * 0.35F);
                part.xRot += Mth.sin(t * 0.06F + i * 0.7F) * 0.04F * (i + 1);
            }
        }
    }

    private static void rotX(ModelPart part, float angle) {
        if (part != null) {
            part.xRot = angle;
        }
    }
}
