package com.soldi.client.hud;

import com.soldi.Soldi;
import com.soldi.client.ClientMatch;
import com.soldi.client.Faces;
import com.soldi.client.SoldiClient;
import com.soldi.economy.Reason;
import com.soldi.game.MatchData.Phase;
import com.soldi.net.Net;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;

/**
 * Everybody's ranking, while the key is held: faces, medals, how much each one has, who is out; under it the price
 * list in icons. At the end of the match it opens by itself, with what each one earned and what cost him the most.
 */
public final class RankingHud {
    private RankingHud() {
    }

    private static final int W = 236;
    private static final int ROW = 21;
    private static final int FINAL_TICKS = 700;

    private static float open;
    private static float openO;
    private static long finalAt = -100000;

    public static void showFinal() {
        Minecraft mc = Minecraft.getInstance();
        finalAt = mc.level == null ? 0L : mc.level.getGameTime();
    }

    public static void hideFinal() {
        finalAt = -100000;
    }

    private static boolean wanted() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || ClientMatch.phase() == Phase.IDLE) {
            return false;
        }
        long age = mc.level.getGameTime() - finalAt;
        boolean end = ClientMatch.phase() == Phase.FINISHED && age >= 50 && age < FINAL_TICKS;
        return end || SoldiClient.RANKING.isDown() && mc.gui.screen() == null;
    }

    public static void tick() {
        openO = open;
        open = Mth.approach(open, wanted() ? 1.0F : 0.0F, 0.2F);
    }

    public static void draw(GuiGraphicsExtractor g, float partial) {
        float k = Mth.lerp(partial, openO, open);
        Net.MatchState s = ClientMatch.state();
        if (k <= 0.01F || s == null) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        Font font = mc.font;
        List<Net.Entry> list = ClientMatch.ranking();
        boolean end = ClientMatch.phase() == Phase.FINISHED;
        int rows = Math.min(list.size(), Math.max(3, (g.guiHeight() - 92) / ROW));
        int h = 22 + rows * ROW + (end ? 6 : 38);
        int x = (g.guiWidth() - W) / 2;
        int y = end && Titles.winning() ? Math.round(g.guiHeight() * 0.09F) + 98 : Math.max(26, (g.guiHeight() - h) / 2 - 6);
        if (y + h > g.guiHeight() - 4) {
            y = Math.max(4, g.guiHeight() - 4 - h);
        }
        g.pose().pushMatrix();
        g.pose().translate(0.0F, (1.0F - k) * -14.0F);
        int a = (int) (225 * k);
        g.fill(x, y, x + W, y + h, ARGB.color(a, 0x12, 0x16, 0x12));
        g.outline(x, y, W, h, ARGB.color(a, 0xC8, 0x9A, 0x30));
        g.outline(x + 2, y + 2, W - 4, h - 4, ARGB.color(a / 2, 0xC8, 0x9A, 0x30));
        int white = ARGB.color((int) (255 * k), 0xFFFFFF);
        g.text(font, Component.translatable(end ? "soldi.ranking.final" : "soldi.ranking"), x + 9, y + 8, ARGB.color((int) (255 * k), 0xFFD850));
        String time = ClientMatch.clock(ClientMatch.elapsed(partial));
        g.text(font, time, x + W - 9 - font.width(time), y + 8, ARGB.color((int) (255 * k), 0xB8B8A8));
        Faces.icon(g, "orologio", x + W - 24 - font.width(time), y + 5, 12.0F, white);
        int most = 1;
        for (Net.Entry e : list) {
            most = Math.max(most, e.total());
        }
        UUID me = mc.player == null ? null : mc.player.getUUID();
        int ry = y + 21;
        for (int i = 0; i < rows; i++) {
            row(g, font, list.get(i), i, x + 6, ry, W - 12, most, list.get(i).id().equals(me), end, k);
            ry += ROW;
        }
        if (!end) {
            prices(g, font, s, x + 6, ry + 3, W - 12, k);
        }
        g.pose().popMatrix();
    }

    private static void row(GuiGraphicsExtractor g, Font font, Net.Entry e, int i, int x, int y, int w, int most, boolean mine, boolean end, float k) {
        int alpha = (int) (255 * k);
        g.fill(x, y, x + w, y + ROW - 2, mine ? ARGB.color((int) (90 * k), 0xFF, 0xD8, 0x50) : ARGB.color((int) (60 * k), 0xFF, 0xFF, 0xFF));
        if (!e.out()) {
            // how much he has, next to the richest
            int bar = (int) ((w - 2) * (e.total() / (float) most));
            g.fill(x + 1, y + ROW - 4, x + 1 + bar, y + ROW - 3, ARGB.color(alpha, 0x4C, 0xD0, 0x5A));
        }
        int white = ARGB.color(alpha, 0xFFFFFF);
        if (e.out()) {
            Faces.icon(g, "eliminato", x + 3, y + 2, 15.0F, white);
        } else if (i < 3) {
            g.pose().pushMatrix();
            g.pose().translate(x + 3, y + 2);
            g.pose().scale(15.0F / 16.0F, 15.0F / 16.0F);
            g.blit(RenderPipelines.GUI_TEXTURED, Soldi.id("textures/gui/hud/medaglia_" + (i + 1) + ".png"), 0, 0, 0.0F, 0.0F, 16, 16, 16, 16, 16, 16, white);
            g.pose().popMatrix();
        } else {
            g.centeredText(font, String.valueOf(i + 1), x + 10, y + 6, ARGB.color(alpha, 0xC8C8B8));
        }
        int grey = e.out() || !e.online() ? ARGB.color(alpha, 0x707070) : white;
        Faces.draw(g, e.id(), x + 22, y + 2, 15, grey);
        if (e.winner()) {
            Faces.icon(g, "corona", x + 21, y - 5, 17.0F, white);
        }
        String money = e.out() ? Component.translatable("soldi.ranking.out").getString() : ClientMatch.euros(e.total());
        int mw = font.width(money);
        int colour = e.out() ? 0xFF7060 : e.winner() ? 0xFFD850 : 0x8CF29A;
        g.text(font, money, x + w - 5 - mw, y + 6, ARGB.color(alpha, colour));
        int right = x + w - 9 - mw;
        if (end) {
            // earned and spent, and what cost him the most
            String more = "+" + e.earned() + "  −" + e.spent();
            int smw = Math.round(font.width(more) * 0.7F);
            g.pose().pushMatrix();
            g.pose().translate(right - smw - (e.worst() >= 0 ? 15 : 0), y + 7);
            g.pose().scale(0.7F, 0.7F);
            g.text(font, more, 0, 0, ARGB.color(alpha, 0xB0B0A0));
            g.pose().popMatrix();
            if (e.worst() >= 0) {
                Faces.icon(g, Reason.byId(e.worst()).icon, right - 13, y + 3, 12.0F, white);
            }
            right -= smw + 18;
        }
        String name = e.name() + (e.online() ? "" : " " + Component.translatable("soldi.ranking.away").getString());
        g.text(font, font.plainSubstrByWidth(name, right - x - 43), x + 42, y + 6, ARGB.color(alpha, e.out() || !e.online() ? 0x909090 : 0xFFFFFF));
    }

    /** What everything costs now, in icons. */
    private static void prices(GuiGraphicsExtractor g, Font font, Net.MatchState s, int x, int y, int w, float k) {
        Net.Prices p = ClientMatch.prices();
        Net.Entry me = ClientMatch.mine();
        String[] icons = {"mangiare", "fabbricare", "dormire", "rinascere", "portale_nether", "portale_end", "tassa"};
        int[] costs = {ClientMatch.cost(p.eat()), ClientMatch.cost(p.craft()), ClientMatch.cost(p.sleep()), ClientMatch.cost(p.respawn()),
                ClientMatch.cost(p.nether()), ClientMatch.cost(p.end()), ClientMatch.tax(me == null ? 0 : me.balance())};
        int cell = w / icons.length;
        int white = ARGB.color((int) (255 * k), 0xFFFFFF);
        boolean changed = s.cost() != 1.0F;
        g.fill(x, y, x + w, y + 1, ARGB.color((int) (120 * k), 0xC8, 0x9A, 0x30));
        for (int i = 0; i < icons.length; i++) {
            int cx = x + i * cell + cell / 2;
            Faces.icon(g, icons[i], cx - 8, y + 4, 16.0F, white);
            String c = costs[i] == 0 ? "0" : String.valueOf(costs[i]);
            g.centeredText(font, c, cx, y + 21, ARGB.color((int) (255 * k), changed && i < 6 ? s.cost() > 1.0F ? 0xFF7060 : 0x8CF29A : 0xFFFFFF));
        }
    }
}
