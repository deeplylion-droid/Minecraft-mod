package com.vincoli.client.hud;

import com.vincoli.ModSounds;
import com.vincoli.client.ClientGame;
import com.vincoli.client.Faces;
import com.vincoli.client.NameTags;
import com.vincoli.client.Sounds;
import com.vincoli.client.fx.HatFlight;
import com.vincoli.game.Match;
import com.vincoli.net.Net;
import com.vincoli.vincolo.Vincolo;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.ARGB;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;

/**
 * "Wanted" posters: dealt face down, turned one at a time (one's own is the last), then one's own comes forward and says
 * what one can do and whom to call for the rest. In a change they pass from hand to hand (or are drawn again).
 */
public final class CardsHud {
    private CardsHud() {
    }

    // ---- the deal, in ticks
    private static final int LANDS = 22;
    private static final int LANDS_EACH = 3;
    private static final int FLIGHT = 9;
    private static final int TURN = 8;
    /** How long one's own card stays in front. */
    private static final int MINE = 150;
    /** In a change somebody may be fighting: it leaves sooner (still three seconds and a half). */
    private static final int MINE_CHANGED = 80;
    private static final int LEAVE = 12;
    /** In a change the row of cards stays until here. */
    private static final int ROW = 54;

    private static List<Net.Card> cards = List.of();
    private static final Map<UUID, Integer> BEFORE = new HashMap<>();
    private static boolean change;
    private static boolean alone;
    private static int age = -1;
    private static int mine;
    private static String from = "";
    private static List<Net.Card> others = List.of();

    public static void reset() {
        age = -1;
        cards = List.of();
        mine = 0;
        HatFlight.reset();
    }

    public static void receive(Net.Cards c) {
        Minecraft mc = Minecraft.getInstance();
        BEFORE.clear();
        for (Net.Person p : ClientGame.people()) {
            BEFORE.put(p.id(), p.mask());
        }
        change = c.change();
        alone = false;
        cards = new ArrayList<>(c.cards());
        mine = 0;
        from = "";
        if (mc.player != null) {
            // one's own at the end: it is the last to be turned
            for (Net.Card k : c.cards()) {
                if (k.id().equals(mc.player.getUUID())) {
                    cards.remove(k);
                    cards.add(k);
                    mine = k.mask();
                    from = k.from();
                }
            }
        }
        others = List.copyOf(cards);
        age = 0;
        FinalHud.hide();
        Sounds.ui(ModSounds.CHANGE, 1.0F, 1.0F);
        if (change) {
            HatFlight.start(c.cards());
        }
    }

    /** Only one's own card (somebody who arrived late, or who was given something by hand). */
    public static void mine(int mask) {
        cards = List.of();
        change = true;
        alone = true;
        mine = mask;
        from = "";
        List<Net.Card> rest = new ArrayList<>();
        for (Net.Person p : ClientGame.people()) {
            rest.add(new Net.Card(p.id(), p.name(), p.mask(), ""));
        }
        others = rest;
        age = 0;
        Sounds.ui(ModSounds.HAT, 1.0F, 1.0F);
    }

    /** When one's own card comes forward. */
    private static int front() {
        return alone ? 0 : change ? ROW : Match.FIRST_CARD + Match.EACH_CARD * cards.size() + Match.LAST_CARD;
    }

    private static int stays() {
        return change ? MINE_CHANGED : MINE;
    }

    /** The whole screen is for the cards (only while they are dealt: in a change somebody may be fighting). */
    static boolean covers() {
        return age >= 0 && !change && age < front();
    }

    static void tick() {
        if (age < 0) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.isPaused()) {
            return;
        }
        age++;
        if (!change) {
            for (int i = 0; i < cards.size(); i++) {
                if (age == Match.FIRST_CARD + Match.EACH_CARD * i) {
                    Sounds.ui(ModSounds.HAT, 0.95F + 0.05F * i, 0.9F);
                }
            }
        }
        if (age > front() + (mine == 0 ? 20 : stays() + LEAVE)) {
            age = -1;
            cards = List.of();
            mine = 0;
        }
    }

    static void draw(GuiGraphicsExtractor g, float partial) {
        if (age < 0) {
            return;
        }
        Font font = Minecraft.getInstance().font;
        float t = age + partial;
        int front = front();
        if (!alone && t < front + 10) {
            float out = Mth.clamp((t - front) / 10.0F, 0.0F, 1.0F);
            if (change) {
                changing(g, font, t, 1.0F - out);
            } else {
                dealing(g, font, t, 1.0F - out);
            }
        }
        if (mine != 0 && t >= front) {
            own(g, font, t - front);
        }
    }

    // ------------------------------------------------------------------ the table

    private static float ease(float t) {
        float k = Mth.clamp(t, 0.0F, 1.0F);
        return 1.0F - (1.0F - k) * (1.0F - k) * (1.0F - k);
    }

    private static void dealing(GuiGraphicsExtractor g, Font font, float t, float k) {
        int w = g.guiWidth();
        int h = g.guiHeight();
        float dark = Mth.clamp(t / 8.0F, 0.0F, 1.0F) * k;
        g.fill(0, 0, w, h, ARGB.color((int) (210 * dark), 0x12, 0x0C, 0x08));
        int n = cards.size();
        float scale = Math.min(1.15F, Math.min((w - 30.0F) / (n * (Art.CARD_W + 14.0F)), h * 0.5F / Art.CARD_H));
        float step = (Art.CARD_W + 14.0F) * scale;
        float y = h * 0.47F;
        boolean jobs = cards.stream().anyMatch(c -> (c.mask() & Vincolo.JOBS) != 0);
        Component title = Component.translatable(jobs ? "vincoli.carte.titolo" : "vincoli.carte.titolo.caso");
        Text.centered(g, font, title, w / 2.0F, h * 0.08F, Text.fit(font, title, w - 40.0F, 2.0F), ARGB.color((int) (255 * dark), 0xFFE9C0));
        for (int i = 0; i < n; i++) {
            Net.Card c = cards.get(i);
            float x = w / 2.0F + (i - (n - 1) / 2.0F) * step;
            float land = LANDS + LANDS_EACH * Math.min(i, 5);
            float f = ease((t - land + FLIGHT) / FLIGHT);
            float cx = Mth.lerp(f, w / 2.0F, x);
            float cy = Mth.lerp(f, h + 70.0F, y);
            float turn = (1.0F - f) * (i - n / 2.0F) * 0.35F;
            float flip = Mth.clamp((t - Match.FIRST_CARD - Match.EACH_CARD * i) / TURN, 0.0F, 1.0F);
            boolean face = flip > 0.5F;
            float pop = 1.0F + 0.12F * Mth.sin(flip * Mth.PI);
            card(g, font, face ? c.mask() : 0, cx, cy, scale * pop, Math.max(0.04F, Math.abs(1.0F - 2.0F * flip)), turn, k);
            float under = Mth.clamp((t - land) / 6.0F, 0.0F, 1.0F) * k;
            if (under > 0.02F) {
                name(g, font, c, x, y + Art.CARD_H / 2.0F * scale + 6.0F, step - 6.0F, under, face ? c.mask() : 0);
            }
        }
    }

    /** The face and the name under a card. */
    private static void name(GuiGraphicsExtractor g, Font font, Net.Card c, float x, float y, float width, float k, int mask) {
        Component who = Component.literal(c.name());
        float s = Text.fit(font, who, width - 14.0F, 1.0F);
        float w = font.width(who) * s + 13.0F;
        List<Vincolo> has = Vincolo.list(mask);
        Faces.draw(g, c.id(), Math.round(x - w / 2.0F), Math.round(y), 10, ARGB.white(k));
        Text.left(g, font, who, x - w / 2.0F + 13.0F, y + 1.0F + (1.0F - s) * 4.0F, s, ARGB.color((int) (255 * k), has.isEmpty() ? 0xE0E0E0 : has.get(0).text));
    }

    /** One poster with its middle at x y ({@code mask} = 0 shows the back); who has more than one has them one behind the other. */
    private static void card(GuiGraphicsExtractor g, Font font, int mask, float x, float y, float scale, float squeeze, float turn, float k) {
        List<Vincolo> all = Vincolo.list(mask);
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().rotate(turn);
        g.pose().scale(scale * squeeze, scale);
        if (all.isEmpty()) {
            Art.draw(g, Art.BACK, -Art.CARD_W / 2.0F, -Art.CARD_H / 2.0F, Art.CARD_W, Art.CARD_H, 1.0F, ARGB.white(k));
        }
        int n = all.size();
        for (int i = n - 1; i >= 0; i--) {
            // the first in front, a little lower and to the left
            float off = i - (n - 1) / 2.0F;
            g.pose().pushMatrix();
            g.pose().translate(off * 17.0F, -off * 13.0F);
            g.pose().rotate(off * 0.12F);
            if (n > 1) {
                g.pose().scale(0.88F, 0.88F);
            }
            one(g, font, all.get(i), k);
            g.pose().popMatrix();
        }
        g.pose().popMatrix();
    }

    private static void one(GuiGraphicsExtractor g, Font font, Vincolo v, float k) {
        float left = -Art.CARD_W / 2.0F;
        float top = -Art.CARD_H / 2.0F;
        Art.draw(g, Art.card(v), left, top, Art.CARD_W, Art.CARD_H, 1.0F, ARGB.white(k));
        if (!v.isJob()) {
            // the frame of the poster with the constraint on its own colour
            int x0 = (int) left + 8;
            int y0 = (int) top + 8;
            int a = (int) (255 * k);
            g.fillGradient(x0, y0, x0 + 64, y0 + 76, ARGB.color(a, ARGB.srgbLerp(0.3F, v.colour, 0xFFFFFF)), ARGB.color(a, ARGB.srgbLerp(0.55F, v.colour, 0x101018)));
            g.outline(x0, y0, 64, 76, ARGB.color((int) (110 * k), 0x20, 0x14, 0x0C));
            Component head = Component.translatable("vincoli.carte.tocca");
            Text.centered(g, font, head, 0.0F, top + 12.0F, Text.fit(font, head, 58.0F, 0.9F), ARGB.color(a, 0xFFF3D0));
            Art.icon(g, v, -24.0F, top + 26.0F, 48.0F, ARGB.white(k));
        }
        Component name = Component.literal(v.title().getString());
        float s = Text.fit(font, name, 60.0F, 1.0F);
        Text.centered(g, font, name, 0.0F, top + 92.0F + (1.0F - s) * 4.0F, s, ARGB.color((int) (255 * k), 0xFFF3D0));
    }

    /** From hand to hand: everybody's poster flies over to who gets it; drawn at random they turn over where they are. */
    private static void changing(GuiGraphicsExtractor g, Font font, float t, float k) {
        int w = g.guiWidth();
        int h = g.guiHeight();
        int n = cards.size();
        float in = Mth.clamp(t / 6.0F, 0.0F, 1.0F) * k;
        float scale = Math.min(0.66F, (w - 60.0F) / (n * (Art.CARD_W + 18.0F)));
        float step = (Art.CARD_W + 18.0F) * scale;
        float y = h * 0.31F;
        g.fill(0, Math.round(y - 62.0F * scale - 22.0F), w, Math.round(y + 62.0F * scale + 20.0F), ARGB.color((int) (165 * in), 0x12, 0x0C, 0x08));
        Component title = Component.translatable("vincoli.cambio.titolo");
        Text.centered(g, font, title, w / 2.0F, y - 60.0F * scale - 18.0F, 1.6F, ARGB.color((int) (255 * in), 0xFFE080));
        float go = Mth.clamp((t - Match.HATS_FLY) / (Match.CHANGE_AT - Match.HATS_FLY), 0.0F, 1.0F);
        float s = go * go * (3.0F - 2.0F * go);
        for (int i = 0; i < n; i++) {
            Net.Card c = cards.get(i);
            float to = w / 2.0F + (i - (n - 1) / 2.0F) * step;
            boolean landed = t > Match.CHANGE_AT;
            if (c.from().isEmpty()) {
                // drawn again: over on its back, and up again with the new one
                float flip = Mth.clamp((t - Match.HATS_FLY - 2.0F * i) / 12.0F, 0.0F, 1.0F);
                boolean fresh = flip > 0.5F;
                card(g, font, fresh ? c.mask() : BEFORE.getOrDefault(c.id(), 0), to, y, scale * (1.0F + 0.15F * Mth.sin(flip * Mth.PI)), Math.max(0.04F, Math.abs(1.0F - 2.0F * flip)), 0.0F, in);
                name(g, font, c, to, y + Art.CARD_H / 2.0F * scale + 4.0F, step - 4.0F, in, fresh ? c.mask() : 0);
                continue;
            }
            float start = to;
            for (int j = 0; j < n; j++) {
                if (cards.get(j).name().equals(c.from())) {
                    start = w / 2.0F + (j - (n - 1) / 2.0F) * step;
                }
            }
            float x = Mth.lerp(s, start, to);
            float up = Mth.sin(s * Mth.PI) * (to > start ? -26.0F : 26.0F);
            card(g, font, c.mask(), x, y + up, scale * (1.0F + 0.15F * Mth.sin(s * Mth.PI)), 1.0F, Mth.sin(s * Mth.PI) * (to > start ? 0.3F : -0.3F), in);
            name(g, font, c, to, y + Art.CARD_H / 2.0F * scale + 4.0F, step - 4.0F, in, landed ? c.mask() : 0);
        }
    }

    // ------------------------------------------------------------------ one's own card

    private static void own(GuiGraphicsExtractor g, Font font, float t) {
        int w = g.guiWidth();
        int h = g.guiHeight();
        float in = ease(t / 9.0F);
        float leave = Mth.clamp((t - stays()) / LEAVE, 0.0F, 1.0F);
        float out = leave * leave;
        // big enough to be read, small enough to see the world around
        float base = Math.min(1.25F, h * 0.48F / Art.CARD_H);
        float panel = Math.min(216.0F, w * 0.47F);
        float full = Art.CARD_W * base + 14.0F + panel;
        float left = w / 2.0F - full / 2.0F;
        float cx = left + Art.CARD_W * base / 2.0F;
        float cy = h * 0.4F;
        // it goes where its chip is, above the hotbar
        float x = Mth.lerp(out, cx, w / 2.0F);
        float y = Mth.lerp(out, Mth.lerp(in, cy - 24.0F, cy), h - RoleHud.UP + 8.0F);
        float scale = base * (0.75F + 0.25F * in) * (1.0F - 0.8F * out);
        float k = in * (1.0F - out);
        if (k > 0.02F) {
            List<Vincolo> all = Vincolo.list(mine);
            List<Row> rows = rows(font, all, panel - 14.0F);
            int ph = 24;
            for (Row r : rows) {
                ph += r.high;
            }
            int px = Math.round(left + Art.CARD_W * base + 14.0F);
            int py = Math.round(cy - ph / 2.0F);
            g.fill(px, py, px + Math.round(panel), py + ph, ARGB.color((int) (200 * k), 0x14, 0x10, 0x0E));
            g.outline(px, py, Math.round(panel), ph, ARGB.color((int) (255 * k), all.get(0).colour));
            boolean jobs = (mine & Vincolo.JOBS) != 0;
            Component you = Component.translatable(jobs ? "vincoli.carte.sei" : "vincoli.carte.hai", NameTags.titles(mine));
            Text.left(g, font, you, px + 7.0F, py + 6.0F, Text.fit(font, you, panel - 14.0F, 1.5F), ARGB.white(k));
            int row = py + 21;
            for (int i = 0; i < rows.size(); i++) {
                Row r = rows.get(i);
                float a = Mth.clamp((t - 8.0F - 4.0F * i) / 6.0F, 0.0F, 1.0F) * k;
                if (a > 0.02F) {
                    float dx = px + 7.0F + (1.0F - a) * 6.0F;
                    g.pose().pushMatrix();
                    g.pose().translate(dx, row);
                    g.pose().scale(r.scale, r.scale);
                    g.text(font, r.text, 0, 0, ARGB.color((int) (255 * a), r.colour));
                    g.pose().popMatrix();
                }
                row += r.high;
            }
        }
        float glow = 0.5F + 0.5F * Mth.sin(t * 0.18F);
        card(g, font, mine, x, y, scale * (1.0F + 0.012F * glow), 1.0F, (1.0F - in) * -0.2F, 1.0F - out * 0.6F);
    }

    private record Row(FormattedCharSequence text, float scale, int colour, int high) {
    }

    /** What one can do, a joke, and whom to call for the rest. */
    private static List<Row> rows(Font font, List<Vincolo> all, float width) {
        List<Row> rows = new ArrayList<>();
        for (Vincolo v : all) {
            Component rule = v == Vincolo.LEGATI ? Component.translatable("vincoli.regola.legati", Math.round(ClientGame.rope())) : Component.translatable("vincoli.regola." + v.id);
            wrap(rows, font, rule, width, 1.0F, 0xFFFFFF, 10, 0);
            wrap(rows, font, Component.translatable("vincoli.battuta." + v.id).withStyle(ChatFormatting.ITALIC), width, 0.85F, 0xC8BCA8, 9, 3);
        }
        if (!from.isEmpty()) {
            wrap(rows, font, Component.translatable("vincoli.cambio.era", from), width, 0.85F, 0xFFD890, 9, 3);
        }
        Minecraft mc = Minecraft.getInstance();
        if ((mine & Vincolo.JOBS) != 0 && mc.player != null) {
            // the trades of the others: whom to call
            for (Net.Card c : others) {
                int jobs = c.mask() & Vincolo.JOBS & ~mine;
                if (!c.id().equals(mc.player.getUUID()) && jobs != 0) {
                    List<Vincolo> his = Vincolo.list(jobs);
                    MutableComponent does = Component.empty().withColor(0xD8D8D8);
                    for (int i = 0; i < his.size(); i++) {
                        does.append(i == 0 ? " " : " e ").append(Component.translatable("vincoli.chiama." + his.get(i).id));
                    }
                    MutableComponent line = Component.empty().append(Vincolo.glyphs(jobs)).append(" ").append(Component.literal(c.name()).withColor(his.get(0).text)).append(does);
                    rows.add(new Row(line.getVisualOrderText(), Text.fit(font, line, width, 0.9F), 0xFFFFFF, 11));
                }
            }
        }
        return rows;
    }

    private static void wrap(List<Row> rows, Font font, Component text, float width, float scale, int colour, int high, int after) {
        List<FormattedCharSequence> lines = font.split(text, (int) (width / scale));
        for (int i = 0; i < lines.size(); i++) {
            rows.add(new Row(lines.get(i), scale, colour, high + (i == lines.size() - 1 ? after : 0)));
        }
    }
}
