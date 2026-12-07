package com.natale.client.fx;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;

/** The screen shakes: a spanking, a HO HO HO close by, the nutcracker's low blow, the boss's bombs. */
public final class Shake {
    private Shake() {
    }

    private static float strength;
    private static long startedAt;
    private static int length = 1;

    /** {@code amount} 0..1 (1 = a hard knock). */
    public static void start(float amount) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || amount <= 0.0F) {
            return;
        }
        float a = Math.min(amount, 1.5F) * 3.2F;
        if (a > strength * remaining(mc, 0.0F)) {
            strength = a;
            length = 8 + Math.round(amount * 14.0F);
            startedAt = mc.level.getGameTime();
        }
    }

    public static void reset() {
        strength = 0.0F;
    }

    private static float remaining(Minecraft mc, float partial) {
        if (mc.level == null || strength <= 0.0F) {
            return 0.0F;
        }
        float t = (mc.level.getGameTime() - startedAt + partial) / length;
        return t >= 1.0F || t < 0.0F ? 0.0F : (1.0F - t) * (1.0F - t);
    }

    /** GameRenderer.bobHurt, TAIL: where vanilla tilts the view when you get hurt. */
    public static void apply(PoseStack poseStack) {
        Minecraft mc = Minecraft.getInstance();
        float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        float left = remaining(mc, partial);
        if (left <= 0.0F) {
            return;
        }
        float amount = strength * left * mc.options.screenEffectScale().get().floatValue();
        float t = (mc.level.getGameTime() - startedAt + partial) * 2.4F;
        poseStack.rotateDegrees(Axis.ZP, amount * (Mth.sin(t * 2.3F) + 0.5F * Mth.sin(t * 5.1F + 1.0F)));
        poseStack.rotateDegrees(Axis.XP, amount * 0.6F * (Mth.sin(t * 3.1F + 2.0F) + 0.4F * Mth.sin(t * 6.3F)));
    }
}
