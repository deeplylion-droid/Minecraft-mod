package com.canta.client.hud;

import com.canta.client.ClientShow;
import com.canta.client.Faces;
import com.canta.net.Net;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;

/** The end of the show: how much she has sung, how many hearts each has left on the way, and the prizes. */
public final class FinalHud {
    private FinalHud() {
    }

    private static final int TICKS = 520;

    private static boolean shown;
    private static boolean won;
    private static int age = -1;
    private static List<Net.Person> people = List.of();
    private static Net.@Nullable Singer singer;
    private static int elapsed;

    public static void show(int delay, boolean victory) {
        age = -1 - delay;
        shown = true;
        won = victory;
        // the server forgets nothing, but the state goes on: these are the numbers of this moment
        take();
    }

    private static void take() {
        Net.State s = ClientShow.state();
        people = new ArrayList<>(ClientShow.people());
        singer = s == null ? null : new Net.Singer(s.singer().id(), s.singer().name(), ClientShow.sung(), s.singer().longest(), s.singer().stops());
        elapsed = ClientShow.elapsed();
    }

    /** The panel says it all: the list in the corner steps aside. */
    static boolean onScreen() {
        return shown && age >= 0;
    }

    public static void hide() {
        shown = false;
    }

    static void tick() {
        if (shown && ++age > TICKS) {
            shown = false;
        }
    }

    private record Prize(String key, UUID who, String name, String value) {
    }

    private static List<Prize> prizes() {
        List<Prize> out = new ArrayList<>();
        Net.Singer s = singer;
        if (s != null) {
            int share = elapsed <= 0 ? 0 : Math.min(100, Math.round(100.0F * s.sung() / elapsed));
            out.add(new Prize(share >= 60 ? "usignolo" : share >= 30 ? "stonata" : "muta", s.id(), s.name(), String.valueOf(share)));
        }
        if (people.isEmpty()) {
            return out;
        }
        Net.Person worst = people.get(0);
        Net.Person best = people.get(people.size() - 1);
        for (Net.Person p : people) {
            worst = p.hearts() > worst.hearts() ? p : worst;
            best = p.hearts() < best.hearts() ? p : best;
        }
        if (worst.hearts() > 0.0F) {
            out.add(new Prize("formiche", worst.id(), worst.name(), HeartsHud.hearts(worst.hearts())));
        }
        if (people.size() > 1 && best.hearts() < worst.hearts()) {
            out.add(new Prize(best.hearts() == 0.0F ? "statua.zero" : "statua", best.id(), best.name(), HeartsHud.hearts(best.hearts())));
        }
        Net.Person dead = people.get(0);
        for (Net.Person p : people) {
            dead = p.deaths() > dead.deaths() ? p : dead;
        }
        if (dead.deaths() > 0) {
            out.add(new Prize(dead.deaths() == 1 ? "morti.uno" : "morti", dead.id(), dead.name(), String.valueOf(dead.deaths())));
        }
        return out;
    }

    static void draw(GuiGraphicsExtractor g, float partial) {
        if (!shown || age < 0) {
            return;
        }
        Font font = Minecraft.getInstance().font;
        float t = age + partial;
        float k = Math.min(Mth.clamp(t / 10.0F, 0.0F, 1.0F), Mth.clamp((TICKS - t) / 16.0F, 0.0F, 1.0F));
        if (k < 0.02F) {
            return;
        }
        List<Prize> prizes = prizes();
        int w = 290;
        int h = 28 + 22 + people.size() * 18 + 8 + prizes.size() * 15 + 6;
        float scale = Math.min(1.0F, Math.min((g.guiHeight() - 12.0F) / h, (g.guiWidth() - 12.0F) / w));
        g.pose().pushMatrix();
        g.pose().translate(g.guiWidth() / 2.0F - w * scale / 2.0F, g.guiHeight() / 2.0F - h * scale / 2.0F + (1.0F - k) * 24.0F);
        g.pose().scale(scale, scale);
        int a = (int) (255 * k);
        g.fill(0, 0, w, h, ARGB.color((int) (238 * k), 0x20, 0x0A, 0x1C));
        g.outline(0, 0, w, h, ARGB.color(a, 0xE8B048));
        g.outline(1, 1, w - 2, h - 2, ARGB.color((int) (130 * k), 0x803060));
        Component title = Component.translatable(won ? "canta.finale.vittoria" : "canta.finale.titolo", ClientShow.clock(elapsed));
        Text.centered(g, font, title, w / 2.0F, 8.0F, Text.fit(font, title, w - 20.0F, 1.4F), ARGB.color(a, 0xFFD24A));
        int y = 26;
        if (singer != null) {
            g.fill(5, y, w - 5, y + 18, ARGB.color((int) (90 * k), 0xFF7AD0));
            Faces.draw(g, singer.id(), 8, y + 3, 12, ARGB.color(a, 0xFFFFFF));
            Art.draw(g, Art.MICROPHONE, 23.0F, y + 2.0F, 16, 16, 0.85F, ARGB.white(k));
            Component line = Component.translatable("canta.finale.cantante", singer.name(), ClientShow.clock(singer.sung()), ClientShow.clock(singer.longest()), String.valueOf(singer.stops()));
            Text.left(g, font, line, 39.0F, y + 5.0F, Text.fit(font, line, w - 48.0F, 1.0F), ARGB.color(a, 0xFFFFFF));
        }
        y += 23;
        int i = 0;
        for (Net.Person p : people) {
            float slide = Mth.clamp((t - i * 5.0F - 4.0F) / 8.0F, 0.0F, 1.0F);
            int ra = (int) (a * slide);
            g.fill(5, y, w - 5, y + 16, ARGB.color((int) (46 * k * slide), 0xC0A0C0));
            Faces.draw(g, p.id(), 8, y + 2, 12, ARGB.color(ra, 0xFFFFFF));
            Component name = Component.literal(p.name());
            Text.left(g, font, name, 25.0F, y + 4.0F, Text.fit(font, name, 96.0F, 1.0F), ARGB.color(ra, 0xFFFFFF));
            // the hearts one by one, as many as there is room for
            int whole = (int) Math.min(11, Math.ceil(p.hearts()));
            for (int n = 0; n < whole; n++) {
                float pop = Mth.clamp((t - 14.0F - i * 5.0F - n * 2.0F) / 4.0F, 0.0F, 1.0F);
                if (pop > 0.0F) {
                    Art.draw(g, Art.HEART, 128.0F + n * 9.0F, y + 2.0F, 16, 16, 0.72F * (1.4F - 0.4F * pop), ARGB.white(k * slide * pop));
                }
            }
            Component lost = Component.literal(HeartsHud.hearts(p.hearts()));
            Text.left(g, font, lost, w - 12.0F - font.width(lost) * 1.2F, y + 3.0F, 1.2F, ARGB.color(ra, p.hearts() > 0.0F ? 0xFF8078 : 0x90E0A0));
            y += 18;
            i++;
        }
        y += 6;
        i = 0;
        for (Prize p : prizes) {
            float pop = Mth.clamp((t - 34.0F - i * 14.0F) / 6.0F, 0.0F, 1.0F);
            if (pop > 0.02F) {
                int pa = (int) (a * pop);
                Faces.draw(g, p.who, 10, y, 11, ARGB.color(pa, 0xFFFFFF));
                Component line = Component.translatable("canta.finale." + p.key, Component.literal(p.name).withColor(0xFFFFFF), p.value);
                Text.left(g, font, line, 27.0F, y + 2.0F, Text.fit(font, line, w - 34.0F, 1.0F), ARGB.color(pa, 0xFFC8E8));
            }
            y += 15;
            i++;
        }
        g.pose().popMatrix();
    }
}
