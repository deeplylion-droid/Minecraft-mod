package com.prigioni.client.hud;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.Mth;

/** Flashes over the whole screen: red when you are hit (baton, shots, lasers), white for the mug shot's flash and the bomb. */
public final class ScreenFx {
    private ScreenFx() {
    }

    private static float red;
    private static float white;
    /** The bomb's flash fades slower. */
    private static float whiteFade = 0.85F;

    public static void hurt(float strength) {
        red = Math.min(1.0F, red + Math.max(0.2F, strength) * 0.6F);
    }

    public static void flash(float strength, float fade) {
        if (strength > white) {
            white = Math.min(1.0F, strength);
            whiteFade = fade;
        }
    }

    public static void tick() {
        red *= 0.82F;
        white *= whiteFade;
        if (red < 0.01F) {
            red = 0.0F;
        }
        if (white < 0.01F) {
            white = 0.0F;
        }
    }

    public static void reset() {
        red = 0.0F;
        white = 0.0F;
    }

    public static void render(GuiGraphicsExtractor g, DeltaTracker delta) {
        if (red <= 0.0F && white <= 0.0F) {
            return;
        }
        float scale = Minecraft.getInstance().options.screenEffectScale().get().floatValue();
        int w = g.guiWidth();
        int h = g.guiHeight();
        if (red > 0.0F) {
            // a red vignette: the edges first
            int a = (int) (Mth.clamp(red * Math.max(0.35F, scale), 0.0F, 1.0F) * 150);
            int band = Math.max(8, h / 5);
            for (int i = 0; i < 6; i++) {
                int ai = a * (6 - i) / 6;
                int col = (ai << 24) | 0xB00000;
                int o = band * i / 6;
                g.fill(0, o, w, o + band / 6 + 1, col);
                g.fill(0, h - o - band / 6 - 1, w, h - o, col);
                g.fill(o, 0, o + band / 6 + 1, h, col);
                g.fill(w - o - band / 6 - 1, 0, w - o, h, col);
            }
        }
        if (white > 0.0F) {
            int a = (int) (Mth.clamp(white, 0.0F, 1.0F) * 255 * Math.max(0.5F, scale));
            g.fill(0, 0, w, h, (Math.min(255, a) << 24) | 0xFFFFF4);
        }
    }
}
