package com.canta.client.hud;

import com.canta.client.ClientShow;
import com.canta.net.Net;
import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;

/** The light round the edges of the screen, the flash of the bolt on who moved, the tomatoes on the singer. */
public final class ScreenFx {
    private ScreenFx() {
    }

    private static final int HURT = 16;
    private static final int TOMATO = 130;

    private static long changedAt = Long.MIN_VALUE / 2;
    private static boolean green;
    private static long hurtAt = Long.MIN_VALUE / 2;
    private static long tomatoAt = Long.MIN_VALUE / 2;
    private static final float[][] SPLATS = new float[3][3];
    /** How much of the frame there is: it comes and goes when the show starts, stops or pauses. */
    private static float frame;
    private static float frameBefore;

    public static void reset() {
        changedAt = hurtAt = tomatoAt = Long.MIN_VALUE / 2;
        frame = frameBefore = 0.0F;
    }

    private static long now() {
        Minecraft mc = Minecraft.getInstance();
        return mc.level == null ? 0L : mc.level.getGameTime();
    }

    public static void light(boolean on) {
        green = on;
        changedAt = now();
    }

    public static void hurt() {
        hurtAt = now();
    }

    /** Three tomatoes, one after the other. */
    public static void tomato() {
        tomatoAt = now();
        Random r = new Random();
        for (int i = 0; i < SPLATS.length; i++) {
            SPLATS[i] = new float[]{0.2F + 0.3F * i + r.nextFloat() * 0.12F, 0.2F + r.nextFloat() * 0.45F, 0.8F + r.nextFloat() * 0.5F};
        }
    }

    static void tick() {
        frameBefore = frame;
        frame = Mth.clamp(frame + (ClientShow.counts() ? 0.1F : -0.1F), 0.0F, 1.0F);
        if (now() - tomatoAt > TOMATO) {
            tomatoAt = Long.MIN_VALUE / 2;
        }
    }

    static void draw(GuiGraphicsExtractor g, float partial) {
        int w = g.guiWidth();
        int h = g.guiHeight();
        float now = now() + partial;
        float k = Mth.lerp(partial, frameBefore, frame);
        if (k > 0.0F) {
            boolean red = !ClientShow.green();
            float flash = Mth.clamp(1.0F - (now - changedAt) / 12.0F, 0.0F, 1.0F);
            float breath = red ? 0.5F + 0.5F * Mth.sin(now * 0.22F) : 0.0F;
            int rgb = red ? 0xFF2A20 : 0x3CF060;
            edges(g, w, h, rgb, k * (flash * 0.9F + (red ? 0.34F + 0.16F * breath : 0.0F)), Math.max(18, h / 7));
            line(g, w, h, ARGB.color((int) (235 * k), rgb));
        }
        float p = now - hurtAt;
        if (p >= 0.0F && p < HURT) {
            // the white of the bolt, then red
            if (p < 4.0F) {
                g.fill(0, 0, w, h, ARGB.color((int) (170 * (1.0F - p / 4.0F)), 0xFFFFFF));
            }
            edges(g, w, h, 0xFF1008, 1.0F - p / HURT, Math.max(24, h / 4));
        }
        float t = now - tomatoAt;
        if (t >= 0.0F && t < TOMATO) {
            for (int i = 0; i < SPLATS.length; i++) {
                float a = t - i * 5.0F;
                if (a < 0.0F) {
                    continue;
                }
                float[] s = SPLATS[i];
                float grow = Mth.clamp(a / 2.0F, 0.2F, 1.0F);
                float size = h * 0.42F * s[2] * grow;
                float alpha = Mth.clamp((TOMATO - t) / 30.0F, 0.0F, 1.0F);
                // it slides down slowly
                float slide = Math.max(0.0F, a - 12.0F) * 0.22F;
                Art.draw(g, Art.TOMATO, w * s[0] - size / 2.0F, h * s[1] - size / 2.0F + slide, 128, 128, size / 128.0F, ARGB.white(alpha));
            }
        }
    }

    private static void line(GuiGraphicsExtractor g, int w, int h, int c) {
        g.fill(0, 0, w, 2, c);
        g.fill(0, h - 2, w, h, c);
        g.fill(0, 2, 2, h - 2, c);
        g.fill(w - 2, 2, w, h - 2, c);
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

    /** For the bar of whoever is blocked. */
    static boolean frozen() {
        return ClientShow.flag(Net.BLOCK) && ClientShow.red();
    }
}
