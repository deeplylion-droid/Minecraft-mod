package com.ascensore.client.fx;

import com.ascensore.client.lift.ClientLift;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;

/** The view that shakes: blows on the doors, the lift that starts, and a little all the time while it goes (scaled by the screen effects option). */
public final class Shake {
    private Shake() {
    }

    private static float strength;
    private static long at;
    private static int length = 1;

    public static void start(float amount, int ticks) {
        long now = ClientLift.now();
        if (amount >= strength * left(now, 0.0F)) {
            strength = amount;
            length = Math.max(1, ticks);
            at = now;
        }
    }

    private static float left(long now, float partial) {
        float t = (now - at + partial) / length;
        return strength <= 0.0F || t >= 1.0F || t < 0.0F ? 0.0F : (1.0F - t) * (1.0F - t);
    }

    /** Where vanilla tilts the view when you get hurt. */
    public static void apply(PoseStack pose) {
        if (!ClientLift.here()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        float partial = ClientLift.partial();
        long now = ClientLift.now();
        float scale = mc.options.screenEffectScale().get().floatValue();
        float t = (now % 24000L + partial) * 2.2F;
        float amount = strength * 2.4F * left(now, partial);
        if (Scare.showing()) {
            amount = Math.max(amount, Scare.shake());
            t = Scare.time() * 44.0F;
        }
        // the cables are old
        amount += 0.045F * ClientLift.speed(partial);
        amount *= scale;
        if (amount <= 0.0F) {
            return;
        }
        pose.rotateDegrees(Axis.ZP, amount * (Mth.sin(t * 2.1F) + 0.5F * Mth.sin(t * 5.3F + 1.0F)));
        pose.rotateDegrees(Axis.XP, amount * 0.6F * (Mth.sin(t * 2.9F + 2.0F) + 0.4F * Mth.sin(t * 6.1F)));
    }
}
