package com.poliziotti.client.fx;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;

/** The screen shakes: hit by the taser, by the shock baton, by a crook's punch. */
public final class Shake {
    private Shake() {
    }

    private static float strength;

    public static void add(float s) {
        strength = Math.min(2.0F, strength + s);
    }

    public static void tick() {
        strength *= 0.86F;
        if (strength < 0.01F) {
            strength = 0.0F;
        }
    }

    /** Called from GameRenderer.bobHurt (after vanilla's own bobbing). */
    public static void apply(PoseStack poseStack) {
        if (strength <= 0.0F) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        float scale = mc.options.screenEffectScale().get().floatValue();
        if (scale <= 0.0F) {
            return;
        }
        float t = (mc.level != null ? mc.level.getGameTime() : 0L) + partial;
        float k = strength * scale;
        poseStack.rotate(Axis.ZP.rotationDegrees(Mth.sin(t * 2.9F) * 2.6F * k));
        poseStack.rotate(Axis.XP.rotationDegrees(Mth.sin(t * 3.7F + 1.3F) * 1.6F * k));
        poseStack.translate(Mth.sin(t * 4.1F) * 0.02F * k, Mth.cos(t * 3.3F) * 0.02F * k, 0.0F);
    }

    public static void reset() {
        strength = 0.0F;
    }
}
