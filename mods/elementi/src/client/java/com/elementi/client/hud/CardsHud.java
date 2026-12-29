package com.elementi.client.hud;

import com.elementi.ModSounds;
import com.elementi.client.ClientGame;
import com.elementi.client.ElementiClient;
import com.elementi.client.Faces;
import com.elementi.client.Sounds;
import com.elementi.element.Element;
import com.elementi.element.Exclusive;
import com.elementi.element.Power;
import com.elementi.game.Match;
import com.elementi.net.Net;
import java.util.ArrayList;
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
import org.jspecify.annotations.Nullable;

/**
 * The cards: dealt face down, turned one at a time (one's own is the last), then one's own comes forward and says what it
 * can do, what it costs and what nobody else can do. In a swap they fly from one player to the next.
 */
public final class CardsHud {
    private CardsHud() {
    }

    // ---- the deal, in ticks (the first six land with the sound of the cards)
    private static final int LANDS = 22;
    private static final int LANDS_EACH = 3;
    private static final int FLIGHT = 9;
    private static final int TURN = 8;
    /** How long one's own card stays in front. */
    private static final int MINE = 190;
    /** In a swap somebody may be fighting: it leaves sooner. */
    private static final int MINE_SWAPPED = 115;
    private static final int LEAVE = 12;
    private static final int SWAP_ROW = 46;

    private static List<Net.Card> cards = List.of();
    private static final Map<UUID, Integer> BEFORE = new HashMap<>();
    private static boolean swap;
    private static boolean alone;
    private static int age = -1;
    private static @Nullable Element mine;
    private static String from = "";

    public static void reset() {
        age = -1;
        cards = List.of();
        mine = null;
    }

    public static void receive(Net.Cards c) {
        Minecraft mc = Minecraft.getInstance();
        BEFORE.clear();
        for (Net.Person p : ClientGame.people()) {
            BEFORE.put(p.id(), p.element());
        }
        swap = c.swap();
        alone = false;
        cards = new ArrayList<>(c.cards());
        mine = null;
        from = "";
        if (mc.player != null) {
            // one's own at the end: it is the last to be turned
            for (Net.Card k : c.cards()) {
                if (k.id().equals(mc.player.getUUID())) {
                    cards.remove(k);
                    cards.add(k);
                    mine = Element.byOrdinal(k.element());
                    from = k.from();
                }
            }
        }
        age = 0;
        FinalHud.hide();
        Sounds.ui(swap ? ModSounds.SWAP : ModSounds.CARDS, 1.0F, 1.0F);
    }

    /** Only one's own card (somebody who arrived late, or who was given an element by hand). */
    public static void mine(Element e) {
        cards = List.of();
        swap = false;
        alone = true;
        mine = e;
        from = "";
        age = 0;
        Sounds.ui(ModSounds.is(e), 1.0F, 1.0F);
    }

    /** When one's own card comes forward. */
    private static int front() {
        return alone ? 0 : swap ? SWAP_ROW : Match.FIRST_CARD + Match.EACH_CARD * cards.size() + Match.LAST_CARD;
    }

    private static int stays() {
        return swap ? MINE_SWAPPED : MINE;
    }

    /** The whole screen is for the cards (only while they are dealt: in a swap somebody may be fighting). */
    static boolean covers() {
        return age >= 0 && !swap && !alone && age < front();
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
        if (!swap && !alone) {
            for (int i = 0; i < cards.size(); i++) {
                if (age == Match.FIRST_CARD + Match.EACH_CARD * i) {
                    Sounds.ui(ModSounds.CARD, 1.0F, 1.0F);
                }
            }
        }
        if (!alone && age == front() && mine != null) {
            Sounds.ui(ModSounds.is(mine), 1.0F, 1.0F);
        }
        if (age > front() + (mine == null ? 20 : stays() + LEAVE)) {
            reset();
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
            if (swap) {
                swapping(g, font, t, 1.0F - out);
            } else {
                dealing(g, font, t, 1.0F - out);
            }
        }
        if (mine != null && t >= front) {
            own(g, font, t - front, mine);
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
        g.fill(0, 0, w, h, ARGB.color((int) (205 * dark), 0x0A, 0x0C, 0x12));
        int n = cards.size();
        float scale = Math.min(1.15F, Math.min((w - 30.0F) / (n * (Art.CARD_W + 12.0F)), h * 0.5F / Art.CARD_H));
        float step = (Art.CARD_W + 12.0F) * scale;
        float y = h * 0.47F;
        Component title = Component.translatable("elementi.carte.titolo");
        Text.centered(g, font, title, w / 2.0F, h * 0.08F, Text.fit(font, title, w - 40.0F, 2.0F), ARGB.color((int) (255 * dark), 0xFFFFFF));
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
            float squeeze = Math.abs(1.0F - 2.0F * flip);
            float pop = 1.0F + 0.12F * Mth.sin(flip * Mth.PI);
            Element e = Element.byOrdinal(c.element());
            card(g, font, face ? e : null, cx, cy, scale * pop, Math.max(0.04F, squeeze), turn, k);
            float under = Mth.clamp((t - land) / 6.0F, 0.0F, 1.0F) * k;
            if (under > 0.02F) {
                name(g, font, c, x, y + Art.CARD_H / 2.0F * scale + 6.0F, step - 6.0F, under, face ? e : null);
            }
        }
    }

    /** The face and the name under a card. */
    private static void name(GuiGraphicsExtractor g, Font font, Net.Card c, float x, float y, float width, float k, @Nullable Element e) {
        Component who = Component.literal(c.name());
        float s = Text.fit(font, who, width - 14.0F, 1.0F);
        float w = font.width(who) * s + 13.0F;
        Faces.draw(g, c.id(), Math.round(x - w / 2.0F), Math.round(y), 10, ARGB.white(k));
        Text.left(g, font, who, x - w / 2.0F + 13.0F, y + 1.0F + (1.0F - s) * 4.0F, s, ARGB.color((int) (255 * k), e == null ? 0xE0E0E0 : e.text));
    }

    /** One card, with its middle at x y; {@code e} = null shows the back. */
    private static void card(GuiGraphicsExtractor g, Font font, @Nullable Element e, float x, float y, float scale, float squeeze, float turn, float k) {
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().rotate(turn);
        g.pose().scale(scale * squeeze, scale);
        Art.draw(g, e == null ? Art.BACK : Art.card(e), -Art.CARD_W / 2.0F, -Art.CARD_H / 2.0F, Art.CARD_W, Art.CARD_H, 1.0F, ARGB.white(k));
        if (e != null) {
            Component name = e.title();
            Text.centered(g, font, name, 0.0F, 92.0F - Art.CARD_H / 2.0F, Text.fit(font, name, 60.0F, 1.0F), ARGB.white(k));
        }
        g.pose().popMatrix();
    }

    /** From hand to hand: everybody's card flies over to who gets it. */
    private static void swapping(GuiGraphicsExtractor g, Font font, float t, float k) {
        int w = g.guiWidth();
        int h = g.guiHeight();
        int n = cards.size();
        float in = Mth.clamp(t / 6.0F, 0.0F, 1.0F) * k;
        float scale = Math.min(0.62F, (w - 60.0F) / (n * (Art.CARD_W + 14.0F)));
        float step = (Art.CARD_W + 14.0F) * scale;
        float y = h * 0.3F;
        g.fill(0, Math.round(y - 62.0F * scale - 22.0F), w, Math.round(y + 62.0F * scale + 20.0F), ARGB.color((int) (150 * in), 0x0A, 0x0C, 0x12));
        Component title = Component.translatable("elementi.scambio.titolo");
        Text.centered(g, font, title, w / 2.0F, y - 60.0F * scale - 18.0F, 1.5F, ARGB.color((int) (255 * in), 0xFFE080));
        float go = Mth.clamp((t - 5.0F) / (Match.SWAP_AT - 5.0F), 0.0F, 1.0F);
        float s = go * go * (3.0F - 2.0F * go);
        for (int i = 0; i < n; i++) {
            Net.Card c = cards.get(i);
            float to = w / 2.0F + (i - (n - 1) / 2.0F) * step;
            float start = to;
            for (int j = 0; j < n; j++) {
                if (cards.get(j).name().equals(c.from())) {
                    start = w / 2.0F + (j - (n - 1) / 2.0F) * step;
                }
            }
            float x = Mth.lerp(s, start, to);
            float up = Mth.sin(s * Mth.PI) * (to > start ? -26.0F : 26.0F);
            card(g, font, Element.byOrdinal(c.element()), x, y + up, scale * (1.0F + 0.15F * Mth.sin(s * Mth.PI)), 1.0F, Mth.sin(s * Mth.PI) * (to > start ? 0.3F : -0.3F), in);
            name(g, font, c, to, y + Art.CARD_H / 2.0F * scale + 4.0F, step - 4.0F, in, t > Match.SWAP_AT ? Element.byOrdinal(c.element()) : null);
        }
    }

    // ------------------------------------------------------------------ one's own card

    private static void own(GuiGraphicsExtractor g, Font font, float t, Element e) {
        int w = g.guiWidth();
        int h = g.guiHeight();
        float in = ease(t / 9.0F);
        float leave = Mth.clamp((t - stays()) / LEAVE, 0.0F, 1.0F);
        float out = leave * leave;
        // big enough to be read, small enough to see the world around
        float base = Math.min(1.25F, h * 0.48F / Art.CARD_H);
        float panel = Math.min(210.0F, w * 0.46F);
        float full = Art.CARD_W * base + 12.0F + panel;
        float left = w / 2.0F - full / 2.0F;
        float cx = left + Art.CARD_W * base / 2.0F;
        float cy = h * 0.4F;
        float x = Mth.lerp(out, cx, w - 26.0F);
        float y = Mth.lerp(out, Mth.lerp(in, cy - 24.0F, cy), h - 26.0F);
        float scale = base * (0.75F + 0.25F * in) * (1.0F - 0.75F * out);
        float k = in * (1.0F - out);
        float glow = 0.5F + 0.5F * Mth.sin(t * 0.18F);
        if (k > 0.02F) {
            int px = Math.round(left + Art.CARD_W * base + 12.0F);
            int ph = 108;
            int py = Math.round(cy - ph / 2.0F);
            g.fill(px, py, px + Math.round(panel), py + ph, ARGB.color((int) (190 * k), 0x0E, 0x10, 0x16));
            g.outline(px, py, Math.round(panel), ph, ARGB.color((int) (255 * k), e.colour));
            Component you = Component.translatable("elementi.carte.sei", e.title());
            Text.left(g, font, you, px + 6.0F, py + 5.0F, Text.fit(font, you, panel - 12.0F, 1.5F), ARGB.white(k));
            Component sub = from.isEmpty() ? Component.translatable("elementi.dono." + e.id) : Component.translatable("elementi.scambio.era", from);
            Text.left(g, font, sub, px + 6.0F, py + 20.0F, Text.fit(font, sub, panel - 12.0F, 1.0F), ARGB.color((int) (255 * k), 0xC8D0D8));
            int row = py + 32;
            String key = ElementiClient.POWER.getTranslatedKeyMessage().getString().toUpperCase(java.util.Locale.ROOT);
            row = line(g, font, Art.power(Power.of(e, false)), 24, Component.literal(key + "  ").withColor(e.text).append(Component.translatable("elementi.potere." + Power.of(e, false).id).withColor(0xFFFFFF)),
                    px, row, panel, appear(t, 10) * k);
            row = line(g, font, Art.power(Power.of(e, true)), 24, Component.literal("⇧" + key + "  ").withColor(e.text).append(Component.translatable("elementi.potere." + Power.of(e, true).id).withColor(0xFFFFFF)),
                    px, row, panel, appear(t, 18) * k);
            if (net.minecraft.client.Minecraft.getInstance().player != null && priced(e)) {
                row = line(g, font, Art.price(e), 16, Component.translatable("elementi.prezzo." + e.id).withColor(0xFF9A8A), px, row, panel, appear(t, 28) * k);
            }
            line(g, font, Art.only(Exclusive.of(e)), 16, Component.translatable("elementi.solo." + e.id).withColor(0xFFE080), px, row, panel, appear(t, 38) * k);
        }
        card(g, font, e, x, y, scale * (1.0F + 0.012F * glow), 1.0F, (1.0F - in) * -0.2F, 1.0F - out * 0.6F);
    }

    private static boolean priced(Element e) {
        return ClientGame.state() == null || (ClientGame.state().prices() & 1 << e.ordinal()) != 0;
    }

    private static float appear(float t, float at) {
        return Mth.clamp((t - at) / 6.0F, 0.0F, 1.0F);
    }

    private static int line(GuiGraphicsExtractor g, Font font, net.minecraft.resources.Identifier icon, int size, Component text, int x, int y, float panel, float k) {
        if (k > 0.02F) {
            Art.draw(g, icon, x + 5.0F + (1.0F - k) * 8.0F, y, size, size, 16.0F / size, ARGB.white(k));
            float room = panel - 30.0F;
            float s = Text.fit(font, text, room, 1.0F);
            if (s < 0.72F) {
                // two lines rather than tiny letters
                List<net.minecraft.util.FormattedCharSequence> parts = font.split(text, (int) (room / 0.78F));
                g.pose().pushMatrix();
                g.pose().translate(x + 26.0F, y + (parts.size() > 1 ? 0.5F : 4.0F));
                g.pose().scale(0.78F, 0.78F);
                for (int i = 0; i < Math.min(2, parts.size()); i++) {
                    g.text(font, parts.get(i), 0, i * 10, ARGB.white(k));
                }
                g.pose().popMatrix();
            } else {
                Text.left(g, font, text, x + 26.0F, y + 4.0F + (1.0F - s) * 4.0F, s, ARGB.white(k));
            }
        }
        return y + 18;
    }
}
