package com.vincoli.client.hud;

import com.vincoli.client.ClientGame;
import com.vincoli.client.Faces;
import com.vincoli.data.ModData;
import com.vincoli.game.MatchData;
import com.vincoli.net.Net;
import com.vincoli.vincolo.Vincolo;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;

/** On the right: who has what (so everybody knows whom to call), how he is, and how long to the change. */
public final class TeamHud {
    private TeamHud() {
    }

    private static final int ROW = 14;
    private static final int GLYPH = 12;

    static void draw(GuiGraphicsExtractor g, float partial) {
        Minecraft mc = Minecraft.getInstance();
        List<Net.Person> people = ClientGame.people();
        if (mc.level == null || mc.player == null || people.isEmpty() || ClientGame.phase() == MatchData.Phase.DEAL) {
            return;
        }
        Font font = mc.font;
        long time = mc.level.getGameTime();
        int right = g.guiWidth() - 4;
        // under the icons of the effects
        boolean good = mc.player.getActiveEffects().stream().anyMatch(x -> x.showIcon() && x.getEffect().value().isBeneficial());
        boolean bad = mc.player.getActiveEffects().stream().anyMatch(x -> x.showIcon() && !x.getEffect().value().isBeneficial());
        int y = bad ? 56 : good ? 30 : 6;
        int next = ClientGame.next();
        if (ClientGame.paused()) {
            Component c = Component.translatable("vincoli.hud.pausa");
            g.text(font, c, right - font.width(c), y, 0xFFFFE080);
            y += ROW;
        } else if (next >= 0 && ClientGame.phase() == MatchData.Phase.RUNNING) {
            boolean soon = next <= 200;
            Component c = Component.translatable("vincoli.hud.cambio", ClientGame.clock(next + 19));
            g.text(font, c, right - font.width(c), y, soon ? (time / 5 & 1) == 0 ? 0xFFFF6050 : 0xFFFFB0A0 : 0xFFE8E0C8);
            y += ROW;
        }
        int names = 0;
        int glyphs = 1;
        for (Net.Person p : people) {
            names = Math.max(names, font.width(p.name()));
            glyphs = Math.max(glyphs, Integer.bitCount(p.mask()));
        }
        names = Math.min(names, 76);
        int wide = 13 + glyphs * GLYPH + 2 + names + 6;
        for (Net.Person p : people) {
            List<Vincolo> has = Vincolo.list(p.mask());
            Vincolo main = has.isEmpty() ? null : has.get(0);
            int x = right - wide;
            Player here = mc.level.getPlayerByUUID(p.id());
            int a = p.online() ? 255 : 110;
            boolean nope = here != null && time - ModData.nope(here) < 24 && time >= ModData.nope(here) && (time / 4 & 1) == 0;
            g.fill(x, y - 1, right, y + ROW - 2, ARGB.color(p.online() ? 175 : 90, nope ? 0x801414 : 0x14161C));
            g.fill(right - 2, y - 1, right, y + ROW - 2, ARGB.color(a, main == null ? 0x707078 : main.colour));
            Faces.draw(g, p.id(), x + 2, y + 1, 8, ARGB.color(a, 0xFFFFFF));
            for (int i = 0; i < has.size(); i++) {
                g.text(font, has.get(i).glyph(), x + 13 + i * GLYPH, y + 1, ARGB.color(a, 0xFFFFFF));
            }
            Component name = Component.literal(p.name());
            float s = Math.min(1.0F, 76.0F / Math.max(1, font.width(name)));
            float nx = x + 15.0F + glyphs * GLYPH;
            Text.left(g, font, name, nx, y + 1.0F + (1.0F - s) * 4.0F, s, ARGB.color(a, p.id().equals(mc.player.getUUID()) || main == null ? 0xFFFFFF : main.text));
            if (here != null && here != mc.player) {
                // how much life he has left, as a line under his name
                float life = Mth.clamp(here.getHealth() / Math.max(1.0F, here.getMaxHealth()), 0.0F, 1.0F);
                g.fill((int) nx, y + ROW - 3, (int) nx + Math.round((names - 2) * life), y + ROW - 2, ARGB.color(200, life < 0.35F ? 0xFF4040 : 0x60D060));
            }
            y += ROW;
            if (!p.cover().isEmpty()) {
                Component c = Component.translatable("vincoli.hud.supplente", p.cover());
                float cs = Text.fit(font, c, wide, 0.75F);
                Text.left(g, font, c, right - font.width(c) * cs, y, cs, 0xFFFFD890);
                y += 9;
            }
        }
    }
}
