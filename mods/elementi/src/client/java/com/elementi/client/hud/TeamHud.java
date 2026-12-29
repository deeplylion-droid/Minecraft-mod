package com.elementi.client.hud;

import com.elementi.client.ClientGame;
import com.elementi.client.Faces;
import com.elementi.data.Look;
import com.elementi.data.ModData;
import com.elementi.element.Element;
import com.elementi.game.MatchData;
import com.elementi.net.Net;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;

/** On the right: who is what (so everybody knows whom to call), how he is, and how long to the swap. */
public final class TeamHud {
    private TeamHud() {
    }

    private static final int ROW = 14;

    static void draw(GuiGraphicsExtractor g, float partial) {
        Minecraft mc = Minecraft.getInstance();
        if (!ClientGame.playing() || mc.level == null || mc.player == null || ClientGame.people().isEmpty()) {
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
            Component c = Component.translatable("elementi.hud.pausa");
            g.text(font, c, right - font.width(c), y, 0xFFFFE080);
            y += ROW;
        } else if (next >= 0 && ClientGame.phase() == MatchData.Phase.RUNNING) {
            boolean soon = next <= 200;
            Component c = Component.empty().append(Element.icon(Element.SWAP, soon && (time / 5 & 1) == 0 ? 0xFF6060 : 0xFFE080)).append(" " + ClientGame.clock(next + 19));
            g.text(font, c, right - font.width(c), y, soon ? 0xFFFF8A70 : 0xFFE8E0C8);
            y += ROW;
        }
        int wide = 0;
        for (Net.Person p : ClientGame.people()) {
            wide = Math.max(wide, font.width(p.name()));
        }
        wide = Math.min(wide, 76) + 34;
        for (Net.Person p : ClientGame.people()) {
            Element e = Element.byOrdinal(p.element());
            if (e == null) {
                continue;
            }
            int x = right - wide;
            Player here = mc.level.getPlayerByUUID(p.id());
            Look look = here == null ? Look.NONE : ModData.look(here);
            int a = p.online() ? 255 : 110;
            boolean pain = look.pain() && (time / 4 & 1) == 0;
            g.fill(x, y - 1, right, y + ROW - 2, ARGB.color(p.online() ? 175 : 90, pain ? 0x801414 : 0x14161C));
            g.fill(right - 2, y - 1, right, y + ROW - 2, ARGB.color(a, e.colour));
            Faces.draw(g, p.id(), x + 2, y + 1, 8, ARGB.color(a, 0xFFFFFF));
            g.text(font, e.glyph(), x + 13, y + 1, ARGB.color(a, 0xFFFFFF));
            Component name = Component.literal(p.name());
            float s = Math.min(1.0F, 76.0F / Math.max(1, font.width(name)));
            Text.left(g, font, name, x + 26.0F, y + 1.0F + (1.0F - s) * 4.0F, s, ARGB.color(a, p.id().equals(mc.player.getUUID()) ? 0xFFFFFF : e.text));
            if (here != null && here != mc.player) {
                // how much life he has left, as a line under his name
                float life = Mth.clamp(here.getHealth() / Math.max(1.0F, here.getMaxHealth()), 0.0F, 1.0F);
                g.fill(x + 26, y + ROW - 3, x + 26 + Math.round((wide - 32) * life), y + ROW - 2, ARGB.color(200, life < 0.35F ? 0xFF4040 : 0x60D060));
            }
            y += ROW;
        }
    }
}
