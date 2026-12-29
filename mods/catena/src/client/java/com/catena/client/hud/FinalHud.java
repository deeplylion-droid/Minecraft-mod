package com.catena.client.hud;

import com.catena.client.ClientGame;
import com.catena.client.Faces;
import com.catena.client.NameTags;
import com.catena.guide.Route;
import com.catena.net.Net;
import java.util.ArrayList;
import java.util.List;
import java.util.function.ToDoubleFunction;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;

/** The end of the race: every couple, and the prizes nobody wants. */
public final class FinalHud {
    private FinalHud() {
    }

    private static final int TICKS = 560;

    private static boolean shown;
    private static int age = -1;
    private static List<Net.Team> teams = List.of();

    public static void show(int delay) {
        age = -1 - delay;
        shown = true;
        teams = List.of();
    }

    public static void hide() {
        shown = false;
    }

    static void tick() {
        if (!shown) {
            return;
        }
        age++;
        if (age <= 1 && ClientGame.state() != null) {
            teams = new ArrayList<>(ClientGame.state().teams());
            teams.sort((a, b) -> a.winner() != b.winner() ? a.winner() ? -1 : 1 : b.current() - a.current());
        }
        if (age > TICKS) {
            shown = false;
        }
    }

    private record Prize(String key, String icon, Net.Person who, String value) {
    }

    private static @Nullable Prize prize(String key, String icon, ToDoubleFunction<Net.Person> score, String unit) {
        Net.Person best = null;
        double most = 0.5;
        for (Net.Team t : teams) {
            for (Net.Person p : t.people()) {
                double v = score.applyAsDouble(p);
                if (v > most) {
                    most = v;
                    best = p;
                }
            }
        }
        return best == null ? null : new Prize(key, icon, best, Math.round(most) + unit);
    }

    static void draw(GuiGraphicsExtractor g, float partial) {
        if (!shown || age < 0 || teams.isEmpty()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        Font font = mc.font;
        float t = age + partial;
        float k = Math.min(Mth.clamp(t / 10.0F, 0.0F, 1.0F), Mth.clamp((TICKS - t) / 16.0F, 0.0F, 1.0F));
        if (k < 0.02F) {
            return;
        }
        List<Prize> prizes = new ArrayList<>();
        Prize[] all = {
            prize("dragon", "drago", Net.Person::dragon, ""),
            prize("ball", "colpa", Net.Person::faults, ""),
            prize("mule", "metri", Net.Person::dragging, " m"),
            prize("sack", "attesa", Net.Person::dragged, " m"),
            prize("yank", "strattone", Net.Person::yanks, "")
        };
        for (Prize p : all) {
            if (p != null) {
                prizes.add(p);
            }
        }
        int w = 256;
        int h = 28 + teams.size() * 20 + 10 + prizes.size() * 15 + 4;
        float scale = Math.min(1.0F, Math.min((g.guiHeight() - 12.0F) / h, (g.guiWidth() - 12.0F) / w));
        g.pose().pushMatrix();
        g.pose().translate(g.guiWidth() / 2.0F - w * scale / 2.0F, g.guiHeight() / 2.0F - h * scale / 2.0F + (1.0F - k) * 24.0F);
        g.pose().scale(scale, scale);
        int a = (int) (255 * k);
        g.fill(0, 0, w, h, ARGB.color((int) (232 * k), 0x15, 0x15, 0x1A));
        g.outline(0, 0, w, h, ARGB.color(a, 0x8A8A94));
        g.outline(1, 1, w - 2, h - 2, ARGB.color((int) (120 * k), 0x3A3A44));
        Component title = Component.translatable("catena.final.title", RaceHud.clock(ClientGame.state() == null ? 0 : ClientGame.state().elapsed()));
        Text.centered(g, font, title, w / 2.0F, 8.0F, 1.4F, ARGB.color(a, 0xFFD24A));
        int y = 28;
        int place = 0;
        for (Net.Team team : teams) {
            place++;
            float slide = Mth.clamp((t - place * 5.0F) / 8.0F, 0.0F, 1.0F);
            int rgb = ClientGame.rgb(team.id());
            int ra = (int) (a * slide);
            g.fill(5, y, w - 5, y + 18, ARGB.color((int) (70 * k * slide), rgb));
            Faces.icon(g, team.winner() ? "corona" : "teschio", 8.0F, y + 2.0F, 14.0F, ARGB.color(ra, 0xFFFFFF));
            int x = 27;
            for (Net.Person p : team.people()) {
                Faces.draw(g, p.id(), x, y + 2, 14, ARGB.color(ra, 0xFFFFFF));
                x += 17;
            }
            Component name = Component.literal((team.ship().isEmpty() ? "" : team.ship() + "  ")).withColor(rgb)
                    .append(Component.literal(String.join(" + ", team.people().stream().map(Net.Person::name).toList())).withColor(0xD8D8D8));
            Text.left(g, font, name, x + 3.0F, y + 5.0F, Text.fit(font, name, w - 78.0F - x, 1.0F), ARGB.color(ra, 0xFFFFFF));
            Component right = team.winner() ? Component.translatable("catena.final.free") : Component.translatable("catena.final.step",
                    Math.min(Route.DRAGON.size(), team.current() + 1), Route.DRAGON.size());
            Text.left(g, font, right, w - 70.0F, y + 5.0F, Text.fit(font, right, 42.0F, 1.0F), ARGB.color(ra, team.winner() ? 0xFFD24A : 0xB8B8B8));
            Component deaths = Component.empty().append(NameTags.glyph(NameTags.SKULL)).append(Component.literal(" " + team.deaths()));
            Text.left(g, font, deaths, w - 25.0F, y + 5.0F, 1.0F, ARGB.color(ra, 0xFF9080));
            y += 20;
        }
        y += 8;
        int i = 0;
        for (Prize p : prizes) {
            float pop = Mth.clamp((t - 30.0F - i * 14.0F) / 6.0F, 0.0F, 1.0F);
            if (pop > 0.02F) {
                int pa = (int) (a * pop);
                Faces.icon(g, p.icon, 9.0F, y - 1.0F, 13.0F, ARGB.color(pa, 0xFFFFFF));
                Faces.draw(g, p.who.id(), 26, y, 11, ARGB.color(pa, 0xFFFFFF));
                Component line = Component.translatable("catena.final." + p.key + (p.value.equals("1") ? ".one" : ""), Component.literal(p.who.name()).withColor(0xFFFFFF),
                        p.value);
                Text.left(g, font, line, 42.0F, y + 2.0F, Text.fit(font, line, w - 50.0F, 1.0F), ARGB.color(pa, 0xFFC890));
            }
            y += 15;
            i++;
        }
        g.pose().popMatrix();
    }
}
