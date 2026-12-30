package com.chiride.client.hud;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;

/** Flashes on the edges of the screen: red when somebody laughs, more for who did; the card of the referee. */
public final class ScreenFx {
    private ScreenFx() {
    }

    private static final int LAUGH = 18;
    private static final int CARD = 46;

    private static long laughAt = Long.MIN_VALUE / 2;
    private static boolean mine;
    private static long cardAt = Long.MIN_VALUE / 2;
    private static boolean red;

    public static void reset() {
        laughAt = cardAt = Long.MIN_VALUE / 2;
    }

    private static long now() {
        Minecraft mc = Minecraft.getInstance();
        return mc.level == null ? 0L : mc.level.getGameTime();
    }

    static void laugh(boolean me) {
        laughAt = now();
        mine = me;
    }

    static void card(boolean isRed) {
        cardAt = now();
        red = isRed;
    }

    static void tick() {
    }

    static void draw(GuiGraphicsExtractor g, float partial) {
        int w = g.guiWidth();
        int h = g.guiHeight();
        float now = now() + partial;
        float p = now - laughAt;
        if (p >= 0.0F && p < LAUGH) {
            float k = 1.0F - p / LAUGH;
            if (mine && p < 4.0F) {
                g.fill(0, 0, w, h, ARGB.color((int) (150 * (1.0F - p / 4.0F)), 0xFFFFFF));
            }
            edges(g, w, h, 0xFF2010, k * (mine ? 1.0F : 0.5F), Math.max(20, h / (mine ? 4 : 7)));
        }
        float c = now - cardAt;
        if (c >= 0.0F && c < CARD) {
            // the referee takes it out of his pocket
            float up = Mth.clamp(c / 5.0F, 0.0F, 1.0F);
            float out = Mth.clamp((CARD - c) / 6.0F, 0.0F, 1.0F);
            float y = h * 0.66F + (1.0F - up * out) * h * 0.5F;
            g.pose().pushMatrix();
            g.pose().translate(w / 2.0F, y);
            g.pose().rotate(0.12F + 0.03F * Mth.sin(c * 0.5F));
            g.fill(-16, -24, 16, 24, red ? 0xFFE02418 : 0xFFFFE020);
            g.fill(-16, -24, -12, 24, red ? 0xFFFF6A58 : 0xFFFFF4A0);
            g.outline(-16, -24, 32, 48, red ? 0xFF600804 : 0xFF806800);
            g.pose().popMatrix();
        }
    }

    /** A frame of colour that fades towards the middle. */
    private static void edges(GuiGraphicsExtractor g, int w, int h, int rgb, float k, int deep) {
        if (k <= 0.01F) {
            return;
        }
        int steps = 14;
        for (int i = 0; i < steps; i++) {
            float t = 1.0F - (float) i / steps;
            int c = ARGB.color((int) (150 * Math.min(1.0F, k) * t * t), rgb);
            int a = deep * i / steps;
            int b = deep * (i + 1) / steps;
            g.fill(a, a, w - a, b, c);
            g.fill(a, h - b, w - a, h - a, c);
            g.fill(a, b, b, h - b, c);
            g.fill(w - b, b, w - a, h - b, c);
        }
    }
}
