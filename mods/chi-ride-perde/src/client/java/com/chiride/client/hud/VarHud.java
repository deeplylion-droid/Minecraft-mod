package com.chiride.client.hud;

import com.chiride.ModSounds;
import com.chiride.client.ChiRideClient;
import com.chiride.client.ClientMatch;
import com.chiride.client.Faces;
import com.chiride.client.Sounds;
import com.chiride.game.Var;
import com.chiride.net.Fx;
import com.chiride.net.Net;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;

/** The video referee: whose laugh it is, its shape with a line that runs over it while everybody hears it again, the votes, the stamp. */
public final class VarHud {
    private VarHud() {
    }

    private static final int W = 240;
    private static final int H = 96;
    /** Ticks the stamp stays. */
    private static final int STAMP = 44;

    private static Net.@Nullable Case open;
    private static int age;
    private static int votes;
    private static boolean mine;
    /** -1 = not yet; 1 he laughed, 0 innocent. */
    private static int verdict = -1;
    private static int verdictAge;

    public static void reset() {
        open = null;
        verdict = -1;
    }

    public static void open(Net.Case c) {
        open = c;
        age = 0;
        votes = 0;
        mine = false;
        verdict = -1;
        Sounds.ui(c.accuser().equals(Fx.NOBODY) ? ModSounds.VAR : ModSounds.ACCUSE, 1.0F, 0.9F);
    }

    static void votes(int n, boolean voted) {
        if (n > votes && age > 2) {
            Sounds.ui(ModSounds.TICK, 1.2F, 0.7F);
        }
        votes = n;
        mine = voted;
    }

    static void verdict(boolean guilty) {
        if (open != null) {
            verdict = guilty ? 1 : 0;
            verdictAge = 0;
        }
    }

    static void tick() {
        if (open == null) {
            return;
        }
        age++;
        if (verdict >= 0 && ++verdictAge > STAMP || age > 1200) {
            open = null;
        }
    }

    /** Is there something that Z can decide now? */
    public static boolean showing() {
        return open != null;
    }

    public static boolean canVote() {
        Minecraft mc = Minecraft.getInstance();
        Net.Case c = open;
        return c != null && c.vote() > 0 && verdict < 0 && !mine && mc.player != null && !c.who().equals(mc.player.getUUID()) && ClientMatch.me() != null;
    }

    public static void voted() {
        mine = true;
    }

    private static boolean accused() {
        return open != null && !open.accuser().equals(Fx.NOBODY);
    }

    private static float scale(GuiGraphicsExtractor g) {
        return Math.min(1.0F, Math.min((g.guiWidth() - 8.0F) / W, g.guiHeight() / 285.0F));
    }

    private static float lastScale = 1.0F;

    static int height() {
        return open == null ? 0 : Math.round(H * lastScale) + 6 + (TemptHud.height() == 52 ? 52 : 0);
    }

    static int width() {
        return open == null ? 0 : Math.round(W * lastScale) + 4;
    }

    static void draw(GuiGraphicsExtractor g, float partial) {
        Net.Case c = open;
        if (c == null) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        Font font = mc.font;
        float t = age + partial;
        float s = scale(g);
        lastScale = s;
        float in = Mth.clamp(t / 6.0F, 0.0F, 1.0F);
        float close = verdict >= 0 ? Mth.clamp((STAMP - verdictAge - partial) / 6.0F, 0.0F, 1.0F) : 1.0F;
        // an old television that goes on and off
        float tall = Math.min(in * in, close * close);
        if (tall <= 0.01F) {
            return;
        }
        int top = TopRow.top() + (TemptHud.height() == 52 ? 52 : 0);
        g.pose().pushMatrix();
        g.pose().translate(g.guiWidth() / 2.0F, top + H * s / 2.0F);
        g.pose().scale(s, s * tall);
        g.pose().translate(-W / 2.0F, -H / 2.0F);
        Art.piece(g, Art.VAR, 0.0F, 0.0F, 0, 0, W, H, 256, 128, 1.0F, 0xFFFFFFFF);
        // who
        Faces.draw(g, c.who(), 16, 30, 28, 0xFFFFFFFF);
        Component name = Component.literal(ClientMatch.name(c.who()));
        Text.centered(g, font, name, 30.0F, 64.0F, Text.fit(font, name, 40.0F, 0.9F), 0xFFFFFFFF);
        Component title = accused() ? Component.translatable("chiride.var.accusa", ClientMatch.name(c.accuser())) : Component.translatable("chiride.var.titolo");
        Text.left(g, font, title, 54.0F, 20.0F, Text.fit(font, title, 134.0F, 1.0F), accused() ? 0xFFFFC040 : 0xFFFF8070);
        if (c.percent() >= 0) {
            float count = Mth.clamp((t - 6.0F) / 22.0F, 0.0F, 1.0F);
            Component p = Component.literal(Math.round(c.percent() * count) + "%");
            Text.left(g, font, p, 226.0F - font.width(p) * 1.15F, 19.0F, 1.15F, c.percent() >= 60 ? 0xFFFF6050 : c.percent() >= 40 ? 0xFFFFD050 : 0xFF80E090);
        }
        shape(g, c, t);
        votes(g, font, c, t);
        if (verdict >= 0) {
            stamp(g, partial);
        }
        g.pose().popMatrix();
    }

    /** How the recording is made, and where it is now. */
    private static void shape(GuiGraphicsExtractor g, Net.Case c, float t) {
        int x = 54;
        int y = 47;
        int w = 172;
        g.fill(x, y - 15, x + w, y + 15, 0x50000000);
        byte[] s = c.shape();
        if (c.play() <= 0 || s.length == 0) {
            Component none = Component.translatable("chiride.var.niente");
            Font font = Minecraft.getInstance().font;
            Text.centered(g, font, none, x + w / 2.0F, y - 4.0F, Text.fit(font, none, w - 6.0F, 0.9F), 0xFFB0B8C8);
            return;
        }
        g.fill(x, y, x + w, y + 1, 0x60FFFFFF);
        float at = Mth.clamp((t - Var.LEAD) / c.play(), 0.0F, 1.0F);
        float bar = w / (float) s.length;
        for (int i = 0; i < s.length; i++) {
            float k = (i + 0.5F) / s.length;
            int half = Math.max(1, Math.round(14.0F * Math.min(100, s[i]) / 100.0F));
            boolean played = k <= at;
            int a = Math.round(x + i * bar);
            g.fill(a, y - half, Math.max(a + 1, Math.round(x + (i + 1) * bar) - (bar > 2.0F ? 1 : 0)), y + half, played ? 0xFFFF7060 : 0xFF6A7890);
        }
        if (at > 0.0F && at < 1.0F) {
            int a = Math.round(x + w * at);
            g.fill(a, y - 15, a + 1, y + 15, 0xFFFFFFFF);
        }
    }

    private static void votes(GuiGraphicsExtractor g, Font font, Net.Case c, float t) {
        int y = 68;
        if (c.vote() <= 0) {
            Component line = Component.translatable(accused() ? "chiride.var.decide" : "chiride.var.senza");
            Text.centered(g, font, line, 140.0F, y + 2.0F, Text.fit(font, line, 170.0F, 1.0F), 0xFFFFFFFF);
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        boolean me = mc.player != null && c.who().equals(mc.player.getUUID());
        int colour = accused() ? 0xFFFF8070 : 0xFF80F090;
        Component line = me ? Component.translatable("chiride.var.io") : mine ? Component.translatable("chiride.var.votato")
                : Component.translatable(accused() ? "chiride.var.colpevole" : "chiride.var.innocente", ChiRideClient.VAR.getTranslatedKeyMessage());
        float beat = canVote() ? 1.0F + 0.05F * Mth.sin(t * 0.6F) : 1.0F;
        Text.centered(g, font, line, 124.0F, y, Text.fit(font, line, 136.0F, 1.1F) * beat, me || mine ? 0xFFC8D0E0 : colour);
        // the votes that there are, out of those it takes
        for (int i = 0; i < c.needed(); i++) {
            int x = 226 - (c.needed() - i) * 9;
            g.fill(x, y, x + 7, y + 8, i < votes ? colour : 0xFF3A4254);
            g.outline(x, y, 7, 8, 0xFF10141C);
        }
        float left = Mth.clamp(1.0F - t / c.vote(), 0.0F, 1.0F);
        g.fill(54, 82, 226, 84, 0xFF2A3040);
        g.fill(54, 82, 54 + Math.round(172.0F * left), 84, left < 0.25F ? 0xFFFF5040 : 0xFFE8E8F0);
    }

    private static void stamp(GuiGraphicsExtractor g, float partial) {
        // it lands with the last blow of the gavel (tick 9), or at once with the bell
        float t = verdictAge + partial - (verdict == 1 ? 5.0F : -2.0F);
        if (t <= 0.0F) {
            return;
        }
        float k = Mth.clamp(t / 4.0F, 0.0F, 1.0F);
        float s = (2.2F - 1.3F * k) * 0.95F;
        float shake = t > 4.0F && t < 10.0F ? Mth.sin(t * 3.0F) * (10.0F - t) * 0.4F : 0.0F;
        g.pose().pushMatrix();
        g.pose().translate(W / 2.0F + shake, H / 2.0F + 4.0F);
        g.pose().rotate(-0.09F);
        g.pose().scale(s, s);
        Art.draw(g, verdict == 1 ? Art.GUILTY : Art.INNOCENT, -112.0F, -40.0F, 224, 80, 1.0F, ARGB.white(k));
        g.pose().popMatrix();
    }
}
