package com.vincoli.client.hud;

import com.vincoli.client.ClientGame;
import com.vincoli.vincolo.Vincolo;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;

/** What a constraint does to one's own screen: the dark of the blindfold, the red edge when a friend's damage gets here. */
public final class ScreenFx {
    private ScreenFx() {
    }

    private static final int SHARED = 14;

    private static float dark;
    private static float darkBefore;
    private static long sharedAt = Long.MIN_VALUE / 2;

    public static void reset() {
        dark = darkBefore = 0.0F;
        sharedAt = Long.MIN_VALUE / 2;
    }

    private static long now() {
        Minecraft mc = Minecraft.getInstance();
        return mc.level == null ? 0L : mc.level.getGameTime();
    }

    public static void shared() {
        sharedAt = now();
    }

    static void tick() {
        darkBefore = dark;
        dark = Mth.clamp(dark + (ClientGame.on(Vincolo.CIECO) ? 0.12F : -0.15F), 0.0F, 1.0F);
    }

    /** Under the whole HUD (hotbar, hearts and chat are still there): the blindfold comes down. */
    public static void under(GuiGraphicsExtractor g, float partial) {
        float k = Mth.lerp(partial, darkBefore, dark);
        if (k <= 0.0F) {
            return;
        }
        int w = g.guiWidth();
        int h = g.guiHeight();
        // from the top and from the bottom, like two folds of cloth
        int half = Math.round((h / 2.0F + 1.0F) * k * (2.0F - k));
        g.fill(0, 0, w, half, 0xFF000000);
        g.fill(0, h - half, w, h, 0xFF000000);
    }

    static void draw(GuiGraphicsExtractor g, float partial) {
        float p = now() - sharedAt + partial;
        if (p >= 0.0F && p < SHARED) {
            edges(g, g.guiWidth(), g.guiHeight(), 0xF04A68, 1.0F - p / SHARED);
        }
    }

    /** A frame of colour that fades towards the middle. */
    private static void edges(GuiGraphicsExtractor g, int w, int h, int rgb, float k) {
        int steps = 14;
        int deep = Math.max(24, h / 5);
        for (int i = 0; i < steps; i++) {
            float t = 1.0F - (float) i / steps;
            int c = ARGB.color((int) (130 * k * t * t), rgb);
            int a = deep * i / steps;
            int b = deep * (i + 1) / steps;
            g.fill(a, a, w - a, b, c);
            g.fill(a, h - b, w - a, h - a, c);
            g.fill(a, b, b, h - b, c);
            g.fill(w - b, b, w - a, h - b, c);
        }
    }
}
