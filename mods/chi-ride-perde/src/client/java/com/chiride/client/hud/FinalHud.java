package com.chiride.client.hud;

import com.chiride.client.ClientMatch;
import com.chiride.client.Faces;
import com.chiride.net.Net;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.function.ToIntFunction;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;

/** The end: who stayed serious, who is a clown, the prizes, and the laugh of the day. */
public final class FinalHud {
    private FinalHud() {
    }

    private static final int TICKS = 560;

    private static boolean shown;
    private static int age = -1;
    private static List<Net.Person> people = List.of();
    private static int elapsed;
    private static int hearts;
    private static boolean dragon;
    private static @Nullable UUID bestWho;
    private static String bestName = "";
    private static int bestAge;
    private static int bestTicks;

    static void show(int delay) {
        age = -1 - delay;
        shown = true;
        bestWho = null;
        // the state goes on: these are the numbers of this moment
        people = new ArrayList<>(ClientMatch.people());
        elapsed = ClientMatch.elapsed();
        hearts = ClientMatch.hearts();
        dragon = ClientMatch.flag(Net.DRAGON);
    }

    static void best(UUID who, String name, int ticks) {
        bestWho = who;
        bestName = name;
        bestAge = 0;
        bestTicks = ticks;
    }

    /** The panel says it all: the list in the corner steps aside. */
    static boolean onScreen() {
        return shown && age >= 0;
    }

    public static void hide() {
        shown = false;
        bestWho = null;
    }

    static void tick() {
        if (shown && ++age > TICKS) {
            shown = false;
        }
        if (bestWho != null && ++bestAge > bestTicks + 30) {
            bestWho = null;
        }
    }

    private record Prize(String key, UUID who, String name, String value) {
    }

    private static void most(List<Prize> out, String key, int least, ToIntFunction<Net.Person> of, boolean time) {
        people.stream().filter(p -> of.applyAsInt(p) >= least).max(Comparator.comparingInt(of))
                .ifPresent(p -> out.add(new Prize(key, p.id(), p.name(), time ? ClientMatch.clock(of.applyAsInt(p) * 20L) : String.valueOf(of.applyAsInt(p)))));
    }

    private static List<Prize> prizes() {
        List<Prize> out = new ArrayList<>();
        people.stream().filter(p -> p.is(Net.WINNER)).findFirst().ifPresent(p -> out.add(new Prize("serio", p.id(), p.name(), String.valueOf(p.hearts()))));
        most(out, "pagliaccio", 1, p -> p.score().laughs(), false);
        most(out, "bronzo", 60, p -> p.score().calm(), true);
        most(out, "spione", 1, p -> p.score().spied(), false);
        most(out, "bugiardo", 1, p -> p.score().wrong(), false);
        most(out, "raccomandato", 1, p -> p.score().forgiven(), false);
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
        int w = 300;
        int h = 28 + people.size() * 18 + 8 + prizes.size() * 15 + 26;
        float scale = Math.min(1.0F, Math.min((g.guiHeight() - 12.0F) / h, (g.guiWidth() - 12.0F) / w));
        g.pose().pushMatrix();
        g.pose().translate(g.guiWidth() / 2.0F - w * scale / 2.0F, g.guiHeight() / 2.0F - h * scale / 2.0F + (1.0F - k) * 24.0F);
        g.pose().scale(scale, scale);
        int a = (int) (255 * k);
        g.fill(0, 0, w, h, ARGB.color((int) (238 * k), 0x24, 0x0C, 0x20));
        g.outline(0, 0, w, h, ARGB.color(a, 0xF0B840));
        g.outline(1, 1, w - 2, h - 2, ARGB.color((int) (150 * k), 0xC02830));
        Component title = Component.translatable(dragon ? "chiride.finale.drago" : "chiride.finale.titolo", ClientMatch.clock(elapsed));
        Text.centered(g, font, title, w / 2.0F, 8.0F, Text.fit(font, title, w - 20.0F, 1.4F), ARGB.color(a, 0xFFD24A));
        int y = 26;
        int i = 0;
        for (Net.Person p : people) {
            float slide = Mth.clamp((t - i * 6.0F - 4.0F) / 8.0F, 0.0F, 1.0F);
            int ra = (int) (a * slide);
            boolean win = p.is(Net.WINNER);
            boolean out = p.is(Net.OUT);
            g.fill(5, y, w - 5, y + 16, ARGB.color((int) ((win ? 110 : 46) * k * slide), win ? 0xE0B030 : 0xC0A0C0));
            Faces.draw(g, p.id(), 8, y + 2, 12, ARGB.color(ra, 0xFFFFFF));
            Component name = Component.literal(p.name());
            Text.left(g, font, name, 25.0F, y + 4.0F, Text.fit(font, name, 92.0F, 1.0F), ARGB.color(ra, win ? 0xFFF0A0 : 0xFFFFFF));
            // the hearts left, the ones that are gone in grey
            int n = Math.min(12, Math.max(hearts, p.hearts()));
            for (int x = 0; x < n; x++) {
                float pop = Mth.clamp((t - 14.0F - i * 6.0F - x * 1.5F) / 4.0F, 0.0F, 1.0F);
                if (pop > 0.0F) {
                    boolean left = x < p.hearts();
                    Art.draw(g, left ? Art.HEART_ICON : Art.BROKEN, 122.0F + x * 8.5F, y + 3.0F, 16, 16, 0.6F * (1.4F - 0.4F * pop), ARGB.color((int) ((left ? 255 : 120) * k * slide * pop), 0xFFFFFF));
                }
            }
            Component laughs = Component.translatable(p.score().laughs() == 1 ? "chiride.finale.risata" : "chiride.finale.risate", String.valueOf(p.score().laughs()));
            float s = Text.fit(font, laughs, 48.0F, 0.95F);
            Text.left(g, font, laughs, w - 24.0F - font.width(laughs) * s, y + 4.0F, s, ARGB.color(ra, p.score().laughs() > 0 ? 0xFF9080 : 0x90E0A0));
            if (out) {
                Art.draw(g, Art.SAD_CLOWN, w - 21.0F, y + 1.0F, 32, 32, 0.44F, ARGB.color(ra, 0xFFFFFF));
            } else {
                Art.piece(g, Art.FACES, w - 20.0F, y + 2.0F, 0, 0, 24, 24, 96, 24, 0.5F, ARGB.color(ra, 0xFFFFFF));
            }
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
                Component line = Component.translatable("chiride.finale." + p.key + (p.value.equals("1") ? ".uno" : ""), Component.literal(p.name).withColor(0xFFFFFF), p.value);
                Text.left(g, font, line, 27.0F, y + 2.0F, Text.fit(font, line, w - 34.0F, 1.0F), ARGB.color(pa, 0xFFC8E8));
            }
            y += 15;
            i++;
        }
        if (bestWho != null) {
            // the laugh of the day, again
            float b = bestAge + partial;
            float shake = Mth.sin(b * 1.9F) * 1.6F;
            int by = h - 23;
            g.fill(5, by, w - 5, by + 19, ARGB.color((int) (200 * k), 0xC02830));
            Faces.draw(g, bestWho, 9, Math.round(by + 2 + shake), 15, ARGB.color(a, 0xFFFFFF));
            Component line = Component.translatable("chiride.finale.migliore", Component.literal(bestName).withColor(0xFFF0A0));
            Text.left(g, font, line, 29.0F, by + 6.0F, Text.fit(font, line, w - 60.0F, 1.0F), ARGB.color(a, 0xFFFFFF));
            Art.piece(g, Art.FACES, w - 26.0F, by + 1.0F + shake, 72, 0, 24, 24, 96, 24, 0.72F, ARGB.color(a, 0xFFFFFF));
        }
        g.pose().popMatrix();
    }
}
