package com.elementi.client.hud;

import com.elementi.client.ClientGame;
import com.elementi.data.ModData;
import com.elementi.element.Element;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;

/** What an element does to one's own screen: the edges in his colour when his price hurts, the flash of a shock. */
public final class ScreenFx {
    private ScreenFx() {
    }

    private static final int FLASH = 9;
    private static final int PRICE = 26;

    private static long flashAt = Long.MIN_VALUE / 2;
    private static Element flash = Element.FULMINE;
    private static long priceAt = Long.MIN_VALUE / 2;
    private static Element price = Element.FUOCO;

    public static void reset() {
        flashAt = priceAt = Long.MIN_VALUE / 2;
    }

    private static long now() {
        Minecraft mc = Minecraft.getInstance();
        return mc.level == null ? 0L : mc.level.getGameTime();
    }

    public static void flash(Element e) {
        flash = e;
        flashAt = now();
    }

    public static void price(Element e) {
        price = e;
        priceAt = now();
    }

    static void draw(GuiGraphicsExtractor g, float partial) {
        long now = now();
        int w = g.guiWidth();
        int h = g.guiHeight();
        float f = now - flashAt + partial;
        if (f >= 0.0F && f < FLASH) {
            boolean on = ((int) (f * 1.4F) & 1) == 0;
            g.fill(0, 0, w, h, ARGB.color((int) ((on ? 110 : 40) * (1.0F - f / FLASH)), flash.colour));
        }
        float p = now - priceAt + partial;
        float k = p >= 0.0F && p < PRICE ? 1.0F - p / PRICE : 0.0F;
        Minecraft mc = Minecraft.getInstance();
        Element mine = ClientGame.mine();
        if (mine != null && mc.player != null) {
            // when the bar is nearly over the edges already say so
            int bar = ModData.gauge(mc.player).bar();
            boolean falls = mine == Element.FUOCO || mine == Element.ACQUA;
            if (bar >= 0 && (falls ? bar < 25 : mine == Element.PUZZA && bar > 85)) {
                float near = falls ? (25 - bar) / 25.0F : (bar - 85) / 15.0F;
                k = Math.max(k, near * (0.35F + 0.15F * Mth.sin((now + partial) * 0.35F)));
                if (p >= PRICE || p < 0.0F) {
                    price = mine;
                }
            }
        }
        if (k > 0.02F) {
            edges(g, w, h, price == Element.ACQUA ? 0xFF9A3C : price == Element.FUOCO ? 0xCFE8F5 : price.colour, k);
        }
    }

    /** A frame of colour that fades towards the middle. */
    private static void edges(GuiGraphicsExtractor g, int w, int h, int rgb, float k) {
        int steps = 14;
        int deep = Math.max(24, h / 5);
        for (int i = 0; i < steps; i++) {
            float t = 1.0F - (float) i / steps;
            int c = ARGB.color((int) (120 * k * t * t), rgb);
            int a = deep * i / steps;
            int b = deep * (i + 1) / steps;
            g.fill(a, a, w - a, b, c);
            g.fill(a, h - b, w - a, h - a, c);
            g.fill(a, b, b, h - b, c);
            g.fill(w - b, b, w - a, h - b, c);
        }
    }
}
