package com.elementi.client.hud;

import com.elementi.client.ClientGame;
import com.elementi.client.Faces;
import com.elementi.element.Element;
import com.elementi.net.Net;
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

/** The dragon is dead: who was what, and the prizes. */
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

    /** The panel says who was what: the list in the corner steps aside. */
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
        for (Prize p : new Prize[]{prize("drago", Net.Person::dragon), prize("poteri", Net.Person::powers), prize("testardo", Net.Person::denied),
                prize("martire", p -> p.pain() / 2.0), prize("morti", Net.Person::deaths)}) {
            if (p != null) {
                prizes.add(p);
            }
        }
        int w = 292;
        int h = 30 + people.size() * 22 + 8 + prizes.size() * 15 + 5;
        float scale = Math.min(1.0F, Math.min((g.guiHeight() - 12.0F) / h, (g.guiWidth() - 12.0F) / w));
        g.pose().pushMatrix();
        g.pose().translate(g.guiWidth() / 2.0F - w * scale / 2.0F, g.guiHeight() / 2.0F - h * scale / 2.0F + (1.0F - k) * 24.0F);
        g.pose().scale(scale, scale);
        int a = (int) (255 * k);
        g.fill(0, 0, w, h, ARGB.color((int) (232 * k), 0x12, 0x14, 0x1A));
        g.outline(0, 0, w, h, ARGB.color(a, 0x8A8A94));
        g.outline(1, 1, w - 2, h - 2, ARGB.color((int) (120 * k), 0x3A3A44));
        Component title = Component.translatable("elementi.finale.titolo", ClientGame.clock(ClientGame.state() == null ? 0 : ClientGame.state().elapsed()));
        Text.centered(g, font, title, w / 2.0F, 8.0F, 1.4F, ARGB.color(a, 0xFFD24A));
        int y = 30;
        int i = 0;
        for (Net.Person p : people) {
            Element e = Element.byOrdinal(p.element());
            if (e == null) {
                continue;
            }
            float slide = Mth.clamp((t - i * 5.0F - 4.0F) / 8.0F, 0.0F, 1.0F);
            int ra = (int) (a * slide);
            g.fill(5, y, w - 5, y + 20, ARGB.color((int) (70 * k * slide), e.colour));
            Art.draw(g, Art.symbol(e), 7.0F, y + 1.0F, 32, 32, 18.0F / 32.0F, ARGB.color(ra, 0xFFFFFF));
            Faces.draw(g, p.id(), 29, y + 3, 14, ARGB.color(ra, 0xFFFFFF));
            Component name = Component.literal(p.name()).withColor(e.text);
            Text.left(g, font, name, 48.0F, y + 6.0F, Text.fit(font, name, 92.0F, 1.0F), ARGB.color(ra, 0xFFFFFF));
            Component right = Component.translatable("elementi.finale.riga", p.powers(), p.exclusives());
            Text.left(g, font, right, 146.0F, y + 6.0F, Text.fit(font, right, w - 153.0F, 1.0F), ARGB.color(ra, 0xC8C8D0));
            y += 22;
            i++;
        }
        y += 6;
        i = 0;
        for (Prize p : prizes) {
            float pop = Mth.clamp((t - 30.0F - i * 14.0F) / 6.0F, 0.0F, 1.0F);
            if (pop > 0.02F) {
                int pa = (int) (a * pop);
                Faces.draw(g, p.who.id(), 10, y, 11, ARGB.color(pa, 0xFFFFFF));
                Element e = Element.byOrdinal(p.who.element());
                Component line = Component.translatable("elementi.finale." + p.key + (p.value.equals("1") ? ".uno" : ""), Component.literal(p.who.name()).withColor(e == null ? 0xFFFFFF : e.text), p.value);
                Text.left(g, font, line, 27.0F, y + 2.0F, Text.fit(font, line, w - 34.0F, 1.0F), ARGB.color(pa, 0xFFC890));
            }
            y += 15;
            i++;
        }
        g.pose().popMatrix();
    }
}
