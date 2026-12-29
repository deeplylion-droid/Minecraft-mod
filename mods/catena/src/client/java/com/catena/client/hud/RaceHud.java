package com.catena.client.hud;

import com.catena.client.ClientGame;
import com.catena.client.Faces;
import com.catena.client.NameTags;
import com.catena.game.MatchData;
import com.catena.guide.Route;
import com.catena.guide.Step;
import com.catena.mishap.Mishap;
import com.catena.net.Net;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.ItemStack;

/** The race at the top right: every couple with its faces, how far it is and its deaths; under it, the mishap going on. */
public final class RaceHud {
    private RaceHud() {
    }

    private static final int W = 132;
    private static final int ROW = 15;
    private static ItemStack[] icons;

    public static Identifier mishap(String id) {
        return com.catena.Catena.id("textures/gui/imprevisti/" + id + ".png");
    }

    static ItemStack step(Step s) {
        if (icons == null) {
            icons = new ItemStack[Step.ALL.length];
            for (Step x : Step.ALL) {
                icons[x.ordinal()] = new ItemStack(x.icon);
            }
        }
        return icons[s.ordinal()];
    }

    /** Vanilla's effect icons are in the same corner: under them. */
    static int top(Minecraft mc) {
        boolean good = false;
        boolean bad = false;
        if (mc.player != null) {
            for (MobEffectInstance e : mc.player.getActiveEffects()) {
                if (e.showIcon()) {
                    if (e.getEffect().value().isBeneficial()) {
                        good = true;
                    } else {
                        bad = true;
                    }
                }
            }
        }
        return bad ? 54 : good ? 28 : 3;
    }

    static void draw(GuiGraphicsExtractor g, float partial) {
        Minecraft mc = Minecraft.getInstance();
        Net.GameState s = ClientGame.state();
        MatchData.Phase phase = ClientGame.phase();
        if (s == null || mc.level == null || phase != MatchData.Phase.RUNNING && phase != MatchData.Phase.FINISHED) {
            return;
        }
        Font font = mc.font;
        List<Net.Team> teams = new ArrayList<>(s.teams());
        teams.sort((a, b) -> b.current() != a.current() ? b.current() - a.current() : a.id() - b.id());
        int x = g.guiWidth() - W - 3;
        int y = top(mc);
        int h = teams.size() * ROW + 13;
        g.fill(x, y, x + W, y + h, 0x90101014);
        g.fill(x, y, x + W, y + 1, 0x60FFFFFF);
        // time and pause
        Faces.icon(g, s.paused() ? "pausa" : "traguardo", x + 3, y + 2, 9.0F, -1);
        String clock = clock(ClientGame.elapsed());
        g.text(font, Component.literal(clock), x + 15, y + 3, s.paused() ? 0xFFFFE080 : 0xFFFFFFFF);
        int leader = ClientGame.leader();
        Net.Team mine = ClientGame.mine();
        int ry = y + 13;
        for (Net.Team t : teams) {
            int rgb = ClientGame.rgb(t.id());
            boolean own = mine != null && mine.id() == t.id();
            if (own) {
                g.fill(x + 1, ry - 1, x + W - 1, ry + ROW - 2, ARGB.color(60, rgb));
            }
            int fx = x + 4;
            for (Net.Person p : t.people()) {
                g.fill(fx - 1, ry, fx + 11, ry + 12, 0xFF000000 | rgb);
                Faces.draw(g, p.id(), fx, ry + 1, 10, p.online() ? -1 : 0xFF606060);
                fx += 13;
            }
            Component name = Component.literal(t.ship().isEmpty() ? t.people().stream().map(Net.Person::name).reduce((a, b) -> a + "+" + b).orElse("") : t.ship())
                    .withColor(rgb);
            float room = x + W - 38 - fx - 2;
            Text.left(g, font, name, fx + 1, ry + 2, Text.fit(font, name, room, 1.0F), -1);
            if (t.id() == leader || t.winner()) {
                Faces.icon(g, "corona", x - 6, ry - 3, 11.0F, -1);
            }
            // the step
            int sx = x + W - 37;
            Route route = Route.DRAGON;
            Step step = route.step(Math.min(t.current(), route.size() - 1));
            g.pose().pushMatrix();
            g.pose().translate(sx, ry);
            g.pose().scale(0.75F, 0.75F);
            g.item(step(step), 0, 0);
            g.pose().popMatrix();
            // and the deaths
            Component deaths = Component.empty().append(NameTags.glyph(NameTags.SKULL)).append(Component.literal(" " + t.deaths()));
            Text.left(g, font, deaths, x + W - 23, ry + 2, t.deaths() > 9 ? 0.85F : 1.0F, t.deaths() > 0 ? 0xFFFF9080 : 0xFF909090);
            ry += ROW;
        }
        mishap(g, font, x, y + h + 3, partial);
    }

    private static void mishap(GuiGraphicsExtractor g, Font font, int x, int y, float partial) {
        Mishap m = ClientGame.mishap();
        if (m == null) {
            return;
        }
        float left = Math.max(0.0F, ClientGame.mishapLeft() - partial);
        float k = Mth.clamp(left / ClientGame.mishapTotal(), 0.0F, 1.0F);
        boolean soon = left < 100.0F && ((int) (left / 5.0F) & 1) == 0;
        g.fill(x, y, x + W, y + 25, 0xA0101014);
        g.outline(x, y, W, 25, soon ? 0xFFFFFFFF : 0xFF000000 | m.color);
        g.blit(RenderPipelines.GUI_TEXTURED, mishap(m.id), x + 3, y + 2, 0.0F, 0.0F, 21, 21, 32, 32, 32, 32);
        Component name = Component.translatable("catena.mishap." + m.id);
        Text.left(g, font, name, x + 28, y + 5, Text.fit(font, name, W - 32.0F, 1.0F), 0xFF000000 | m.color);
        g.fill(x + 28, y + 17, x + W - 5, y + 20, 0xFF26262C);
        g.fill(x + 28, y + 17, x + 28 + Math.round((W - 33) * k), y + 20, 0xFF000000 | m.color);
    }

    static String clock(long ticks) {
        long s = Math.max(0, ticks / 20);
        return s >= 3600 ? s / 3600 + ":" + String.format("%02d:%02d", s % 3600 / 60, s % 60) : s / 60 + ":" + String.format("%02d", s % 60);
    }
}
