package com.elementi.client.hud;

import com.elementi.ModSounds;
import com.elementi.client.ClientGame;
import com.elementi.client.ElementiClient;
import com.elementi.client.Sounds;
import com.elementi.data.Gauge;
import com.elementi.data.ModData;
import com.elementi.element.Element;
import com.elementi.element.Power;
import com.elementi.rule.Rules;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;

/** Bottom right (the chat is on the left): what I am, my two powers with their recharge, and the bar of my price when it matters. */
public final class ElementHud {
    private ElementHud() {
    }

    private static final int SOCKET = 44;
    private static final int SMALL = 28;
    private static final float WIDE = SOCKET + 2 * (SMALL + 4);

    private static Element last;
    private static long shakeAt = Long.MIN_VALUE / 2;
    private static boolean shakeSecond;
    /** Were the powers recharging a moment ago (to tell when they are back)? */
    private static final boolean[] WAITING = new boolean[2];
    private static final long[] BACK = {Long.MIN_VALUE / 2, Long.MIN_VALUE / 2};

    public static void reset() {
        last = null;
        shakeAt = Long.MIN_VALUE / 2;
        BACK[0] = BACK[1] = Long.MIN_VALUE / 2;
        WAITING[0] = WAITING[1] = false;
    }

    /** The key was pressed too early: the icon says no. */
    public static void notYet(boolean second) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null) {
            shakeAt = mc.level.getGameTime();
            shakeSecond = second;
        }
    }

    /** 1 = just used, 0 = ready. */
    private static float left(Gauge g, boolean second, double now) {
        double left = g.ready(second) - now;
        return left <= 0.0 || left > g.total(second) ? 0.0F : (float) (left / g.total(second));
    }

    static void tick() {
        Minecraft mc = Minecraft.getInstance();
        Element e = ClientGame.mine();
        if (e != last) {
            last = e;
            WAITING[0] = WAITING[1] = false;
        }
        if (e == null || mc.player == null) {
            return;
        }
        Gauge g = ModData.gauge(mc.player);
        long now = mc.level.getGameTime();
        for (int i = 0; i < 2; i++) {
            boolean waiting = left(g, i == 1, now) > 0.0F;
            if (WAITING[i] && !waiting && g.total(i == 1) >= 40) {
                BACK[i] = now;
                Sounds.ui(ModSounds.READY, i == 1 ? 1.15F : 1.0F, 0.35F);
            }
            WAITING[i] = waiting;
        }
    }

    static void draw(GuiGraphicsExtractor g, float partial) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer me = mc.player;
        Element e = ClientGame.mine();
        if (e == null || me == null || me.isSpectator()) {
            return;
        }
        Font font = mc.font;
        long time = mc.level.getGameTime();
        float now = time + partial;
        Gauge gauge = ModData.gauge(me);
        boolean paused = ClientGame.paused();
        // in the corner, smaller if the hotbar needs the room
        float scale = Math.min(1.0F, (g.guiWidth() / 2.0F - 105.0F) / WIDE);
        g.pose().pushMatrix();
        g.pose().translate(g.guiWidth() - 4.0F, g.guiHeight() - 4.0F);
        g.pose().scale(scale, scale);
        int x = -SOCKET;
        int y = -SOCKET;
        int white = paused ? 0xFF808080 : 0xFFFFFFFF;

        // the big one: the element, and the recharge of the first power that comes down over it
        Art.sheet(g, x, y, 0, 0, SOCKET, SOCKET, white);
        Art.sheet(g, x, y, 80, 0, SOCKET, SOCKET, 0xFF000000 | (paused ? 0x606060 : e.colour));
        g.pose().pushMatrix();
        float beat = pulse(now - BACK[0]);
        g.pose().translate(x + SOCKET / 2.0F, y + SOCKET / 2.0F);
        g.pose().scale(1.0F + 0.18F * beat, 1.0F + 0.18F * beat);
        Art.draw(g, Art.symbol(e), -16.0F, -16.0F, 32, 32, 1.0F, white);
        g.pose().popMatrix();
        power(g, font, Power.of(e, false), x - 2 * (SMALL + 4), y, gauge, now);
        power(g, font, Power.of(e, true), x - SMALL - 4, y, gauge, now);
        Text.centered(g, font, e.title(), x - SMALL - 6.0F, y + SMALL + 5.0F, 1.0F, 0xFFFFFFFF);

        int bar = gauge.bar();
        if (bar >= 0 && Rules.pays(me, e)) {
            int by = y - 11;
            int bx = -80;
            boolean falls = e == Element.FUOCO || e == Element.ACQUA;
            boolean bad = falls ? bar < 25 : bar > 85;
            boolean blink = bad && ((int) (now / 4.0F) & 1) == 0;
            Art.sheet(g, bx, by, 0, 46, 80, 8, white);
            int w = Math.round(78 * bar / 100.0F);
            int c = blink ? 0xFFFFFF : e.colour;
            g.fill(bx + 1, by + 2, bx + 1 + w, by + 6, 0xFF000000 | c);
            g.fill(bx + 1, by + 2, bx + 1 + w, by + 3, ARGB.color(110, 0xFFFFFF));
            Art.draw(g, Art.price(e), bx - 18.0F, by - 4.0F, 16, 16, 1.0F, blink ? 0xFFFFA0A0 : white);
        }
        g.pose().popMatrix();
    }

    private static float pulse(float age) {
        return age < 0.0F || age > 10.0F ? 0.0F : Mth.sin(age / 10.0F * Mth.PI);
    }

    private static void power(GuiGraphicsExtractor g, Font font, Power p, int x, int y, Gauge gauge, float now) {
        boolean second = p.second();
        boolean on = ClientGame.on(p);
        float left = on ? left(gauge, second, now) : 1.0F;
        float shake = shakeSecond == second && now - shakeAt < 7.0F ? Mth.sin((now - shakeAt) * 3.2F) * 2.0F * (1.0F - (now - shakeAt) / 7.0F) : 0.0F;
        float beat = pulse(now - BACK[second ? 1 : 0]);
        g.pose().pushMatrix();
        g.pose().translate(x + SMALL / 2.0F + shake, y + SMALL / 2.0F);
        g.pose().scale(1.0F + 0.16F * beat, 1.0F + 0.16F * beat);
        g.pose().translate(-SMALL / 2.0F, -SMALL / 2.0F);
        boolean dim = left > 0.0F || ClientGame.paused();
        Art.sheet(g, 0, 0, 48, 0, SMALL, SMALL, dim ? 0xFFB0B0B0 : 0xFFFFFFFF);
        Art.draw(g, Art.power(p), 2.0F, 2.0F, 24, 24, 1.0F, dim ? 0xFF6E6E78 : 0xFFFFFFFF);
        if (left > 0.0F && on) {
            int h = Math.round(24 * left);
            g.fill(2, 2, 26, 2 + h, 0xA0000000);
            g.fill(2, 2 + h, 26, 3 + h, 0xFF000000 | p.element.colour);
            float seconds = left * gauge.total(second) / 20.0F;
            if (seconds >= 0.95F) {
                Text.centered(g, font, Component.literal(String.valueOf((int) Math.ceil(seconds))), 14.0F, 10.0F, 1.0F, 0xFFFFFFFF);
            }
        } else if (!on) {
            Art.draw(g, Art.LOCK, 6.0F, 6.0F, 16, 16, 1.0F, 0xFFFFFFFF);
        }
        // the key, on the lower edge
        Component k = Component.literal(second ? "⇧" + bound() : bound());
        float s = Math.min(0.85F, 24.0F / Math.max(1, font.width(k)));
        float w = font.width(k) * s;
        g.fill(Math.round(26 - w - 2), 18, 27, 27, 0xC8101014);
        Text.left(g, font, k, 26.0F - w, 19.0F, s, dim ? 0xFF9A9AA2 : 0xFFFFFFFF);
        g.pose().popMatrix();
    }

    private static String bound() {
        return ElementiClient.POWER.getTranslatedKeyMessage().getString().toUpperCase(java.util.Locale.ROOT);
    }
}
