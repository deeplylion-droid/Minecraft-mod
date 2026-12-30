package com.canta.client.hud;

import com.canta.game.Show;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;

/** The opening: a red velvet curtain with the name of the singer on it, and at the crash of the cymbals it goes up. */
public final class Curtain {
    private Curtain() {
    }

    private static final int UP = 22;

    private static int age = -1;
    private static String singer = "";
    private static boolean me;

    public static void reset() {
        age = -1;
    }

    public static void start(String name, boolean isMe) {
        age = 0;
        singer = name;
        me = isMe;
    }

    static boolean on() {
        return age >= 0;
    }

    static void tick() {
        if (age >= 0 && ++age > Show.CURTAIN + 90) {
            age = -1;
        }
    }

    static void draw(GuiGraphicsExtractor g, float partial) {
        if (age < 0) {
            return;
        }
        int w = g.guiWidth();
        int h = g.guiHeight();
        float t = age + partial;
        // it falls in a moment, waits for the drums, and goes up
        float down = Mth.clamp(t / 5.0F, 0.0F, 1.0F);
        float up = Mth.clamp((t - Show.CURTAIN) / UP, 0.0F, 1.0F);
        float shut = down * down * (1.0F - up * up * (3.0F - 2.0F * up));
        if (shut > 0.0F) {
            cloth(g, w, h, shut, t);
        }
        Font font = Minecraft.getInstance().font;
        float mid = w / 2.0F;
        if (up <= 0.0F) {
            float k = Mth.clamp((t - 3.0F) / 4.0F, 0.0F, 1.0F);
            Component who = Component.literal(singer.toUpperCase());
            float s = Text.fit(font, who, w * 0.7F, 4.0F);
            // the spot of light behind the name
            for (int i = 0; i < 10; i++) {
                float r = (1.0F - i / 10.0F) * Math.min(w * 0.42F, h * 0.75F) * k;
                disc(g, mid, h * 0.45F, r, r * 0.55F, ARGB.color((int) (15 * k), 0xFFE9A8));
            }
            Text.centered(g, font, Component.translatable("canta.sipario.sopra"), mid, h * 0.45F - 9.0F * s / 2.0F - 16.0F, 1.4F, ARGB.color((int) (255 * k), 0xFFE9A8));
            Text.centered(g, font, who, mid, h * 0.45F - 4.5F * s, s, ARGB.color((int) (255 * k), 0xFFFFFF));
            Component under = Component.translatable(me ? "canta.sipario.sotto.io" : "canta.sipario.sotto", singer);
            Text.centered(g, font, under, mid, h * 0.45F + 4.5F * s + 9.0F, Text.fit(font, under, w - 30.0F, 1.3F), ARGB.color((int) (255 * k), 0xFFC8D0));
        } else {
            float o = t - Show.CURTAIN;
            float k = Math.min(Mth.clamp(o / 4.0F, 0.0F, 1.0F), Mth.clamp((78.0F - o) / 12.0F, 0.0F, 1.0F));
            if (k > 0.02F) {
                float pop = 1.0F + 0.6F * Mth.clamp(1.0F - o / 6.0F, 0.0F, 1.0F);
                Component go = Component.translatable("canta.sipario.via");
                Text.centered(g, font, go, mid, h * 0.30F, Text.fit(font, go, w - 30.0F, 2.6F) * pop, ARGB.color((int) (255 * k), 0xFFE060));
                Component rule = Component.translatable(me ? "canta.sipario.regola.io" : "canta.sipario.regola", singer);
                Text.centered(g, font, rule, mid, h * 0.30F + 32.0F, Text.fit(font, rule, w - 24.0F, 1.2F), ARGB.color((int) (255 * k), 0xFFFFFF));
            }
        }
    }

    private static void disc(GuiGraphicsExtractor g, float x, float y, float rx, float ry, int colour) {
        int n = 24;
        for (int i = 0; i < n; i++) {
            float v = (i + 0.5F) / n * 2.0F - 1.0F;
            float half = rx * Mth.sqrt(1.0F - v * v);
            g.fill(Math.round(x - half), Math.round(y - ry + i * 2.0F * ry / n), Math.round(x + half), Math.round(y - ry + (i + 1) * 2.0F * ry / n), colour);
        }
    }

    /** Folds of velvet, lighter where they come forward, gathered as the curtain goes up; a golden fringe along the bottom. */
    private static void cloth(GuiGraphicsExtractor g, int w, int h, float shut, float t) {
        int strips = Math.max(48, w / 6);
        float fold = 0.62F;
        for (int i = 0; i < strips; i++) {
            int x0 = w * i / strips;
            int x1 = w * (i + 1) / strips;
            float a = i * fold;
            float wave = Mth.sin(a) * 0.6F + Mth.sin(a * 0.37F + 1.3F) * 0.4F;
            float sway = Mth.sin(t * 0.35F + i * 0.21F) * 3.0F * shut * (1.0F - shut * 0.7F);
            int bottom = Math.round((h + 14) * shut + wave * 4.0F + sway * 3.0F) - 6;
            if (bottom <= 0) {
                continue;
            }
            float light = 0.62F + 0.38F * wave;
            int top = ARGB.color(255, (int) (120 * light + 24), (int) (12 * light + 4), (int) (20 * light + 6));
            int low = ARGB.color(255, (int) (168 * light + 30), (int) (18 * light + 6), (int) (28 * light + 8));
            g.fillGradient(x0, 0, x1, bottom, top, low);
            int gold = ARGB.color(255, (int) (190 * light + 60), (int) (140 * light + 40), (int) (30 * light + 14));
            g.fill(x0, bottom - 5, x1, bottom - 3, gold);
            g.fill(x0, bottom, x1, bottom + (i % 2 == 0 ? 8 : 6), gold);
        }
    }
}
