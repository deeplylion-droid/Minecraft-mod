package com.soldi.client.hud;

import com.soldi.ModSounds;
import com.soldi.Soldi;
import com.soldi.client.ClientMatch;
import com.soldi.client.Faces;
import com.soldi.client.Sounds;
import com.soldi.economy.Reason;
import com.soldi.net.Net;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;

/**
 * Top right, always there while you play: the wallet with what you have (the number rolls), the next tax and the
 * running event, and under them the receipt that prints a line for everything you pay or earn.
 */
public final class WalletHud {
    private WalletHud() {
    }

    private static final Identifier WALLET = Soldi.id("textures/gui/hud/portafoglio.png");
    private static final Identifier RECEIPT = Soldi.id("textures/gui/hud/scontrino.png");
    private static final Identifier TAXED = Soldi.id("textures/gui/timbro_tassa.png");
    private static final int W = 112;
    private static final int H = 36;
    /** The dark window of the wallet where the balance goes. */
    private static final int BOX_X = 34;
    private static final int BOX_W = 73;
    private static final int BOX_Y = 13;
    private static final int BOX_H = 18;
    /** The receipt: its top, one printed line, its torn end (rows of the texture). */
    private static final int TOP = 6;
    private static final int LINE = 12;
    private static final int TORN = 10;
    private static final int MOST_LINES = 5;
    private static final int LINE_TICKS = 130;

    private static final class Line {
        final Reason reason;
        int amount;
        final Component what;
        long at;
        int times = 1;

        Line(Reason reason, int amount, Component what, long at) {
            this.reason = reason;
            this.amount = amount;
            this.what = what;
            this.at = at;
        }
    }

    private static final List<Line> LINES = new ArrayList<>();
    private static float shown = -1.0F;
    private static long bumpAt = -1000;
    private static boolean bumpUp;
    private static long taxedAt = -1000;
    private static float paper;

    public static void reset() {
        LINES.clear();
        shown = -1.0F;
        paper = 0.0F;
    }

    private static long now() {
        Minecraft mc = Minecraft.getInstance();
        return mc.level == null ? 0L : mc.level.getGameTime();
    }

    /** Something was paid or earned. */
    public static void receive(Net.Receipt r) {
        Reason reason = Reason.byId(r.reason());
        long now = now();
        Line same = null;
        for (Line l : LINES) {
            if (l.reason == reason && now - l.at < 60 && l.what.getString().equals(r.what().getString())) {
                same = l;
            }
        }
        if (same != null && reason != Reason.SALE) {
            same.amount += r.amount();
            same.times++;
            same.at = now;
        } else {
            LINES.add(new Line(reason, r.amount(), r.what(), now));
            Sounds.ui(ModSounds.RECEIPT, 1.0F, 0.35F);
            while (LINES.size() > MOST_LINES) {
                LINES.removeFirst();
            }
        }
        bumpAt = now;
        bumpUp = r.amount() >= 0;
        switch (reason) {
            case CASH_IN, CASH_OUT -> Sounds.ui(ModSounds.NOTE, 0.95F + (now % 5) * 0.025F, 0.7F);
            case TAX -> {
                taxedAt = now;
                Sounds.ui(ModSounds.TAX, 1.0F, 0.8F);
            }
            case SALE -> Sounds.ui(ModSounds.GAIN, 1.0F, 0.6F);
            case PAYDAY, LOTTERY -> {
            }
            default -> {
                if (r.amount() >= 0) {
                    Sounds.ui(r.amount() >= 15 ? ModSounds.BIG_GAIN : ModSounds.GAIN, 0.95F + (now % 5) * 0.025F, 0.8F);
                } else {
                    Sounds.ui(ModSounds.EXPENSE, 0.95F + (now % 5) * 0.025F, 0.8F);
                }
            }
        }
    }

    public static void tick() {
        long now = now();
        LINES.removeIf(l -> now - l.at > LINE_TICKS || now < l.at);
        Net.Entry me = ClientMatch.mine();
        if (me == null) {
            shown = -1.0F;
            return;
        }
        if (shown < 0.0F) {
            shown = me.balance();
        }
        float gap = me.balance() - shown;
        shown = Math.abs(gap) < 0.6F ? me.balance() : shown + gap * 0.28F;
        int lines = LINES.size();
        paper += (lines - paper) * 0.35F;
        if (Math.abs(lines - paper) < 0.02F) {
            paper = lines;
        }
    }

    /** Below the effect icons of vanilla. */
    static int top(LocalPlayer p) {
        boolean good = false;
        boolean bad = false;
        for (MobEffectInstance e : p.getActiveEffects()) {
            if (e.showIcon()) {
                good |= e.getEffect().value().isBeneficial();
                bad |= !e.getEffect().value().isBeneficial();
            }
        }
        return bad ? 4 + 52 : good ? 4 + 26 : 4;
    }

    public static void draw(GuiGraphicsExtractor g, float partial) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        Net.MatchState s = ClientMatch.state();
        Net.Entry me = ClientMatch.mine();
        if (player == null || s == null || !ClientMatch.running()) {
            return;
        }
        Font font = mc.font;
        float now = now() + partial;
        int x = g.guiWidth() - W - 4;
        int y = top(player);
        if (me != null && !me.out()) {
            wallet(g, font, s, me, x, y, now);
            y += H + 1;
        } else if (me != null) {
            // out: only a small line with the ones left
            Component out = Component.translatable(me.watcher() ? "soldi.hud.watching" : "soldi.hud.you_are_out");
            int w = font.width(out) + 24;
            g.fill(g.guiWidth() - w - 4, y, g.guiWidth() - 4, y + 16, 0xA0000000);
            Faces.icon(g, "eliminato", g.guiWidth() - w - 2, y + 1, 14.0F, -1);
            g.text(font, out, g.guiWidth() - w + 16, y + 4, 0xFFFF8070);
            y += 19;
        }
        y = rows(g, font, s, me, y, partial, now);
        if (me != null && !me.out()) {
            receipt(g, font, x, y, now);
        }
    }

    private static void wallet(GuiGraphicsExtractor g, Font font, Net.MatchState s, Net.Entry me, int x, int y, float now) {
        float bump = Mth.clamp(1.0F - (now - bumpAt) / 8.0F, 0.0F, 1.0F);
        boolean poor = me.balance() <= s.broke();
        float shake = poor ? Mth.sin(now * 1.3F) * 0.8F : 0.0F;
        g.pose().pushMatrix();
        g.pose().translate(x + W + shake, y);
        float k = 1.0F + 0.08F * bump;
        g.pose().scale(k, k);
        g.pose().translate(-W, 0.0F);
        g.blit(RenderPipelines.GUI_TEXTURED, WALLET, 0, 0, 0.0F, 0.0F, W, H, W, H);
        String text = ClientMatch.euros(Math.round(shown < 0.0F ? me.balance() : shown));
        int colour;
        if (poor) {
            float pulse = 0.5F + 0.5F * Mth.sin(now * 0.35F);
            colour = ARGB.color(255, 255, (int) (60 + 100 * pulse), (int) (50 + 80 * pulse));
        } else if (bump > 0.0F) {
            colour = bumpUp ? ARGB.srgbLerp(bump, 0xFFFFFFFF, 0xFF60FF70) : ARGB.srgbLerp(bump, 0xFFFFFFFF, 0xFFFF6050);
        } else {
            colour = 0xFFFFFFFF;
        }
        float size = Math.min(2.0F, (BOX_W - 4) / (float) font.width(text));
        g.pose().pushMatrix();
        g.pose().translate(BOX_X + BOX_W / 2.0F, BOX_Y + BOX_H / 2.0F - 3.5F * size);
        g.pose().scale(size, size);
        g.centeredText(font, text, 0, 0, colour);
        g.pose().popMatrix();
        float stamp = now - taxedAt;
        if (stamp >= 0.0F && stamp < 45.0F) {
            // the tax: a red stamp slams on the wallet
            float in = Mth.clamp(stamp / 4.0F, 0.0F, 1.0F);
            float fade = Mth.clamp((45.0F - stamp) / 12.0F, 0.0F, 1.0F);
            float size2 = Mth.lerp(in, 1.3F, 0.55F);
            g.pose().pushMatrix();
            g.pose().translate(W / 2.0F, H / 2.0F);
            g.pose().rotate(-0.16F);
            g.pose().scale(size2, size2);
            g.blit(RenderPipelines.GUI_TEXTURED, TAXED, -64, -32, 0.0F, 0.0F, 128, 64, 128, 64, 128, 64, ARGB.white(in * fade));
            g.pose().popMatrix();
        }
        g.pose().popMatrix();
    }

    /** The next tax, and the event in course with its bar. */
    private static int rows(GuiGraphicsExtractor g, Font font, Net.MatchState s, Net.@org.jspecify.annotations.Nullable Entry me, int y, float partial, float now) {
        int right = g.guiWidth() - 4;
        if (s.paused()) {
            Component c = Component.translatable("soldi.hud.paused");
            row(g, font, "pausa", c, right, y, 0xFFFFE080, 0xB0403000);
            return y + 14;
        }
        float tax = ClientMatch.taxLeft(partial);
        if (tax >= 0.0F && s.tax() + s.percent() > 0.0F) {
            int amount = me != null && !me.out() ? ClientMatch.tax(me.balance()) : s.tax();
            boolean soon = tax <= 200.0F;
            Component c = Component.translatable("soldi.hud.tax", ClientMatch.euros(amount), ClientMatch.clock(tax));
            int colour = soon ? ((int) (now / 5.0F) % 2 == 0 ? 0xFFFF5040 : 0xFFFFFFFF) : 0xFFE8E0D0;
            row(g, font, "tassa", c, right, y, colour, soon ? 0xB0500000 : 0x90000000);
            y += 14;
        }
        if (!s.event().isEmpty()) {
            float left = ClientMatch.eventLeft(partial);
            String effect = s.sale() != 1.0F ? Component.translatable("soldi.hud.event.sale", factor(s.sale())).getString() : "";
            if (s.cost() != 1.0F) {
                effect += (effect.isEmpty() ? "" : ", ") + Component.translatable("soldi.hud.event.cost", factor(s.cost())).getString();
            }
            Component c = Component.literal(s.event() + (effect.isEmpty() ? "" : ": " + effect) + "  " + ClientMatch.clock(left));
            int w = row(g, font, s.eventIcon(), c, right, y, 0xFFFFD850, 0xA0301800);
            int full = w - 2;
            int part = s.eventTotal() <= 0 ? 0 : (int) (full * Mth.clamp(left / s.eventTotal(), 0.0F, 1.0F));
            g.fill(right - w + 1, y + 12, right - w + 1 + part, y + 13, 0xFFFFB020);
            y += 16;
        }
        return y;
    }

    /** "×2", "×0,5" */
    static String factor(float f) {
        String s = f == Math.rint(f) ? String.valueOf((int) f) : String.valueOf(Math.round(f * 100.0F) / 100.0F).replace('.', ',');
        return "×" + s;
    }

    private static int row(GuiGraphicsExtractor g, Font font, String icon, Component text, int right, int y, int colour, int back) {
        int w = Math.round(font.width(text) * 0.85F) + 18;
        g.fill(right - w, y, right, y + 13, back);
        Faces.icon(g, icon, right - w + 1, y + 0.5F, 12.0F, -1);
        g.pose().pushMatrix();
        g.pose().translate(right - w + 15, y + 3.2F);
        g.pose().scale(0.85F, 0.85F);
        g.text(font, text, 0, 0, colour);
        g.pose().popMatrix();
        return w;
    }

    private static void receipt(GuiGraphicsExtractor g, Font font, int x, int y, float now) {
        if (LINES.isEmpty() && paper < 0.05F) {
            return;
        }
        // the paper comes out of the wallet line by line, the last one is the newest
        int body = Math.round(paper * LINE);
        g.blit(RenderPipelines.GUI_TEXTURED, RECEIPT, x, y, 0.0F, 0.0F, W, TOP, W, 32);
        for (int done = 0; done < body; done += LINE) {
            int h = Math.min(LINE, body - done);
            g.blit(RenderPipelines.GUI_TEXTURED, RECEIPT, x, y + TOP + done, 0.0F, 8.0F, W, h, W, 32);
        }
        g.blit(RenderPipelines.GUI_TEXTURED, RECEIPT, x, y + TOP + body, 0.0F, 22.0F, W, TORN, W, 32);
        int n = LINES.size();
        g.enableScissor(x, y, x + W, y + TOP + body + 2);
        for (int i = 0; i < n; i++) {
            Line l = LINES.get(i);
            float ly = y + TOP + body - (n - i) * LINE;
            float age = now - l.at;
            float fade = Mth.clamp((LINE_TICKS - age) / 12.0F, 0.15F, 1.0F);
            int ink = ARGB.color((int) (255 * fade), 0x38, 0x30, 0x28);
            int money = l.amount >= 0 ? ARGB.color((int) (255 * fade), 0x1C, 0x8A, 0x2C) : ARGB.color((int) (255 * fade), 0xC0, 0x20, 0x18);
            Faces.icon(g, l.reason.icon, x + 7, ly + 1.0F, 10.0F, ARGB.white(fade));
            String amount = (l.amount < 0 ? "−" : "+") + String.format("%,d", Math.abs(l.amount)).replace(',', '.');
            int aw = font.width(amount);
            g.pose().pushMatrix();
            g.pose().translate(x + W - 8 - aw, ly + 2.0F);
            g.text(font, amount, 0, 0, money, false);
            g.pose().popMatrix();
            String what = l.what.getString() + (l.times > 1 ? " ×" + l.times : "");
            float room = (W - 8 - aw - 20 - 3) / 0.75F;
            if (font.width(what) > room) {
                what = font.plainSubstrByWidth(what, (int) room - font.width("…")) + "…";
            }
            g.pose().pushMatrix();
            g.pose().translate(x + 19, ly + 3.0F);
            g.pose().scale(0.75F, 0.75F);
            g.text(font, what, 0, 0, ink, false);
            g.pose().popMatrix();
        }
        g.disableScissor();
    }
}
