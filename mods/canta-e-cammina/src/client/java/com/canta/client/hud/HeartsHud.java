package com.canta.client.hud;

import com.canta.client.ClientShow;
import com.canta.client.Faces;
import com.canta.game.ShowData;
import com.canta.net.Net;
import java.util.ArrayDeque;
import java.util.Deque;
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

/** On the right: how many hearts each has lost by moving in the red, the worst first; under it, who has just moved and why. */
public final class HeartsHud {
    private HeartsHud() {
    }

    private static final int ROW = 14;
    private static final int WIDE = 104;
    private static final int NEWS_TICKS = 110;

    private record News(UUID who, Component text, long at) {
    }

    private static final Deque<News> NEWS = new ArrayDeque<>();
    /** When each lost his last heart, and where his row is on its way to its place. */
    private static final Map<UUID, Long> HIT = new HashMap<>();
    private static final Map<UUID, float[]> PLACE = new HashMap<>();

    public static void reset() {
        NEWS.clear();
        HIT.clear();
        PLACE.clear();
    }

    private static long now() {
        Minecraft mc = Minecraft.getInstance();
        return mc.level == null ? 0L : mc.level.getGameTime();
    }

    public static void hit(UUID who, Component text) {
        HIT.put(who, now());
        NEWS.addFirst(new News(who, text, now()));
        while (NEWS.size() > 4) {
            NEWS.removeLast();
        }
    }

    static void tick() {
        long now = now();
        NEWS.removeIf(n -> now - n.at > NEWS_TICKS || now < n.at);
        List<Net.Person> people = ClientShow.people();
        for (int i = 0; i < people.size(); i++) {
            float[] y = PLACE.get(people.get(i).id());
            if (y == null) {
                PLACE.put(people.get(i).id(), new float[]{i, i});
            } else {
                y[1] = y[0];
                y[0] = Math.abs(i - y[0]) < 0.02F ? i : y[0] + (i - y[0]) * 0.3F;
            }
        }
    }

    static void draw(GuiGraphicsExtractor g, float partial) {
        Minecraft mc = Minecraft.getInstance();
        List<Net.Person> people = ClientShow.people();
        if (mc.level == null || mc.player == null || ClientShow.phase() == ShowData.Phase.IDLE || ClientShow.phase() == ShowData.Phase.OPENING) {
            return;
        }
        Font font = mc.font;
        float now = now() + partial;
        int right = g.guiWidth() - 4;
        int left = right - WIDE;
        // under the icons of the effects
        boolean good = mc.player.getActiveEffects().stream().anyMatch(x -> x.showIcon() && x.getEffect().value().isBeneficial());
        boolean bad = mc.player.getActiveEffects().stream().anyMatch(x -> x.showIcon() && !x.getEffect().value().isBeneficial());
        int y = bad ? 56 : good ? 30 : 6;
        int down = BarHud.down(g, WIDE);
        if (down > 0) {
            y = Math.max(y, down + 4);
        }
        // the singer, and how long she has sung
        g.fill(left, y - 1, right, y + ROW - 2, ARGB.color(190, 0x2A1030));
        g.fill(right - 2, y - 1, right, y + ROW - 2, 0xFFFF7AD0);
        Art.draw(g, Art.MICROPHONE, left + 1.0F, y - 0.5F, 16, 16, 0.72F, 0xFFFFFFFF);
        Component time = Component.literal(ClientShow.clock(ClientShow.sung()));
        Component name = Component.literal(ClientShow.singer());
        float s = Text.fit(font, name, WIDE - 26.0F - font.width(time), 1.0F);
        Text.left(g, font, name, left + 14.0F, y + 1.0F + (1.0F - s) * 4.0F, s, 0xFFFFC0EC);
        g.text(font, time, right - 6 - font.width(time), y + 1, 0xFFFFFFFF);
        y += ROW + 2;
        for (int i = 0; i < people.size(); i++) {
            Net.Person p = people.get(i);
            float[] place = PLACE.get(p.id());
            float row = place == null ? i : Mth.lerp(partial, place[1], place[0]);
            float hit = HIT.containsKey(p.id()) ? now - HIT.get(p.id()) : 1000.0F;
            float shake = hit < 10.0F ? Mth.sin(hit * 2.7F) * 4.0F * (1.0F - hit / 10.0F) : 0.0F;
            int a = p.online() ? 255 : 110;
            g.pose().pushMatrix();
            g.pose().translate(left + shake, y + row * ROW);
            boolean flash = hit < 24.0F && ((int) hit / 4 & 1) == 0;
            g.fill(0, -1, WIDE, ROW - 2, ARGB.color(p.online() ? 175 : 90, flash ? 0xA01414 : 0x14161C));
            Faces.draw(g, p.id(), 2, 1, 8, ARGB.color(a, 0xFFFFFF));
            Component who = Component.literal(p.name());
            Component lost = Component.literal(hearts(p.hearts()));
            float ws = Text.fit(font, who, WIDE - 32.0F - font.width(lost), 1.0F);
            Text.left(g, font, who, 13.0F, 1.0F + (1.0F - ws) * 4.0F, ws, ARGB.color(a, p.id().equals(mc.player.getUUID()) ? 0xFFF0A0 : 0xFFFFFF));
            float big = hit < 8.0F ? 1.0F + 0.6F * (1.0F - hit / 8.0F) : 1.0F;
            Art.draw(g, Art.HEART, WIDE - 11.0F - 5.5F * (big - 1.0F), 0.0F - 5.5F * (big - 1.0F), 16, 16, 0.69F * big, ARGB.color(p.hearts() > 0.0F ? a : 90, 0xFFFFFF));
            g.text(font, lost, WIDE - 13 - font.width(lost), 1, ARGB.color(a, p.hearts() > 0.0F ? 0xFF8078 : 0x9098A0));
            g.pose().popMatrix();
        }
        y += people.size() * ROW + 4;
        // who has just moved
        int most = Math.max(120, Math.min(190, g.guiWidth() / 2 - 40));
        for (News n : NEWS) {
            float age = now - n.at;
            float k = Math.min(Mth.clamp(age / 5.0F, 0.0F, 1.0F), Mth.clamp((NEWS_TICKS - age) / 10.0F, 0.0F, 1.0F));
            if (k < 0.03F) {
                continue;
            }
            float fit = Text.fit(font, n.text, most, 0.85F);
            int w = Math.round(font.width(n.text) * fit) + 17;
            g.pose().pushMatrix();
            g.pose().translate(right - w * k, y);
            g.fill(0, 0, w, 12, ARGB.color((int) (190 * k), 0x3A0A0A));
            g.fill(0, 0, 1, 12, ARGB.color((int) (255 * k), 0xFF5040));
            Faces.draw(g, n.who, 3, 2, 8, ARGB.white(k));
            Text.left(g, font, n.text, 14.0F, 2.0F + (1.0F - fit) * 4.0F, fit, ARGB.white(k));
            g.pose().popMatrix();
            y += 14;
        }
    }

    /** "3", "2,5". */
    public static String hearts(float h) {
        return h == Math.rint(h) ? String.valueOf((int) h) : String.valueOf(Math.round(h * 10.0F) / 10.0F).replace('.', ',');
    }
}
