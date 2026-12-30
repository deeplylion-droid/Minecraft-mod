package com.vincoli.client.hud;

import com.vincoli.ModSounds;
import com.vincoli.client.ClientGame;
import com.vincoli.client.Sounds;
import com.vincoli.client.fx.Shake;
import com.vincoli.game.MatchData;
import com.vincoli.net.Fx;
import com.vincoli.net.Net;
import com.vincoli.rule.Gates;
import com.vincoli.rule.Rules;
import com.vincoli.vincolo.Action;
import com.vincoli.vincolo.Vincolo;
import java.util.ArrayDeque;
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

/** The words on the screen: the big titles, "you cannot", the strip when somebody leaves his trade to another. */
public final class Titles {
    private Titles() {
    }

    private record Title(Component text, Component under, Identifier icon, int size, int colour, int ticks, long at) {
    }

    private record News(Component text, Vincolo what, long at) {
    }

    private record Cannot(Vincolo what, Component under, long at) {
    }

    private static final int CANNOT_TICKS = 46;
    private static final int NEWS_TICKS = 100;

    private static @Nullable Title title;
    private static final Deque<News> NEWS = new ArrayDeque<>();
    private static @Nullable Cannot cannot;
    private static int counted = -1;

    public static void reset() {
        title = null;
        NEWS.clear();
        cannot = null;
        counted = -1;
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

    /** The client itself stopped its player: say it, and let the server know (once a second). The sound comes from the server. */
    public static void cannot(int what) {
        long now = now();
        if (cannot != null && now - cannot.at < 20 && now >= cannot.at) {
            return;
        }
        say(what);
        if (ClientPlayNetworking.canSend(Net.Tried.TYPE)) {
            ClientPlayNetworking.send(new Net.Tried(what));
        }
    }

    private static void say(int what) {
        Action a = Action.byOrdinal(what);
        Vincolo why = Vincolo.byOrdinal(what - Gates.OTHER);
        if (a != null && ClientGame.on(Vincolo.MANI_LEGATE)) {
            why = Vincolo.MANI_LEGATE;
        }
        Component under;
        Vincolo icon;
        if (why != null) {
            icon = why;
            under = Component.translatable("vincoli.non_puoi." + why.id);
        } else if (a != null) {
            icon = a.job();
            List<String> who = ClientGame.who(icon);
            under = who.isEmpty() ? Component.translatable("vincoli.non_puoi.nessuno", Component.translatable("vincoli.fa." + a.id))
                    : Component.translatable("vincoli.non_puoi.chiama", Component.translatable("vincoli.fa." + a.id), ClientGame.names(who, icon.text));
        } else {
            return;
        }
        cannot = new Cannot(icon, under, now());
        Shake.start(0.22F, 5);
    }

    /** 1 = just now, 0 = a while ago (the chip above the hotbar turns red). */
    static float denied(float partial) {
        return cannot == null ? 0.0F : Mth.clamp(1.0F - (now() - cannot.at + partial) / 14.0F, 0.0F, 1.0F);
    }

    // ------------------------------------------------------------------ what happens

    public static void event(Net.Event e) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer me = mc.player;
        if (me == null || mc.level == null) {
            return;
        }
        switch (e.kind()) {
            case Fx.START -> {
                FinalHud.hide();
                Sounds.ui(ModSounds.START, 1.0F, 1.0F);
            }
            case Fx.STOPPED -> {
                CardsHud.reset();
                FinalHud.hide();
                reset();
                show(Component.translatable("vincoli.titolo.fine"), Component.translatable("vincoli.titolo.fine.sotto"), Art.LOCK, 16, 0xFFB8F0A0, 60);
                Sounds.ui(ModSounds.END, 1.0F, 1.0F);
            }
            case Fx.PAUSED -> show(Component.translatable(e.a() == 1 ? "vincoli.titolo.pausa" : "vincoli.titolo.riprende"),
                    Component.translatable(e.a() == 1 ? "vincoli.titolo.pausa.sotto" : "vincoli.titolo.riprende.sotto"), Art.LOCK, 16, 0xFFFFE080, 50);
            case Fx.CANNOT -> {
                if (cannot == null || now() - cannot.at >= 20 || now() < cannot.at) {
                    say(e.a());
                }
            }
            case Fx.VICTORY -> {
                show(Component.translatable("vincoli.titolo.vittoria"), Component.translatable("vincoli.titolo.vittoria.sotto", ClientGame.clock(e.a() * 20L)), Art.icon(Vincolo.COMBATTERE), 32,
                        0xFFFFD24A, 110);
                FinalHud.show(104);
            }
            case Fx.YOURS -> {
                if (e.a() > 0) {
                    CardsHud.mine(e.a());
                } else if (e.a() < 0) {
                    show(Component.translatable("vincoli.titolo.tardi"), Component.translatable("vincoli.titolo.tardi.guarda"), Art.LOCK, 16, 0xFFFFE080, 90);
                } else {
                    line(Component.translatable("vincoli.tolto").withColor(0xB8F0A0));
                }
            }
            case Fx.COVER -> {
                String[] who = e.text().split("\\|", 2);
                Vincolo job = Vincolo.list(e.a() & Vincolo.JOBS).stream().findFirst().orElse(null);
                if (job != null && who.length == 2) {
                    String text = switch (e.b()) {
                        case 1 -> "vincoli.supplente.torna";
                        case 2 -> "vincoli.supplente.arriva";
                        default -> "vincoli.supplente";
                    };
                    NEWS.add(new News(Component.translatable(text, Component.literal(who[0]).withColor(job.text), job.title(),
                            Component.literal(who[1]).withColor(job.text)), job, NEWS.isEmpty() ? now() : -1L));
                    if (who[1].equals(me.getGameProfile().name()) && e.b() == 0) {
                        CardsHud.mine(ClientGame.mine() | e.a());
                    }
                }
            }
            case Fx.UNDRESSED -> line(Component.translatable("vincoli.spogliato").withColor(Vincolo.IN_MUTANDE.text));
            case Fx.NO_ROOM -> line(Component.translatable("vincoli.troppo_grande").withColor(Vincolo.GIGANTE.text));
            case Fx.SHARED -> {
                ScreenFx.shared();
                line(Component.translatable("vincoli.condivisa", Component.literal(e.text()).withColor(Vincolo.VITA_CONDIVISA.text)));
            }
            case Fx.FED -> line(Component.translatable("vincoli.imboccato." + e.a(), Component.literal(e.text()).withColor(Vincolo.MANI_LEGATE.text)));
            default -> {
            }
        }
    }

    // ------------------------------------------------------------------ drawing

    /** Seconds to the change, in the last ten; -1 = not now. */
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
                Sounds.ui(s % 2 == 0 ? ModSounds.TICK : ModSounds.TOCK, s <= 3 ? 1.4F - 0.1F * s : 1.0F, s <= 3 ? 1.0F : 0.7F);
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

    /** Everything is about to pass from hand to hand. */
    private static void countdown(GuiGraphicsExtractor g, Font font, int s, float left) {
        float into = 1.0F - (left / 20.0F - (s - 1));
        float pop = 1.0F + 0.5F * Mth.clamp(1.0F - into * 4.0F, 0.0F, 1.0F);
        int mid = g.guiWidth() / 2;
        float y = g.guiHeight() * 0.24F;
        int colour = s <= 3 ? 0xFFFF5040 : 0xFFFFE080;
        Text.centered(g, font, Component.translatable("vincoli.cambio.tra"), mid, y - 14.0F, 1.0F, 0xFFFFFFFF);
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

    /** Above the chip: the hand that says no, and whom to call. */
    private static void cannot(GuiGraphicsExtractor g, Font font, Cannot c, float age) {
        float in = Mth.clamp(age / 3.0F, 0.0F, 1.0F);
        float k = Math.min(in, Mth.clamp((CANNOT_TICKS - age) / 8.0F, 0.0F, 1.0F));
        if (k < 0.03F) {
            return;
        }
        float shake = age < 9.0F ? Mth.sin(age * 2.6F) * 5.0F * (1.0F - age / 9.0F) : 0.0F;
        float mid = g.guiWidth() / 2.0F + shake;
        float y = g.guiHeight() - RoleHud.UP - 42.0F;
        Component head = Component.translatable("vincoli.non_puoi");
        float fit = Text.fit(font, c.under, g.guiWidth() - 110.0F, 1.0F);
        float w = Math.max(font.width(head) * 1.7F, font.width(c.under) * fit) + 64.0F;
        g.pose().pushMatrix();
        g.pose().translate(mid - w / 2.0F, y);
        g.fill(0, 0, Math.round(w), 38, ARGB.color((int) (205 * k), 0x1C, 0x08, 0x0A));
        g.outline(0, 0, Math.round(w), 38, ARGB.color((int) (255 * k), 0xE03030));
        float pop = 1.0F + 0.35F * Mth.clamp(1.0F - age / 5.0F, 0.0F, 1.0F);
        Art.draw(g, Art.NO, 19.0F - 17.0F * pop, 19.0F - 17.0F * pop, 48, 48, 34.0F * pop / 48.0F, ARGB.white(k));
        Text.left(g, font, head, 40.0F, 5.0F, 1.7F, ARGB.color((int) (255 * k), 0xFF6050));
        Text.left(g, font, c.under, 40.0F, 24.0F, fit, ARGB.white(k));
        Art.icon(g, c.what, w - 21.0F, 3.0F, 18.0F, ARGB.white(k));
        g.pose().popMatrix();
    }

    private static void news(GuiGraphicsExtractor g, Font font, News n, float age) {
        float k = Math.min(Mth.clamp(age / 6.0F, 0.0F, 1.0F), Mth.clamp((NEWS_TICKS - age) / 8.0F, 0.0F, 1.0F));
        float fit = Text.fit(font, n.text, g.guiWidth() - 50.0F, 1.0F);
        int w = Math.round(font.width(n.text) * fit) + 32;
        g.pose().pushMatrix();
        g.pose().translate(g.guiWidth() / 2.0F - w / 2.0F, -24.0F + 80.0F * k * (2.0F - k));
        g.fill(0, 0, w, 20, 0xD0141418);
        g.outline(0, 0, w, 20, 0xFF000000 | n.what.colour);
        Art.icon(g, n.what, 4.0F, 2.0F, 16.0F, 0xFFFFFFFF);
        Text.left(g, font, n.text, 25.0F, 6.0F + (1.0F - fit) * 4.0F, fit, 0xFFFFFFFF);
        g.pose().popMatrix();
    }

    /** May nobody but who has the trade do this now? (for the guide) */
    public static boolean onlyHis(Action a) {
        return (Rules.clientJobs & a.bit()) != 0 && !Rules.clientPaused;
    }
}
