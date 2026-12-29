package com.disabilities.client.hud;

import com.disabilities.Disabilities;
import com.disabilities.client.AllClient;
import com.disabilities.client.Dyslexia;
import com.disabilities.client.Me;
import com.disabilities.client.compat.LetaleClient;
import com.disabilities.client.screen.ChooserScreen;
import com.disabilities.condition.AllHand;
import com.disabilities.condition.Condition;
import com.disabilities.condition.ModData;
import com.disabilities.condition.Picks;
import com.disabilities.net.AllNet;
import com.disabilities.server.Reroll;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.player.PlayerSkin;

import java.util.List;
import java.util.UUID;

/**
 * "Every disability at once" (1.3.0) on screen: always the list of what is at work, down the right side, with those
 * that rest and the time to the next turn; the rain of icons at the start; who changes turn; who got rid of what; the
 * panel when the dragon is dead. Drawn also with the HUD hidden (F1): it is what the video is about.
 */
public final class AllHud {
    private AllHud() {
    }

    private static final int GOLD = 0xFFFFD24A;
    private static final Identifier SWAP = Disabilities.id("textures/font/shuffle.png");

    // ------------------------------------------------------------------ helpers

    private static void icon(GuiGraphicsExtractor g, Condition c, float x, float y, float size, float alpha) {
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(size / 16.0F, size / 16.0F);
        g.blit(RenderPipelines.GUI_TEXTURED, ChooserScreen.icon(c), 0, 0, 0, 0, 16, 16, 16, 16, 16, 16, ARGB.white(Mth.clamp(alpha, 0.0F, 1.0F)));
        g.pose().popMatrix();
    }

    private static int fade(int color, float alpha) {
        return ARGB.color((int) (255 * Mth.clamp(alpha, 0.0F, 1.0F)), color);
    }

    /** {@code align}: 0 = x is the left edge, 0.5 the middle, 1 the right edge. */
    private static void text(GuiGraphicsExtractor g, Font font, Component text, float x, float y, float scale, int color, float align) {
        if (ARGB.alpha(color) < 8) {
            return;
        }
        text = Dyslexia.plain(text);
        g.pose().pushMatrix();
        g.pose().translate(x - font.width(text) * scale * align, y);
        g.pose().scale(scale, scale);
        g.text(font, text, 0, 0, color);
        g.pose().popMatrix();
    }

    private static void face(GuiGraphicsExtractor g, UUID id, int x, int y, int size, float alpha) {
        ClientPacketListener connection = Minecraft.getInstance().getConnection();
        PlayerInfo info = connection == null ? null : connection.getPlayerInfo(id);
        PlayerSkin skin = info != null ? info.getSkin() : DefaultPlayerSkin.get(id);
        PlayerFaceExtractor.extractRenderState(g, skin, x, y, size, fade(0xFFFFFF, alpha));
    }

    private static float ease(float x) {
        x = Mth.clamp(x, 0.0F, 1.0F);
        return 1.0F - (1.0F - x) * (1.0F - x) * (1.0F - x);
    }

    private static Component name(Condition c) {
        return Component.translatable("disabilities.condition." + c.id() + ".short");
    }

    // ------------------------------------------------------------------ the list

    /** Under the icons of the potion effects (vanilla draws them in the same corner). */
    private static int top(LocalPlayer me) {
        boolean good = false;
        boolean bad = false;
        for (MobEffectInstance e : me.getActiveEffects()) {
            if (e.showIcon()) {
                if (e.getEffect().value().isBeneficial()) {
                    good = true;
                } else {
                    bad = true;
                }
            }
        }
        return bad ? 54 : good ? 28 : 4;
    }

    /** Everything that is at work, one under the other; true if it was drawn (the ordinary icons stay away). */
    public static boolean list(GuiGraphicsExtractor g) {
        LocalPlayer me = Me.player();
        if (me == null || !AllClient.on()) {
            return false;
        }
        if (AllClient.raining()) {
            return true;
        }
        Minecraft mc = Minecraft.getInstance();
        Font font = mc.font;
        AllHand hand = ModData.hand(me);
        long active = ModData.picks(me).mask();
        List<Condition> rows = Picks.list(active);
        List<Condition> resting = Picks.list(hand.paused(active));
        int right = g.guiWidth() - 4;
        int y = top(me);
        int perRow = 8;
        int restRows = (resting.size() + perRow - 1) / perRow;
        float room = g.guiHeight() - y - 14 - (resting.isEmpty() ? 0 : 9 + restRows * 8) - 26;
        float step = Mth.clamp(room / Math.max(1, rows.size()), 5.5F, 10.0F);
        float size = step - 0.5F;
        float scale = size / 9.0F * 0.78F;
        float wide = 0.0F;
        for (Condition c : rows) {
            wide = Math.max(wide, font.width(name(c)) * scale);
        }
        wide = Math.max(wide + size + 3.0F, 62.0F);
        float h = 12 + rows.size() * step + (resting.isEmpty() ? 0 : 10 + restRows * 8) + 2;
        g.fill((int) (right - wide - 3), y - 2, right + 2, (int) (y + h), 0x66000000);
        text(g, font, Component.translatable("disabilities.all.count", hand.left()), right, y, 0.8F, GOLD, 1.0F);
        float ry = y + 11;
        for (Condition c : rows) {
            icon(g, c, right - size, ry, size, 1.0F);
            text(g, font, name(c), right - size - 2.0F, ry + (size - 8.0F * scale) / 2.0F, scale, 0xFF000000 | c.color, 1.0F);
            ry += step;
        }
        if (!resting.isEmpty()) {
            ry += 2;
            Component when = AllClient.paused() ? Component.translatable("disabilities.all.resting_paused")
                    : Component.translatable("disabilities.all.resting", Reroll.time(AllClient.left()));
            boolean soon = !AllClient.paused() && AllClient.left() <= 200;
            text(g, font, when, right, ry, 0.6F, soon && AllClient.left() % 20 < 10 ? 0xFFFF9A2A : 0xFFB8B8B8, 1.0F);
            ry += 7;
            int i = 0;
            for (Condition c : resting) {
                icon(g, c, right - 7 - i % perRow * 7.6F, ry + i / perRow * 8.0F, 7.0F, 0.5F);
                i++;
            }
        }
        return true;
    }

    // ------------------------------------------------------------------ over everything

    public static void draw(GuiGraphicsExtractor g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || LetaleClient.cinematic()) {
            return;
        }
        float partial = delta.getGameTimeDeltaPartialTick(false);
        float s = AllClient.startTime(partial);
        if (s >= 0.0F) {
            rain(g, mc.font, s);
            return;
        }
        float t = AllClient.turnTime(partial);
        if (t >= 0.0F) {
            turn(g, mc.font, t);
        }
        news(g, mc.font, partial);
        float go = AllClient.goneTime(partial);
        if (go >= 0.0F && AllClient.gone() != null) {
            gone(g, mc.font, go);
        }
        float e = AllClient.endTime(partial);
        if (e >= 0.0F) {
            end(g, mc.font, e);
        }
    }

    /** The start: every icon flies in from the edges and piles up in the middle, then they all go to the list. */
    private static void rain(GuiGraphicsExtractor g, Font font, float t) {
        int w = g.guiWidth();
        int h = g.guiHeight();
        List<Condition> icons = AllClient.startIcons();
        int n = icons.size();
        float landed = AllClient.landed();
        float out = ease((t - landed - AllClient.STAY) / AllClient.LEAVE);
        float in = Mth.clamp(t / 6.0F, 0.0F, 1.0F);
        g.fill(0, 0, w, h, fade(0x000000, 0.62F * in * (1.0F - out)));
        int cols = 11;
        float cell = Math.min(Math.min(34.0F, (w - 40.0F) / cols), h * 0.125F);
        int rows = (n + cols - 1) / cols;
        float cx = w / 2.0F;
        float cy = h * 0.54F;
        int count = 0;
        for (int i = 0; i < n; i++) {
            float start = i * AllClient.EVERY;
            float k = (t - start) / AllClient.FLY;
            if (k < 0.0F) {
                continue;
            }
            if (k >= 1.0F) {
                count++;
            }
            float e = ease(k);
            int row = i / cols;
            int inRow = Math.min(cols, n - row * cols);
            float tx = cx + (i % cols - (inRow - 1) / 2.0F) * cell;
            float ty = cy + (row - (rows - 1) / 2.0F) * cell;
            double a = i * 2.39996;
            float sx = cx + (float) Math.cos(a) * w * 0.75F;
            float sy = cy + (float) Math.sin(a) * h * 0.9F;
            float x = Mth.lerp(e, sx, tx);
            float y = Mth.lerp(e, sy, ty);
            float size = Mth.lerp(e, cell * 3.2F, cell * 0.86F);
            if (k >= 1.0F) {
                size *= 1.0F + 0.35F * Math.max(0.0F, 1.0F - (t - start - AllClient.FLY) / 4.0F);
            }
            if (out > 0.0F) {
                x = Mth.lerp(out, x, w - 12.0F);
                y = Mth.lerp(out, y, 20.0F + i * 6.0F);
                size = Mth.lerp(out, size, 8.0F);
            }
            icon(g, icons.get(i), x - size / 2.0F, y - size / 2.0F, size, 1.0F - out * 0.5F);
        }
        float alpha = in * (1.0F - out);
        boolean all = t >= landed;
        float slam = all ? 1.0F + 0.5F * Math.max(0.0F, 1.0F - (t - landed) / 5.0F) : 1.0F;
        float y = cy - rows * cell / 2.0F;
        text(g, font, Component.literal(String.valueOf(count)), cx, y - 40.0F * slam, 3.6F * slam, fade(all ? 0xFF5050 : 0xFFFFFF, alpha), 0.5F);
        if (all) {
            text(g, font, Component.translatable("disabilities.all.title"), cx, cy + rows * cell / 2.0F + 6.0F, 2.0F * slam, fade(GOLD, alpha), 0.5F);
            text(g, font, Component.translatable("disabilities.all.subtitle"), cx, cy + rows * cell / 2.0F + 27.0F, 1.0F, fade(0xE0E0E0, alpha), 0.5F);
        }
    }

    /** Out with these, in with those. */
    private static void turn(GuiGraphicsExtractor g, Font font, float t) {
        List<Condition> out = Picks.list(AllClient.turnOut());
        List<Condition> in = Picks.list(AllClient.turnIn());
        float k = Math.min(ease(t / 7.0F), Mth.clamp((AllClient.TURN_TICKS - t) / 8.0F, 0.0F, 1.0F));
        // as big as fits between the guide and the list
        float size = Mth.clamp((g.guiWidth() / 2.0F - 96.0F) / Math.max(1, Math.max(out.size(), in.size())) - 1.0F, 9.0F, 18.0F);
        float cx = g.guiWidth() / 2.0F;
        float y = g.guiHeight() * 0.2F - (1.0F - k) * 12.0F;
        float half = Math.max(out.size(), in.size()) * (size + 1.0F) + 16.0F;
        g.fill((int) (cx - half - 4), (int) (y - 3), (int) (cx + half + 4), (int) (y + size + 13), fade(0x000000, 0.5F * k));
        float ox = cx - 14.0F;
        float gone = ease((t - 6.0F) / 10.0F);
        for (int i = 0; i < out.size(); i++) {
            icon(g, out.get(i), ox - (i + 1) * (size + 1.0F) - gone * 5.0F, y, size, k * (1.0F - 0.65F * gone));
        }
        for (int i = 0; i < in.size(); i++) {
            float pop = ease((t - 8.0F - i * 2.0F) / 8.0F);
            float s = size * (0.4F + 0.6F * pop);
            icon(g, in.get(i), cx + 14.0F + i * (size + 1.0F) + (size - s) / 2.0F, y + (size - s) / 2.0F, s, k * pop);
        }
        g.pose().pushMatrix();
        g.pose().translate(cx, y + size / 2.0F);
        g.pose().rotate(ease((t - 4.0F) / 12.0F) * Mth.PI);
        g.blit(RenderPipelines.GUI_TEXTURED, SWAP, -8, -8, 0, 0, 16, 16, 16, 16, 16, 16, ARGB.white(k));
        g.pose().popMatrix();
        text(g, font, Component.translatable("disabilities.all.turn"), cx, y + size + 3.0F, 0.8F, fade(0xE8E8E8, k), 0.5F);
    }

    /** What the others have just got rid of, on the left under the guide. */
    private static void news(GuiGraphicsExtractor g, Font font, float partial) {
        float y = LetaleClient.LOADED ? LetaleClient.GUIDE_BOTTOM : 48.0F;
        for (AllClient.News n : AllClient.news()) {
            float t = AllClient.age(n.at(), partial);
            float k = Math.min(ease(t / 8.0F), Mth.clamp((AllClient.NEWS_TICKS - t) / 10.0F, 0.0F, 1.0F));
            if (k <= 0.02F) {
                continue;
            }
            boolean healed = n.condition() == null;
            Component line = healed ? Component.translatable("disabilities.all.healed", n.name())
                    : Component.translatable("disabilities.all.news", n.name(), name(n.condition()));
            float wide = 22 + (healed ? 0 : 17) + font.width(line) * 0.8F + 26;
            float x = 4.0F - (1.0F - k) * wide;
            g.pose().pushMatrix();
            g.pose().translate(x, y);
            g.fill(0, 0, (int) wide, 20, fade(0x101014, 0.78F * k));
            g.fill(0, 0, 2, 20, fade(healed ? 0xFFD24A : 0x60D860, k));
            face(g, n.who(), 5, 3, 14, k);
            float tx = 23.0F;
            if (!healed) {
                icon(g, n.condition(), tx, 3.0F, 14.0F, k * (t > 14.0F ? 0.45F : 1.0F));
                float cross = ease((t - 8.0F) / 6.0F);
                cross(g, tx, 3.0F, 14.0F, cross, k);
                tx += 17.0F;
            }
            text(g, font, line, tx, 7.0F, 0.8F, fade(healed ? GOLD : 0xFFFFFF, k), 0.0F);
            if (!healed) {
                text(g, font, Component.literal("\u00d7" + n.left()), wide - 4.0F, 7.0F, 0.8F, fade(GOLD, k), 1.0F);
            }
            g.pose().popMatrix();
            y += 22.0F * k;
        }
    }

    /** A red cross that is drawn stroke by stroke ({@code k} 0-1). */
    public static void cross(GuiGraphicsExtractor g, float x, float y, float size, float k, float alpha) {
        for (int stroke = 0; stroke < 2; stroke++) {
            float part = Mth.clamp(k * 2.0F - stroke, 0.0F, 1.0F);
            if (part <= 0.0F) {
                continue;
            }
            g.pose().pushMatrix();
            g.pose().translate(x + size / 2.0F, y + size / 2.0F);
            g.pose().rotate((stroke == 0 ? 1.0F : -1.0F) * Mth.PI / 4.0F);
            g.pose().scale(size / 32.0F, size / 32.0F);
            int from = -20;
            int to = (int) (from + 40 * part);
            g.fill(from, -3, to, 3, fade(0x5A0000, alpha));
            g.fill(from + 1, -2, Math.max(from + 1, to - 1), 2, fade(0xF03030, alpha));
            g.pose().popMatrix();
        }
    }

    /** Your own: it breaks in two and falls. */
    private static void gone(GuiGraphicsExtractor g, Font font, float t) {
        Condition c = AllClient.gone();
        float w = g.guiWidth();
        float h = g.guiHeight();
        float size = 56.0F;
        float cx = w / 2.0F;
        float cy = h * 0.4F;
        float alpha = Math.min(Mth.clamp(t / 3.0F, 0.0F, 1.0F), Mth.clamp((AllClient.GONE_TICKS - t) / 10.0F, 0.0F, 1.0F));
        float fall = Math.max(0.0F, t - 12.0F);
        for (int half = 0; half < 2; half++) {
            float side = half == 0 ? -1.0F : 1.0F;
            g.pose().pushMatrix();
            g.pose().translate(cx + side * (fall * 1.1F), cy + fall * fall * 0.11F - fall * 0.9F);
            g.pose().rotate(side * fall * 0.035F);
            g.pose().scale(size / 16.0F, size / 16.0F);
            g.blit(RenderPipelines.GUI_TEXTURED, ChooserScreen.icon(c), half == 0 ? -8 : 0, -8, half == 0 ? 0 : 8, 0, 8, 16, 8, 16, 16, 16, ARGB.white(alpha));
            g.pose().popMatrix();
        }
        if (t < 14.0F) {
            cross(g, cx - size / 2.0F, cy - size / 2.0F, size, ease((t - 3.0F) / 8.0F), alpha);
        }
        text(g, font, Component.translatable("disabilities.all.gone", name(c)), cx, h * 0.62F, 1.8F, fade(0x7CFF7C, alpha), 0.5F);
        LocalPlayer me = Me.player();
        if (me != null) {
            int left = ModData.hand(me).left();
            text(g, font, left == 0 ? Component.translatable("disabilities.all.none_left") : Component.translatable(left == 1 ? "disabilities.all.left.one"
                    : "disabilities.all.left", left), cx, h * 0.62F + 20.0F, 1.0F, fade(0xE0E0E0, alpha), 0.5F);
        }
    }

    /** The dragon is dead: in what shape everybody got there. */
    private static void end(GuiGraphicsExtractor g, Font font, float t) {
        AllNet.End end = AllClient.end();
        int n = end.rows().size();
        float k = Math.min(ease(t / 10.0F), Mth.clamp((AllClient.END_TICKS - t) / 16.0F, 0.0F, 1.0F));
        int w = 250;
        int h = 48 + n * 21;
        float scale = Math.min(1.0F, Math.min((g.guiHeight() - 12.0F) / h, (g.guiWidth() - 12.0F) / w));
        g.pose().pushMatrix();
        g.pose().translate(g.guiWidth() / 2.0F - w * scale / 2.0F, g.guiHeight() / 2.0F - h * scale / 2.0F + (1.0F - k) * 24.0F);
        g.pose().scale(scale, scale);
        g.fill(0, 0, w, h, fade(0x15151A, 0.92F * k));
        g.outline(0, 0, w, h, fade(0x8A8A94, k));
        text(g, font, Component.translatable("disabilities.all.end", time(end.time())), w / 2.0F, 8.0F, 1.4F, fade(GOLD, k), 0.5F);
        text(g, font, Component.translatable("disabilities.all.end_sub"), w / 2.0F, 24.0F, 0.8F, fade(0xB8B8B8, k), 0.5F);
        int y = 38;
        for (int i = 0; i < n; i++) {
            AllNet.Row r = end.rows().get(i);
            float a = k * Mth.clamp((t - 12.0F - i * 8.0F) / 6.0F, 0.0F, 1.0F);
            g.fill(6, y, w - 6, y + 18, fade(0xFFFFFF, 0.08F * a));
            face(g, r.id(), 9, y + 2, 14, a);
            text(g, font, Component.literal(r.name()), 28.0F, y + 5.0F, 1.0F, fade(0xFFFFFF, a), 0.0F);
            Component left = r.left() == 0 ? Component.translatable("disabilities.all.end_none")
                    : Component.translatable(r.left() == 1 ? "disabilities.all.end_left.one" : "disabilities.all.end_left", r.left());
            text(g, font, left, w - 64.0F, y + 5.0F, 0.9F, fade(GOLD, a), 1.0F);
            text(g, font, Component.translatable(r.deaths() == 1 ? "disabilities.all.end_deaths.one" : "disabilities.all.end_deaths", r.deaths()),
                    w - 10.0F, y + 5.0F, 0.9F, fade(0xFF9080, a), 1.0F);
            y += 21;
        }
        g.pose().popMatrix();
    }

    private static String time(long ticks) {
        long s = ticks / 20;
        return s >= 3600 ? String.format("%d:%02d:%02d", s / 3600, s / 60 % 60, s % 60) : String.format("%d:%02d", s / 60, s % 60);
    }
}
