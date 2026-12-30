package com.vincoli.client.hud;

import com.vincoli.client.ClientGame;
import com.vincoli.client.Faces;
import com.vincoli.net.Net;
import com.vincoli.vincolo.Action;
import com.vincoli.vincolo.Vincolo;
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

/** The dragon is dead: how much everybody has worked, and the prizes. */
public final class FinalHud {
    private FinalHud() {
    }

    private static final int TICKS = 560;

    private static boolean shown;
    private static int age = -1;
    private static List<Net.Person> people = List.of();

    public static void show(int delay) {
        age = -1 - delay;
        shown = true;
        people = List.of();
    }

    /** The panel says it all: the list in the corner steps aside. */
    static boolean onScreen() {
        return shown && age >= 0 && !people.isEmpty();
    }

    public static void hide() {
        shown = false;
    }

    static void tick() {
        if (!shown) {
            return;
        }
        age++;
        if (age <= 1) {
            people = new ArrayList<>(ClientGame.people());
        }
        if (age > TICKS) {
            shown = false;
        }
    }

    private record Prize(String key, Net.Person who, String value) {
    }

    private static @Nullable Prize prize(String key, ToDoubleFunction<Net.Person> score) {
        Net.Person best = null;
        double most = 0.5;
        for (Net.Person p : people) {
            double v = score.applyAsDouble(p);
            if (v > most) {
                most = v;
                best = p;
            }
        }
        return best == null ? null : new Prize(key, best, String.valueOf(Math.round(most)));
    }

    /** Who did the least of all (only when there is somebody to compare him with). */
    private static @Nullable Prize idle() {
        Net.Person worst = null;
        for (Net.Person p : people) {
            if (worst == null || p.total() < worst.total()) {
                worst = p;
            }
        }
        return people.size() < 3 || worst == null ? null : new Prize("fannullone", worst, String.valueOf(worst.total()));
    }

    static void draw(GuiGraphicsExtractor g, float partial) {
        if (!shown || age < 0 || people.isEmpty()) {
            return;
        }
        Font font = Minecraft.getInstance().font;
        float t = age + partial;
        float k = Math.min(Mth.clamp(t / 10.0F, 0.0F, 1.0F), Mth.clamp((TICKS - t) / 16.0F, 0.0F, 1.0F));
        if (k < 0.02F) {
            return;
        }
        List<Prize> prizes = new ArrayList<>();
        for (Prize p : new Prize[]{prize("drago", Net.Person::dragon), prize("stakanovista", Net.Person::total), prize("testardo", Net.Person::denied), prize("morti", Net.Person::deaths), idle()}) {
            if (p != null) {
                prizes.add(p);
            }
        }
        // only the trades somebody has worked at
        List<Action> columns = new ArrayList<>();
        for (Action a : Action.values()) {
            if (a.core || people.stream().anyMatch(p -> did(p, a) > 0)) {
                columns.add(a);
            }
        }
        int w = 122 + columns.size() * 34;
        w = Math.max(w, 280);
        int h = 46 + people.size() * 18 + 8 + prizes.size() * 15 + 5;
        float scale = Math.min(1.0F, Math.min((g.guiHeight() - 12.0F) / h, (g.guiWidth() - 12.0F) / w));
        g.pose().pushMatrix();
        g.pose().translate(g.guiWidth() / 2.0F - w * scale / 2.0F, g.guiHeight() / 2.0F - h * scale / 2.0F + (1.0F - k) * 24.0F);
        g.pose().scale(scale, scale);
        int a = (int) (255 * k);
        g.fill(0, 0, w, h, ARGB.color((int) (235 * k), 0x1A, 0x14, 0x10));
        g.outline(0, 0, w, h, ARGB.color(a, 0xB08850));
        g.outline(1, 1, w - 2, h - 2, ARGB.color((int) (120 * k), 0x4A3A28));
        Component title = Component.translatable("vincoli.finale.titolo", ClientGame.clock(ClientGame.state() == null ? 0 : ClientGame.state().elapsed()));
        Text.centered(g, font, title, w / 2.0F, 8.0F, Text.fit(font, title, w - 20.0F, 1.4F), ARGB.color(a, 0xFFD24A));
        int start = 116;
        int step = (w - start - 6) / columns.size();
        for (int c = 0; c < columns.size(); c++) {
            Art.icon(g, columns.get(c).job(), start + c * step + step / 2.0F - 8.0F, 25.0F, 16.0F, ARGB.color(a, 0xFFFFFF));
        }
        int y = 44;
        int i = 0;
        for (Net.Person p : people) {
            float slide = Mth.clamp((t - i * 5.0F - 4.0F) / 8.0F, 0.0F, 1.0F);
            int ra = (int) (a * slide);
            Vincolo main = Vincolo.list(p.mask()).stream().findFirst().orElse(null);
            g.fill(5, y, w - 5, y + 16, ARGB.color((int) (60 * k * slide), main == null ? 0x808080 : main.colour));
            Faces.draw(g, p.id(), 8, y + 2, 12, ARGB.color(ra, 0xFFFFFF));
            Component name = Component.literal(p.name());
            Text.left(g, font, name, 25.0F, y + 4.0F, Text.fit(font, name, 86.0F, 1.0F), ARGB.color(ra, main == null ? 0xFFFFFF : main.text));
            for (int c = 0; c < columns.size(); c++) {
                Action column = columns.get(c);
                int n = did(p, column);
                boolean first = n > 0 && people.stream().allMatch(o -> did(o, column) <= n);
                Component number = Component.literal(String.valueOf(n));
                Text.centered(g, font, number, start + c * step + step / 2.0F, y + 4.0F, 1.0F, ARGB.color(ra, n == 0 ? 0x77706A : first ? 0xFFE080 : 0xE0DCD4));
            }
            y += 18;
            i++;
        }
        y += 6;
        i = 0;
        for (Prize p : prizes) {
            float pop = Mth.clamp((t - 30.0F - i * 14.0F) / 6.0F, 0.0F, 1.0F);
            if (pop > 0.02F) {
                int pa = (int) (a * pop);
                Faces.draw(g, p.who.id(), 10, y, 11, ARGB.color(pa, 0xFFFFFF));
                Component line = Component.translatable("vincoli.finale." + p.key + (p.value.equals("1") ? ".uno" : ""), Component.literal(p.who.name()).withColor(0xFFFFFF), p.value);
                Text.left(g, font, line, 27.0F, y + 2.0F, Text.fit(font, line, w - 34.0F, 1.0F), ARGB.color(pa, 0xFFC890));
            }
            y += 15;
            i++;
        }
        g.pose().popMatrix();
    }

    private static int did(Net.Person p, Action a) {
        return p.work().size() > a.ordinal() ? p.work().get(a.ordinal()) : 0;
    }
}
