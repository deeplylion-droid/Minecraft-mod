package com.letale.client.fx;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;

/** The screen shakes: blasts, the nuke's wind, a cave-in, a lightning bolt close by, the death. */
public final class Shake {
    private Shake() {
    }

    private static float power;
    private static float time;

    public static void kick(float strength) {
        power = Math.max(power, strength);
    }

    public static void tick() {
        power *= 0.88F;
        if (power < 0.01F) {
            power = 0.0F;
        }
        time += 1.0F;
    }

    public static void reset() {
        power = 0.0F;
    }

    /** From GameRenderer.bobHurt: moves and rolls the view (scaled by the player's "screen effects" option). */
    public static void apply(PoseStack poseStack, float partial) {
        if (power <= 0.0F) {
            return;
        }
        float s = power * Minecraft.getInstance().options.screenEffectScale().get().floatValue();
        if (s <= 0.0F) {
            return;
        }
        float t = time + partial;
        poseStack.translate(Mth.sin(t * 3.1F) * 0.05F * s, Mth.cos(t * 2.7F) * 0.05F * s, 0.0F);
        poseStack.rotateDegrees(Axis.ZP, Mth.sin(t * 2.3F) * 1.8F * s);
    }
}
