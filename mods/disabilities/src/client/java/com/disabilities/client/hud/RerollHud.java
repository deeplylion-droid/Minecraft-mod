package com.disabilities.client.hud;

import com.disabilities.Disabilities;
import com.disabilities.client.RerollClient;
import com.disabilities.client.compat.LetaleClient;
import com.disabilities.client.screen.ChooserScreen;
import com.disabilities.condition.Condition;
import com.disabilities.condition.Picks;
import com.disabilities.server.Reroll;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;

import java.util.List;

/**
 * The new conditions on screen (1.2.0, from Disabilità Mescolate): the small countdown under the
 * condition icons, the big one of the last ten seconds, and the cards: the old ones turn over, a
 * riffle, the new ones dealt and turned one by one (with who had them before), then they fly to the
 * corner where the icons are. Drawn also with the HUD hidden (F1): it is part of the show.
 */
public final class RerollHud {
    private RerollHud() {
    }

    private static final Identifier CARD_BACK = Disabilities.id("textures/gui/shuffle/card_back.png");
    private static final Identifier SWAP = Disabilities.id("textures/font/shuffle.png");

    /** A card is drawn in this frame (base units), then scaled to its size on screen. */
    private static final int BASE_W = 74;
    private static final int BASE_H = 100;
    private static final int GOLD = 0xFFFFD24A;

    // ------------------------------------------------------------------ the small countdown

    /** Under the icons in the corner: "⇄ 9:41". */
    public static void timer(GuiGraphicsExtractor g, int x, int y) {
        int mode = RerollClient.mode();
        if (mode != Reroll.MODE_RUNNING && mode != Reroll.MODE_PAUSED && mode != Reroll.MODE_CHOOSING && mode != Reroll.MODE_HELD) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        int left = RerollClient.left();
        int seconds = RerollClient.seconds(left);
        int color;
        if (mode != Reroll.MODE_RUNNING) {
            color = 0xFFA0A0A0;
        } else if (seconds <= 10) {
            color = (System.currentTimeMillis() / 250) % 2 == 0 ? 0xFFFF4040 : 0xFFFFA0A0;
        } else if (seconds <= 30) {
            color = 0xFFFF9A2A;
        } else if (seconds <= 60) {
            color = 0xFFFFE070;
        } else {
            color = 0xFFFFFFFF;
        }
        g.blit(RenderPipelines.GUI_TEXTURED, SWAP, x, y, 0, 0, 12, 12, 16, 16, 16, 16, ARGB.white(0.9F));
        Component text = Component.literal(Reroll.time(left));
        if (mode == Reroll.MODE_PAUSED) {
            text = text.copy().append(Component.literal(" ")).append(Component.translatable("disabilities.hud.reroll_paused"));
        } else if (mode == Reroll.MODE_CHOOSING) {
            text = text.copy().append(Component.literal(" ")).append(Component.translatable("disabilities.hud.reroll_waiting"));
        }
        g.pose().pushMatrix();
        g.pose().translate(x + 15, y + 2);
        g.text(mc.font, text, 0, 0, color);
        g.pose().popMatrix();
    }

    // ------------------------------------------------------------------ over everything

    public static void draw(GuiGraphicsExtractor g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return;
        }
        float partial = delta.getGameTimeDeltaPartialTick(false);
        if (RerollClient.revealing()) {
            reveal(g, mc, RerollClient.revealTime(partial));
        } else if (!com.disabilities.client.compat.LetaleClient.cinematic()) {
            // not over Minecraft Letale's death or waking up (its own titles are in the middle)
            countdown(g, mc, partial);
        }
    }

    /** The last ten seconds, big, near the top. */
    private static void countdown(GuiGraphicsExtractor g, Minecraft mc, float partial) {
        int left = RerollClient.left();
        if (RerollClient.mode() != Reroll.MODE_RUNNING || left <= 0 || left > 200) {
            return;
        }
        float exact = Math.max(0.0F, left - partial) / 20.0F;
        int seconds = Math.max(1, Mth.ceil(exact));
        // how far into this second: 0 just when the number appears
        float into = Mth.clamp(seconds - exact, 0.0F, 1.0F);
        float pop = 1.0F + 0.5F * Math.max(0.0F, 1.0F - into * 4.0F);
        int color = seconds <= 3 ? 0xFFFF3A3A : seconds <= 6 ? 0xFFFF9A2A : 0xFFFFFFFF;
        int w = g.guiWidth();
        int h = g.guiHeight();
        float y = h * 0.2F;
        g.pose().pushMatrix();
        g.pose().translate(w / 2.0F, y - 14);
        g.centeredText(mc.font, Component.translatable("disabilities.hud.reroll_in"), 0, 0, 0xFFE8E8E8);
        g.pose().popMatrix();
        float scale = (seconds <= 3 ? 5.0F : 4.0F) * pop;
        g.pose().pushMatrix();
        g.pose().translate(w / 2.0F, y);
        g.pose().scale(scale, scale);
        g.centeredText(mc.font, Component.literal(String.valueOf(seconds)), 0, 0, ARGB.color(0.95F, color));
        g.pose().popMatrix();
    }

    // ------------------------------------------------------------------ the shuffle

    private static void reveal(GuiGraphicsExtractor g, Minecraft mc, float t) {
        int w = g.guiWidth();
        int h = g.guiHeight();
        List<Condition> old = Picks.list(RerollClient.before());
        List<Condition> cards = Picks.list(RerollClient.after());
        int n = Math.max(1, cards.size());
        float gap = 10.0F;
        float cardH = Mth.clamp(h * 0.32F, 56.0F, 110.0F);
        float cardW = cardH * BASE_W / BASE_H;
        float most = (w * 0.9F - gap * (n - 1)) / n;
        if (cardW > most) {
            cardW = most;
            cardH = cardW * BASE_H / BASE_W;
        }
        float cx = w / 2.0F;
        float cy = h * 0.46F;

        // the screen darkens a little, with a flash at the start
        float dim = t < 8 ? t / 8.0F : t > RerollClient.leave() ? Math.max(0.0F, (RerollClient.end() - t) / (RerollClient.end() - RerollClient.leave())) : 1.0F;
        g.fill(0, 0, w, h, ARGB.color(0.4F * dim, 0xFF000000));
        if (t < 6) {
            g.fill(0, 0, w, h, ARGB.color((1.0F - t / 6.0F) * 0.4F, 0xFFFFFFFF));
        }
        title(g, mc, t, cx, cy - cardH / 2.0F - 30.0F, dim);

        if (t < RerollClient.RIFFLE) {
            // the old hand, fanned out, turns over
            int m = Math.max(1, old.size());
            for (int k = 0; k < old.size(); k++) {
                float off = k - (m - 1) / 2.0F;
                float flip = 1.0F - Mth.clamp(t / 9.0F, 0.0F, 1.0F);
                card(g, mc, old.get(k), "", cx + off * cardW * 0.5F, cy + Math.abs(off) * 4.0F, cardW, cardH, flip, off * 0.16F, 1.0F, false);
            }
            return;
        }
        if (t < RerollClient.DEAL) {
            // two riffles: the deck splits in two halves that come back together
            float rt = t - RerollClient.RIFFLE;
            for (int j = 0; j < 6; j++) {
                float p = ((rt - j * 0.7F) % 11.0F + 11.0F) % 11.0F / 11.0F;
                float side = j % 2 == 0 ? -1.0F : 1.0F;
                float x = cx + side * cardW * 0.62F * Mth.sin(p * Mth.PI);
                float y = cy - j * 1.5F - 6.0F * Mth.sin(p * Mth.PI);
                card(g, mc, null, "", x, y, cardW, cardH, 0.0F, side * 0.22F * Mth.sin(p * Mth.PI), 1.0F, false);
            }
            return;
        }
        // the deck stays in the middle while the cards are dealt
        float dealt = (t - RerollClient.DEAL) / RerollClient.DEAL_EVERY;
        if (dealt < n) {
            for (int j = 0; j < 3; j++) {
                card(g, mc, null, "", cx, cy - j * 1.5F + cardH * 0.08F, cardW * 0.9F, cardH * 0.9F, 0.0F, 0.0F, 1.0F, false);
            }
        }
        for (int k = 0; k < cards.size(); k++) {
            float start = RerollClient.DEAL + RerollClient.DEAL_EVERY * k;
            if (t < start) {
                continue;
            }
            float slotX = cx + (k - (n - 1) / 2.0F) * (cardW + gap);
            float travel = ease(Mth.clamp((t - start) / RerollClient.TRAVEL, 0.0F, 1.0F));
            float flip = Mth.clamp((t - start - RerollClient.TRAVEL) / RerollClient.FLIP, 0.0F, 1.0F);
            float x = Mth.lerp(travel, cx, slotX);
            float y = cy - Mth.sin(travel * Mth.PI) * cardH * 0.12F;
            float size = 1.0F;
            float alpha = 1.0F;
            if (t > RerollClient.leave()) {
                // off to the icons in the top left corner
                float fly = ease(Mth.clamp((t - RerollClient.leave() - k * 2.0F) / 12.0F, 0.0F, 1.0F));
                float tx = 4 + 6;
                float ty = LetaleClient.badgesTop() + 14 * k + 6;
                x = Mth.lerp(fly, x, tx);
                y = Mth.lerp(fly, y, ty);
                size = Mth.lerp(fly, 1.0F, 12.0F / cardW);
                alpha = 1.0F - fly * 0.6F;
            }
            boolean pop = flip >= 1.0F && t < start + RerollClient.TRAVEL + RerollClient.FLIP + 5;
            float bump = pop ? 1.0F + 0.08F * (1.0F - (t - start - RerollClient.TRAVEL - RerollClient.FLIP) / 5.0F) : 1.0F;
            card(g, mc, cards.get(k), RerollClient.from(k), x, y, cardW * size * bump, cardH * size * bump, flip, 0.0F, alpha,
                    t <= RerollClient.leave() && RerollClient.revealRound() > 0);
        }
    }

    private static float ease(float x) {
        return 1.0F - (1.0F - x) * (1.0F - x) * (1.0F - x);
    }

    private static void title(GuiGraphicsExtractor g, Minecraft mc, float t, float cx, float y, float alpha) {
        float grow = Mth.clamp(t / 5.0F, 0.0F, 1.0F);
        float wobble = t < 14 ? 1.0F + 0.18F * Mth.sin(t * 1.4F) * (1.0F - t / 14.0F) : 1.0F;
        float scale = 2.6F * (0.3F + 0.7F * grow) * wobble;
        int a = (int) (255 * Mth.clamp(alpha, 0.0F, 1.0F));
        if (a < 8) {
            return;
        }
        g.pose().pushMatrix();
        g.pose().translate(cx, y);
        g.pose().scale(scale, scale);
        boolean first = RerollClient.revealRound() == 0;
        g.centeredText(mc.font, Component.translatable(first ? "disabilities.hud.dealt_title" : "disabilities.hud.reroll_title"), 0, -4,
                ARGB.color(a, GOLD));
        g.pose().popMatrix();
        g.pose().pushMatrix();
        g.pose().translate(cx, y + 16);
        Component sub = !first ? Component.translatable("disabilities.hud.reroll_round", RerollClient.revealRound())
                : RerollClient.period() > 0 ? Component.translatable("disabilities.hud.dealt_sub", RerollClient.periodText())
                : Component.translatable("disabilities.hud.dealt_sub_forever");
        g.centeredText(mc.font, sub, 0, 0,
                ARGB.color((int) (a * 0.8F), 0xFFE0E0E0));
        g.pose().popMatrix();
    }

    /**
     * One card centred on (x, y). {@code flip}: 0 = the back, 1 = the face (in between it turns on its
     * vertical axis). {@code c} null = only the back.
     */
    private static void card(GuiGraphicsExtractor g, Minecraft mc, Condition c, String from, float x, float y, float w, float h,
                             float flip, float rotation, float alpha, boolean label) {
        float turn = Mth.cos(flip * Mth.PI);
        float sx = Math.abs(turn);
        if (sx < 0.04F) {
            return;
        }
        boolean face = c != null && flip > 0.5F;
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        if (rotation != 0.0F) {
            g.pose().rotate(rotation);
        }
        g.pose().scale(w / BASE_W * sx, h / BASE_H);
        int hw = BASE_W / 2;
        int hh = BASE_H / 2;
        if (!face) {
            g.fill(-hw + 2, -hh + 3, hw + 2, hh + 3, ARGB.color(alpha * 0.4F, 0xFF000000));
            g.blit(RenderPipelines.GUI_TEXTURED, CARD_BACK, -hw, -hh, 0, 0, BASE_W, BASE_H, 28, 38, 28, 38, ARGB.white(alpha));
        } else {
            int color = 0xFF000000 | c.color;
            g.fill(-hw + 2, -hh + 3, hw + 2, hh + 3, ARGB.color(alpha * 0.4F, 0xFF000000));
            g.fill(-hw, -hh, hw, hh, ARGB.color(alpha * 0.94F, ARGB.scaleRGB(color, 0.22F)));
            g.fill(-hw + 3, -hh + 3, hw - 3, -hh + 50, ARGB.color(alpha * 0.9F, ARGB.scaleRGB(color, 0.38F)));
            g.outline(-hw, -hh, BASE_W, BASE_H, ARGB.color(alpha, color));
            g.outline(-hw + 1, -hh + 1, BASE_W - 2, BASE_H - 2, ARGB.color(alpha, color));
            g.blit(RenderPipelines.GUI_TEXTURED, ChooserScreen.icon(c), -20, -hh + 6, 0, 0, 40, 40, 16, 16, 16, 16, ARGB.white(alpha));
            Font font = mc.font;
            Component name = Component.translatable("disabilities.condition." + c.id() + ".short");
            float s = Math.min(1.0F, (BASE_W - 8.0F) / Math.max(1, font.width(name)));
            g.pose().pushMatrix();
            g.pose().translate(0, 6);
            g.pose().scale(s, s);
            g.centeredText(font, name, 0, 0, ARGB.color(alpha, 0xFFFFFFFF));
            g.pose().popMatrix();
            if (label) {
                Component who = from.isEmpty() ? Component.translatable("disabilities.hud.reroll_new")
                        : Component.translatable("disabilities.hud.reroll_from", from);
                float ws = Math.min(0.75F, (BASE_W - 8.0F) / Math.max(1, font.width(who)));
                g.pose().pushMatrix();
                g.pose().translate(0, 24);
                g.pose().scale(ws, ws);
                g.centeredText(font, who, 0, 0, ARGB.color(alpha, from.isEmpty() ? GOLD : 0xFFC8C8C8));
                g.pose().popMatrix();
                // the swap sign at the bottom
                g.blit(RenderPipelines.GUI_TEXTURED, SWAP, -6, hh - 16, 0, 0, 12, 12, 16, 16, 16, 16, ARGB.white(alpha * 0.8F));
            }
        }
        g.pose().popMatrix();
    }
}
