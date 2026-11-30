package com.naufraghi.client.fx;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.naufraghi.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;

/** Shaking view (shark tugging at the raft, a bite) and the red water of a bite. */
public final class ScreenFx {
    private ScreenFx() {
    }

    private static float shake;
    private static long shakeAt;
    private static int shakeLength = 1;
    private static long biteAt = -1000;

    public static void shake(float amount, int ticks) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        if (amount > shake * left(mc, 0.0F)) {
            shake = amount;
            shakeLength = ticks;
            shakeAt = mc.level.getGameTime();
        }
    }

    public static void bitten() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        biteAt = mc.level.getGameTime();
        shake(5.0F, 18);
    }

    public static void tension() {
        Minecraft mc = Minecraft.getInstance();
        mc.getSoundManager().play(SimpleSoundInstance.forUI(ModSounds.SHARK_TENSION, 1.0F, 0.9F));
    }

    private static float left(Minecraft mc, float partial) {
        if (mc.level == null || shake <= 0.0F) {
            return 0.0F;
        }
        float t = (mc.level.getGameTime() - shakeAt + partial) / shakeLength;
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
        float amount = shake * k * mc.options.screenEffectScale().get().floatValue();
        float t = (mc.level.getGameTime() - shakeAt + partial) * 2.4F;
        poseStack.rotateDegrees(Axis.ZP, amount * (Mth.sin(t * 2.1F) + 0.5F * Mth.sin(t * 5.3F + 1.0F)));
        poseStack.rotateDegrees(Axis.XP, amount * 0.5F * (Mth.sin(t * 2.9F + 2.0F) + 0.4F * Mth.sin(t * 6.1F)));
    }

    /** Red water clouding the screen after a bite. */
    public static void draw(GuiGraphicsExtractor g) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        float age = mc.level.getGameTime() - biteAt + partial;
        if (age < 0 || age > 50) {
            return;
        }
        float a = age < 3 ? age / 3.0F : 1.0F - (age - 3) / 47.0F;
        int w = g.guiWidth();
        int h = g.guiHeight();
        g.fill(0, 0, w, h, ARGB.color((int) (110 * a), 120, 8, 12));
        // darker at the edges
        int edge = (int) (h * 0.22F);
        for (int i = 0; i < edge; i += 2) {
            int al = (int) (90 * a * (1.0F - (float) i / edge));
            g.fill(0, i, w, i + 2, ARGB.color(al, 60, 0, 4));
            g.fill(0, h - i - 2, w, h - i, ARGB.color(al, 60, 0, 4));
            g.fill(i, 0, i + 2, h, ARGB.color(al, 60, 0, 4));
            g.fill(w - i - 2, 0, w - i, h, ARGB.color(al, 60, 0, 4));
        }
    }
}
