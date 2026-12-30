package com.chiride.client.hud;

import com.chiride.client.ClientMatch;
import com.chiride.client.Faces;
import com.chiride.game.MatchData;
import com.chiride.net.Net;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;

/** On the right: everybody's face, how near he is to laughing, and the hearts he has left. */
public final class PeopleHud {
    private PeopleHud() {
    }

    private static final int ROW = 21;
    private static final int WIDE = 92;
    /** When each lost (or got back) his last heart. */
    private static final Map<UUID, long[]> HIT = new HashMap<>();

    public static void reset() {
        HIT.clear();
    }

    private static long now() {
        Minecraft mc = Minecraft.getInstance();
        return mc.level == null ? 0L : mc.level.getGameTime();
    }

    static void hit(UUID who, boolean lost) {
        HIT.put(who, new long[]{now(), lost ? 1 : 0});
    }

    static void tick() {
    }

    static boolean shown() {
        return ClientMatch.phase() == MatchData.Phase.RUNNING || ClientMatch.phase() == MatchData.Phase.FINISHED || ClientMatch.flag(Net.TRIAL);
    }

    static void draw(GuiGraphicsExtractor g, float partial) {
        Minecraft mc = Minecraft.getInstance();
        List<Net.Person> people = ClientMatch.people();
        if (!shown() || people.isEmpty()) {
            return;
        }
        Font font = mc.font;
        float now = now() + partial;
        int left = g.guiWidth() - 4 - WIDE;
        // under the icons of the effects
        boolean good = mc.player.getActiveEffects().stream().anyMatch(x -> x.showIcon() && x.getEffect().value().isBeneficial());
        boolean bad = mc.player.getActiveEffects().stream().anyMatch(x -> x.showIcon() && !x.getEffect().value().isBeneficial());
        int y = bad ? 56 : good ? 30 : 4;
        int down = TopRow.down(g, WIDE + 4);
        y = Math.max(y, down > 0 ? down + 4 : 0);
        boolean trial = ClientMatch.phase() == MatchData.Phase.IDLE;
        for (Net.Person p : people) {
            long[] h = HIT.get(p.id());
            float hit = h == null ? 1000.0F : now - h[0];
            boolean lost = h != null && h[1] == 1;
            float shake = lost && hit < 12.0F ? Mth.sin(hit * 2.7F) * 4.0F * (1.0F - hit / 12.0F) : 0.0F;
            boolean out = p.is(Net.OUT);
            float m = out ? 0.0F : ClientMatch.meter(p.id(), partial);
            int a = p.is(Net.ONLINE) ? 255 : 110;
            g.pose().pushMatrix();
            g.pose().translate(left + shake, y);
            boolean flash = hit < 24.0F && ((int) hit / 4 & 1) == 0;
            int back = flash ? lost ? 0xB01818 : 0x188A30 : out ? 0x2A2230 : 0x14161C;
            g.fill(0, 0, WIDE, ROW - 2, ARGB.color(out ? 120 : 175, back));
            if (m > 0.55F) {
                g.fill(0, 0, 2, ROW - 2, ARGB.color((int) (255 * (0.55F + 0.45F * Mth.sin(now * 0.9F))), 0xFFB020));
            }
            Faces.draw(g, p.id(), 4, 3, 13, ARGB.color(a, out ? 0x9088A0 : 0xFFFFFF));
            boolean me = p.id().equals(mc.player.getUUID());
            Component name = Component.literal(p.name());
            float room = WIDE - 21.0F - 26.0F;
            float s = Text.fit(font, name, room, 1.0F);
            Text.left(g, font, name, 20.0F, 2.0F + (1.0F - s) * 4.0F, s, ARGB.color(out ? 150 : a, me ? 0xFFF0A0 : 0xFFFFFF));
            if (out) {
                Art.draw(g, Art.SAD_CLOWN, WIDE - 19.0F, 1.0F, 32, 32, 0.53F, ARGB.color(a, 0xFFFFFF));
                Component gone = Component.translatable("chiride.elenco.fuori", ClientMatch.clock(p.score().outAt() * 20L));
                Text.left(g, font, gone, 20.0F, 11.5F, Text.fit(font, gone, 52.0F, 0.75F), ARGB.color(a, 0xB8A0C8));
            } else {
                // the meter, small
                Art.piece(g, Art.METER, 20.0F, 11.0F, 0, 32, 44, 6, 256, 64, 1.0F, ARGB.color(a, 0xFFFFFF));
                int w = Math.round(42.0F * Mth.clamp(m, 0.0F, 1.0F));
                if (w > 0) {
                    Art.piece(g, Art.METER, 21.0F, 12.0F, 0, 40, w, 4, 256, 64, 1.0F, ARGB.color(a, 0xFFFFFF));
                }
                float tremble = m > 0.55F ? Mth.sin(now * 2.3F) * 0.7F : 0.0F;
                Art.face(g, m, 66.0F + tremble, 9.5F, 9.0F, ARGB.color(a, 0xFFFFFF));
                if (trial) {
                    Component n = Component.literal(String.valueOf(p.score().laughs()));
                    g.text(font, n, WIDE - 4 - font.width(n), 6, p.score().laughs() > 0 ? 0xFF80FF90 : 0xFF808890);
                } else {
                    float big = hit < 9.0F ? 1.0F + 0.7F * (1.0F - hit / 9.0F) : 1.0F;
                    Component n = Component.literal(String.valueOf(p.hearts()));
                    int c = p.hearts() * 10 <= ClientMatch.hearts() * 3 ? 0xFF6058 : 0xFFFFFF;
                    Art.draw(g, hit < 14.0F && lost ? Art.BROKEN : Art.HEART_ICON, WIDE - 12.0F - 5.0F * (big - 1.0F), 4.0F - 5.0F * (big - 1.0F), 16, 16, 0.66F * big, ARGB.color(a, 0xFFFFFF));
                    g.text(font, n, WIDE - 14 - font.width(n), 6, ARGB.color(a, c));
                }
                if (p.is(Net.MUTE) && ((int) now / 12 & 1) == 0) {
                    // nothing comes from his microphone
                    Component x = Component.translatable("chiride.elenco.muto");
                    float ms = Text.fit(font, x, 46.0F, 0.75F);
                    g.fill(20, 10, 66, 18, 0xFF401010);
                    Text.left(g, font, x, 21.0F, 11.5F, ms, 0xFFFF9080);
                }
            }
            for (int i = 0; i < Math.min(3, p.cards()); i++) {
                // yellow cards
                g.fill(-6, 2 + i * 6, -2, 7 + i * 6, 0xFFFFE020);
                g.outline(-6, 2 + i * 6, 4, 5, 0xFF806000);
            }
            g.pose().popMatrix();
            y += ROW;
        }
    }
}
