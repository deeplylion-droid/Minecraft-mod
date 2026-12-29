package com.elementi.client.hud;

import com.elementi.Elementi;
import com.elementi.ModSounds;
import com.elementi.client.ClientGame;
import com.elementi.client.Sounds;
import com.elementi.client.fx.Shake;
import com.elementi.element.Element;
import com.elementi.element.Exclusive;
import com.elementi.game.MatchData;
import com.elementi.net.Fx;
import com.elementi.net.Net;
import com.elementi.rule.Rules;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;

/** The words on the screen: the big titles, "you cannot", the strip when somebody did what only he can do. */
public final class Titles {
    private Titles() {
    }

    private record Title(Component text, Component under, Identifier icon, int size, int colour, int ticks, long at) {
    }

    private record News(Component text, Exclusive what, long at) {
    }

    private record Cannot(Exclusive what, Component under, long at) {
    }

    private static final int CANNOT_TICKS = 46;
    private static final int NEWS_TICKS = 90;

    private static @Nullable Title title;
    private static final Deque<News> NEWS = new ArrayDeque<>();
    private static @Nullable Cannot cannot;
    private static long pricedAt = Long.MIN_VALUE / 2;
    private static int counted = -1;

    public static void reset() {
        title = null;
        NEWS.clear();
        cannot = null;
        pricedAt = Long.MIN_VALUE / 2;
    }

    private static long now() {
        Minecraft mc = Minecraft.getInstance();
        return mc.level == null ? 0L : mc.level.getGameTime();
    }

    private static void show(Component text, Component under, Identifier icon, int size, int colour, int ticks) {
        title = new Title(text, under, icon, size, colour, ticks, now());
    }

    private static void line(Component text) {
        LocalPlayer p = Minecraft.getInstance().player;
        if (p != null) {
            p.sendOverlayMessage(text);
        }
    }

    // ------------------------------------------------------------------ you cannot

    /** The client itself stopped its player: say it, and let the server know (once a second). */
    public static void cannot(Exclusive x) {
        long now = now();
        if (cannot != null && now - cannot.at < 20 && now >= cannot.at) {
            return;
        }
        List<String> who = new ArrayList<>();
        for (Net.Person p : ClientGame.people()) {
            if (p.element() == x.element.ordinal() && p.online()) {
                who.add(p.name());
            }
        }
        // the sound comes from the server: who is near hears it too
        cannot(x, String.join(" e ", who));
        if (ClientPlayNetworking.canSend(Net.Tried.TYPE)) {
            ClientPlayNetworking.send(new Net.Tried(x.ordinal()));
        }
    }

    private static void cannot(Exclusive x, String who) {
        Component under = who.isEmpty() ? Component.translatable("elementi.non_puoi.nessuno", x.element.title())
                : Component.translatable("elementi.non_puoi.chiama", x.element.title(), Component.literal(who).withColor(x.element.text));
        cannot = new Cannot(x, under, now());
        Shake.start(0.25F, 5);
    }

    // ------------------------------------------------------------------ what happens

    public static void event(Net.Event e) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer me = mc.player;
        if (me == null || mc.level == null) {
            return;
        }
        Element element = Element.byOrdinal(e.a());
        switch (e.kind()) {
            case Fx.START -> FinalHud.hide();
            case Fx.STOPPED -> {
                CardsHud.reset();
                FinalHud.hide();
                reset();
                show(Component.translatable("elementi.titolo.fine"), Component.empty(), Art.LOCK, 16, 0xFFC8C8C8, 50);
            }
            case Fx.PAUSED -> show(Component.translatable(e.a() == 1 ? "elementi.titolo.pausa" : "elementi.titolo.riprende"), Component.empty(), Art.LOCK, 16, 0xFFFFE080, 40);
            case Fx.CANNOT -> {
                Exclusive x = Exclusive.byOrdinal(e.a());
                if (x != null && (cannot == null || now() - cannot.at >= 20 || cannot.what != x)) {
                    cannot(x, e.b() == 1 ? "" : e.text());
                }
            }
            case Fx.DONE -> {
                Exclusive x = Exclusive.byOrdinal(e.a());
                if (x != null) {
                    NEWS.add(new News(Component.translatable("elementi.fatto." + x.element.id, Component.literal(e.text()).withColor(x.element.text)), x, NEWS.isEmpty() ? now() : -1L));
                }
            }
            case Fx.PRICE -> {
                if (element != null) {
                    ScreenFx.price(element);
                    Shake.start(0.3F, 5);
                    if (now() - pricedAt > 80 || now() < pricedAt) {
                        pricedAt = now();
                        line(Component.translatable("elementi.ora." + element.id).withColor(0xFF8A7A));
                    }
                }
            }
            case Fx.NO -> line(Component.translatable("elementi.no." + e.a()).withColor(0xFFC0A0));
            case Fx.RELIC -> {
                if (element != null) {
                    boolean mine = e.text().equals(me.getGameProfile().name());
                    show(Component.translatable("item.elementi.reliquia_" + element.id).withColor(element.text), mine ? Component.translatable("elementi.reliquia.tua", Component.translatable("elementi.solo." + element.id))
                            : Component.translatable("elementi.reliquia.sua", e.text()), Elementi.id("textures/item/reliquia_" + element.id + ".png"), 16, 0xFF000000 | element.colour, 110);
                }
            }
            case Fx.VICTORY -> {
                show(Component.translatable("elementi.titolo.vittoria"), Component.translatable("elementi.titolo.vittoria.sotto", ClientGame.clock(e.a() * 20L)), Art.symbol(ClientGame.mine() == null ? Element.FUOCO
                        : ClientGame.mine()), 32, 0xFFFFD24A, 110);
                FinalHud.show(104);
            }
            case Fx.LATE -> {
                if (element != null) {
                    CardsHud.mine(element);
                } else {
                    show(Component.translatable("elementi.titolo.tardi"), Component.translatable("elementi.titolo.tardi.guarda"), Art.LOCK, 16, 0xFFFFE080, 90);
                }
            }
            case Fx.DRAGON -> {
                show(Component.translatable("elementi.titolo.drago"), Component.translatable("elementi.titolo.drago.sotto", e.text()), Art.only(Exclusive.DRAGON), 16, 0xFF000000 | Element.PUZZA.colour, 90);
                Sounds.ui(net.minecraft.sounds.SoundEvents.ENDER_DRAGON_GROWL, 1.2F, 0.8F);
            }
            case Fx.FRIEND -> {
                if (element != null) {
                    line(Component.translatable("elementi.amico." + element.id, Component.literal(e.text()).withColor(element.text)).withColor(0xFFF0C8));
                    if (element == Element.PUZZA) {
                        ScreenFx.price(element);
                    }
                }
            }
            default -> {
            }
        }
    }

    // ------------------------------------------------------------------ drawing

    /** Seconds to the swap, in the last ten; -1 = not now. */
    private static int seconds() {
        int next = ClientGame.next();
        return ClientGame.phase() == MatchData.Phase.RUNNING && !ClientGame.paused() && next > 0 && next <= 200 ? (next + 19) / 20 : -1;
    }

    static void tick() {
        long now = now();
        int s = seconds();
        if (s != counted) {
            counted = s;
            if (s > 0) {
                Sounds.ui(ModSounds.COUNT, s % 2 == 0 ? 1.0F : 0.85F, s <= 3 ? 1.0F : 0.6F);
            }
        }
        if (title != null && (now - title.at > title.ticks || now < title.at)) {
            title = null;
        }
        if (cannot != null && (now - cannot.at > CANNOT_TICKS || now < cannot.at)) {
            cannot = null;
        }
        News first = NEWS.peek();
        if (first != null && (now - first.at > NEWS_TICKS || now < first.at)) {
            NEWS.poll();
            News next = NEWS.poll();
            if (next != null) {
                NEWS.addFirst(new News(next.text, next.what, now));
            }
        }
    }

    static void draw(GuiGraphicsExtractor g, float partial) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        float now = now() + partial;
        Font font = mc.font;
        News news = NEWS.peek();
        if (news != null) {
            news(g, font, news, now - news.at);
        }
        if (title != null) {
            title(g, font, title, now - title.at);
        }
        if (cannot != null) {
            cannot(g, font, cannot, now - cannot.at);
        }
        if (title == null && seconds() > 0) {
            countdown(g, font, seconds(), ClientGame.next() - partial);
        }
    }

    /** The elements are about to pass from hand to hand. */
    private static void countdown(GuiGraphicsExtractor g, Font font, int s, float left) {
        float into = 1.0F - (left / 20.0F - (s - 1));
        float pop = 1.0F + 0.5F * Mth.clamp(1.0F - into * 4.0F, 0.0F, 1.0F);
        int mid = g.guiWidth() / 2;
        float y = g.guiHeight() * 0.24F;
        int colour = s <= 3 ? 0xFFFF5040 : 0xFFFFE080;
        Component head = Component.empty().append(Element.icon(Element.SWAP, 0xFFE080)).append(" ").append(Component.translatable("elementi.scambio.tra"));
        Text.centered(g, font, head, mid, y - 14.0F, 1.0F, 0xFFFFFFFF);
        Text.centered(g, font, Component.literal(String.valueOf(s)), mid, y - 8.0F * (pop - 1.0F), 3.0F * pop, colour);
    }

    private static void title(GuiGraphicsExtractor g, Font font, Title t, float age) {
        float in = Mth.clamp(age / 6.0F, 0.0F, 1.0F);
        float k = Math.min(in, Mth.clamp((t.ticks - age) / 10.0F, 0.0F, 1.0F));
        if (k < 0.03F) {
            return;
        }
        int mid = g.guiWidth() / 2;
        float y = g.guiHeight() * 0.27F;
        float pop = 1.0F + (1.0F - in) * 0.5F;
        float size = 40.0F * pop;
        Art.draw(g, t.icon, mid - size / 2.0F, y - 46.0F - (size - 40.0F) / 2.0F, t.size, t.size, size / t.size, ARGB.white(k));
        float scale = Text.fit(font, t.text, g.guiWidth() - 30.0F, 2.6F) * pop;
        Text.centered(g, font, t.text, mid, y, scale, ARGB.color((int) (255 * k), t.colour));
        if (!t.under.getString().isEmpty()) {
            Text.centered(g, font, t.under, mid, y + 9.0F * scale + 4.0F, Text.fit(font, t.under, g.guiWidth() - 20.0F, 1.25F), ARGB.color((int) (255 * k), 0xFFFFFF));
        }
    }

    /** Above the hotbar: the sign that forbids over what he wanted to do, and whom to call. */
    private static void cannot(GuiGraphicsExtractor g, Font font, Cannot c, float age) {
        float in = Mth.clamp(age / 3.0F, 0.0F, 1.0F);
        float k = Math.min(in, Mth.clamp((CANNOT_TICKS - age) / 8.0F, 0.0F, 1.0F));
        if (k < 0.03F) {
            return;
        }
        float shake = age < 9.0F ? Mth.sin(age * 2.6F) * 5.0F * (1.0F - age / 9.0F) : 0.0F;
        float mid = g.guiWidth() / 2.0F + shake;
        float y = g.guiHeight() - 104.0F;
        Component head = Component.translatable("elementi.non_puoi");
        float hw = font.width(head) * 1.7F;
        float uw = font.width(c.under) * Text.fit(font, c.under, g.guiWidth() - 90.0F, 1.0F);
        float w = Math.max(hw, uw) + 42.0F;
        float x = mid - w / 2.0F;
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.fill(0, 0, Math.round(w), 36, ARGB.color((int) (200 * k), 0x1A, 0x08, 0x0A));
        g.outline(0, 0, Math.round(w), 36, ARGB.color((int) (255 * k), 0xE03030));
        Art.draw(g, Art.only(c.what), 7.0F, 6.0F, 16, 16, 1.5F, ARGB.white(k));
        Art.draw(g, Art.NO, 3.0F, 2.0F, 32, 32, 1.0F, ARGB.white(k * (0.75F + 0.25F * Mth.sin(age * 0.7F))));
        Text.left(g, font, head, 38.0F, 4.0F, 1.7F, ARGB.color((int) (255 * k), 0xFF6050));
        Text.left(g, font, c.under, 38.0F, 23.0F, Text.fit(font, c.under, g.guiWidth() - 90.0F, 1.0F), ARGB.white(k));
        g.pose().popMatrix();
    }

    private static void news(GuiGraphicsExtractor g, Font font, News n, float age) {
        float k = Math.min(Mth.clamp(age / 6.0F, 0.0F, 1.0F), Mth.clamp((NEWS_TICKS - age) / 8.0F, 0.0F, 1.0F));
        int w = font.width(n.text) + 32;
        float x = g.guiWidth() / 2.0F - w / 2.0F;
        float y = -24.0F + 80.0F * k * (2.0F - k);
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.fill(0, 0, w, 20, 0xD0141418);
        g.outline(0, 0, w, 20, 0xFF000000 | n.what.element.colour);
        Art.draw(g, Art.only(n.what), 4.0F, 2.0F, 16, 16, 1.0F, 0xFFFFFFFF);
        g.text(font, n.text, 25, 6, 0xFFFFFFFF);
        g.pose().popMatrix();
    }

    /** Is this exclusive in force for this client now? (for the guide) */
    public static boolean locked(Exclusive x) {
        return (Rules.clientLocks & x.bit()) != 0;
    }
}
