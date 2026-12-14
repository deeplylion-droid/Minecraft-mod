package com.tsunami.client.fx;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;

/** The ground shaking under the titans, the wave's impact, the bosses' slams (scaled by the screen effects option). */
public final class Shake {
    private Shake() {
    }

    /** Degrees of shake for a strength of 1. */
    public static final float DEGREES = 2.6F;

    private static float strength;
    private static long at;
    private static int length = 1;

    public static void start(float amount, int ticks) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        if (amount >= strength * left(mc, 0.0F)) {
            strength = amount;
            length = Math.max(1, ticks);
            at = mc.level.getGameTime();
        }
    }

    private static float left(Minecraft mc, float partial) {
        if (mc.level == null || strength <= 0.0F) {
            return 0.0F;
        }
        float t = (mc.level.getGameTime() - at + partial) / length;
        return t >= 1.0F ? 0.0F : (1.0F - t) * (1.0F - t);
    }

    /** Where vanilla tilts the view when you get hurt. */
    public static void apply(PoseStack poseStack) {
        Minecraft mc = Minecraft.getInstance();
        float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        float k = left(mc, partial);
        if (k <= 0.0F) {
            return;
        }
        float amount = strength * DEGREES * k * mc.options.screenEffectScale().get().floatValue();
        float t = (mc.level.getGameTime() - at + partial) * 2.2F;
        poseStack.rotateDegrees(Axis.ZP, amount * (Mth.sin(t * 2.1F) + 0.5F * Mth.sin(t * 5.3F + 1.0F)));
        poseStack.rotateDegrees(Axis.XP, amount * 0.6F * (Mth.sin(t * 2.9F + 2.0F) + 0.4F * Mth.sin(t * 6.1F)));
    }
}
