package com.chiride.client.hud;

import com.chiride.ModSounds;
import com.chiride.client.ClientMatch;
import com.chiride.client.Sounds;
import com.chiride.client.fx.Laughs;
import com.chiride.client.fx.Shake;
import com.chiride.game.Costume;
import com.chiride.game.Temptation;
import com.chiride.net.Fx;
import com.chiride.net.Net;
import java.util.ArrayDeque;
import java.util.Deque;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;

/** The words on the screen, and what each thing that happens looks and sounds like here. */
public final class Titles {
    private Titles() {
    }

    private record Title(Component text, Component under, @Nullable Identifier icon, int size, int colour, int ticks, long at) {
    }

    private record News(java.util.UUID who, Component text, int colour, long at) {
    }

    private static final int NEWS_TICKS = 100;

    private static @Nullable Title title;
    private static final Deque<News> NEWS = new ArrayDeque<>();
    /** The opening: when it began (the theatre goes dark, three knocks). */
    private static long openAt = Long.MIN_VALUE / 2;
    private static int openHearts;
    private static long trialTo = Long.MIN_VALUE / 2;

    public static void reset() {
        title = null;
        NEWS.clear();
        openAt = trialTo = Long.MIN_VALUE / 2;
    }

    private static long now() {
        Minecraft mc = Minecraft.getInstance();
        return mc.level == null ? 0L : mc.level.getGameTime();
    }

    private static void show(Component text, Component under, @Nullable Identifier icon, int size, int colour, int ticks) {
        title = new Title(text, under, icon, size, colour, ticks, now());
    }

    private static void news(java.util.UUID who, Component text, int colour) {
        NEWS.addFirst(new News(who, text, colour, now()));
        while (NEWS.size() > 3) {
            NEWS.removeLast();
        }
    }

    private static Component name(String s) {
        return Component.literal(s).withColor(0xFFE0A0);
    }

    public static void event(Net.Event e) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer me = mc.player;
        if (me == null || mc.level == null) {
            return;
        }
        boolean mine = e.who().equals(me.getUUID());
        String upper = e.text().toUpperCase();
        switch (e.kind()) {
            case Fx.OPENING -> {
                Huds.reset();
                openAt = now();
                openHearts = e.a();
                Sounds.ui(ModSounds.START, 1.0F, 1.0F);
            }
            case Fx.STOPPED -> {
                reset();
                VarHud.reset();
                if (e.a() == 1) {
                    FinalHud.show(0);
                } else {
                    show(Component.translatable("chiride.titolo.fine"), Component.translatable("chiride.titolo.fine.sotto"), Art.FORBIDDEN, 64, 0xFFB8F0A0, 60);
                }
                Sounds.ui(ModSounds.END, 1.0F, 1.0F);
            }
            case Fx.PAUSED -> show(Component.translatable(e.a() == 1 ? "chiride.titolo.pausa" : "chiride.titolo.riprende"),
                    Component.translatable(e.a() == 1 ? "chiride.titolo.pausa.sotto" : "chiride.titolo.riprende.sotto"), Art.FORBIDDEN, 64, 0xFFFFE080, 50);
            case Fx.LAUGH -> {
                PeopleHud.hit(e.who(), true);
                Laughs.laugh(e.who());
                ScreenFx.laugh(mine);
                if (mine) {
                    Shake.start(1.1F, 16);
                    show(Component.translatable("chiride.titolo.hai_riso"), piece(e.a()), Art.FORBIDDEN, 64, 0xFFFF5040, 46);
                } else {
                    show(Component.translatable("chiride.titolo.ha_riso", upper), Component.translatable("chiride.ha_riso." + e.b(), name(e.text())), Art.FORBIDDEN, 64, 0xFFFF5040, 46);
                }
            }
            case Fx.VOTES -> VarHud.votes(e.a(), e.b() == 1);
            case Fx.VERDICT -> {
                VarHud.verdict(e.a() == 1);
                Sounds.ui(e.a() == 1 ? ModSounds.GUILTY : ModSounds.INNOCENT, 1.0F, 1.0F);
                if (e.a() == 0) {
                    PeopleHud.hit(e.who(), false);
                }
            }
            case Fx.OUT -> {
                Laughs.burst(e.who());
                Sounds.ui(ModSounds.OUT, 1.0F, mine ? 1.0F : 0.8F);
                if (mine) {
                    Shake.start(1.3F, 24);
                    show(Component.translatable("chiride.titolo.sei_fuori"), Component.translatable("chiride.titolo.sei_fuori.sotto"), Art.SAD_CLOWN, 32, 0xFFD090FF, 110);
                } else {
                    show(Component.translatable("chiride.titolo.fuori", upper), Component.translatable(e.a() == 1 ? "chiride.titolo.fuori.uno" : "chiride.titolo.fuori.sotto", String.valueOf(e.a())), Art.SAD_CLOWN, 32, 0xFFD090FF, 80);
                }
            }
            case Fx.TEMPT -> {
                Temptation t = Temptation.byId(e.a());
                if (t != null) {
                    TemptHud.begin(t, e.text());
                    Sounds.ui(ModSounds.TEMPT, 1.0F, 0.9F);
                    Laughs.later(ClientMatch.SOUND_AT, () -> sound(t));
                }
            }
            case Fx.TEMPT_END -> Sounds.ui(ModSounds.TEMPT_END, 1.0F, 0.8F);
            case Fx.VICTORY -> {
                VarHud.reset();
                Laughs.party();
                Sounds.ui(ModSounds.VICTORY, 1.0F, 1.0F);
                // the last chords of the two come together
                Laughs.later(18, () -> Sounds.ui(ModSounds.END, 1.0F, 1.0F));
                Component text = upper.isEmpty() ? Component.translatable("chiride.titolo.nessuno") : e.b() == 1 ? Component.translatable("chiride.titolo.drago")
                        : mine ? Component.translatable("chiride.titolo.serio.io") : Component.translatable("chiride.titolo.serio", upper);
                Component under = upper.isEmpty() ? Component.translatable("chiride.titolo.nessuno.sotto") : e.b() == 1 ? Component.translatable("chiride.titolo.drago.sotto", name(e.text()))
                        : Component.translatable("chiride.titolo.serio.sotto", ClientMatch.clock(e.a() * 20L));
                show(text, under, Art.FORBIDDEN, 64, 0xFFFFD24A, 104);
                FinalHud.show(100);
            }
            case Fx.CANNOT -> show(Component.translatable(e.a() == 1 ? "chiride.titolo.var_occupato" : "chiride.titolo.arbitro"),
                    e.a() == 1 ? Component.empty() : Component.translatable("chiride.titolo.arbitro.sotto", String.valueOf(e.b())), null, 0, 0xFFFFC060, 30);
            case Fx.CARD -> {
                if (e.b() == 1) {
                    PeopleHud.hit(e.who(), true);
                }
                show(Component.translatable(e.b() == 1 ? "chiride.titolo.rosso" : "chiride.titolo.giallo", upper), Component.translatable(e.b() == 1 ? "chiride.titolo.rosso.sotto" : "chiride.titolo.giallo.sotto"),
                        null, 0, e.b() == 1 ? 0xFFFF4030 : 0xFFFFE020, 60);
                ScreenFx.card(e.b() == 1);
            }
            case Fx.HEARD -> {
                Laughs.laugh(e.who());
                news(e.who(), Component.translatable("chiride.prova.sentito", name(e.text()), e.a() + "%"), 0x58E070);
                Sounds.ui(ModSounds.HONK, 1.1F, 0.8F);
            }
            case Fx.TRIAL -> {
                if (e.a() > 0) {
                    trialTo = now() + e.a() * 20L;
                    show(Component.translatable("chiride.prova.titolo"), Component.translatable("chiride.prova.sotto"), Art.FORBIDDEN, 64, 0xFF90E0FF, 90);
                    Sounds.ui(ModSounds.TICK, 1.0F, 1.0F);
                } else {
                    trialTo = Long.MIN_VALUE / 2;
                    show(Component.translatable("chiride.prova.fine"), Component.translatable("chiride.prova.fine.sotto"), Art.FORBIDDEN, 64, 0xFF90E0FF, 60);
                }
            }
            case Fx.HEART -> PeopleHud.hit(e.who(), false);
            case Fx.BEST -> {
                FinalHud.best(e.who(), e.text(), e.a());
                Laughs.long_(e.who(), e.a());
            }
            case Fx.CHORUS -> {
                if (e.a() == Temptation.LAUGH_TRACK.ordinal()) {
                    Sounds.ui(ModSounds.AUDIENCE, 0.96F + mc.level.getRandom().nextFloat() * 0.08F, 0.9F);
                } else {
                    Sounds.ui(ModSounds.PARROT, 0.95F + mc.level.getRandom().nextFloat() * 0.2F, 0.45F);
                }
            }
            default -> {
            }
        }
    }

    /** "You lose a heart and get a red nose". */
    private static Component piece(int hearts) {
        int n = Costume.pieces(hearts, ClientMatch.hearts());
        if (n <= 0) {
            return Component.translatable("chiride.titolo.un_cuore");
        }
        return Component.translatable("chiride.pezzo." + Costume.values()[Math.min(n, Costume.values().length) - 1].id);
    }

    private static void sound(Temptation t) {
        switch (t) {
            case HELIUM -> Sounds.ui(ModSounds.HELIUM, 1.0F, 1.0F);
            case OGRE -> Sounds.ui(ModSounds.OGRE, 1.0F, 1.0F);
            case PARROT -> Sounds.ui(ModSounds.PARROT, 1.0F, 1.0F);
            case HEADS -> Sounds.ui(ModSounds.HEADS, 1.0F, 1.0F);
            case FARTS -> Sounds.ui(ModSounds.FART, 0.8F, 1.0F);
            case UPSIDE_DOWN -> Sounds.ui(ModSounds.UPSIDE_DOWN, 1.0F, 1.0F);
            case LAUGH_TRACK -> Sounds.ui(ModSounds.AUDIENCE, 1.0F, 1.0F);
            default -> {
            }
        }
    }

    static void tick() {
        long now = now();
        if (title != null && (now - title.at > title.ticks || now < title.at)) {
            title = null;
        }
        NEWS.removeIf(n -> now - n.at > NEWS_TICKS || now < n.at);
    }

    static void draw(GuiGraphicsExtractor g, float partial) {
        Minecraft mc = Minecraft.getInstance();
        Font font = mc.font;
        float now = now() + partial;
        opening(g, font, now - openAt);
        int mid = g.guiWidth() / 2;
        if (trialTo > now) {
            Component s = Component.translatable("chiride.prova.conto", String.valueOf((int) Math.ceil((trialTo - now) / 20.0F)));
            Text.centered(g, font, s, mid, 6.0F, 1.0F, 0xFF90E0FF);
        }
        int y = g.guiHeight() / 2 + 6;
        for (News n : NEWS) {
            float age = now - n.at;
            float k = Math.min(Mth.clamp(age / 4.0F, 0.0F, 1.0F), Mth.clamp((NEWS_TICKS - age) / 10.0F, 0.0F, 1.0F));
            if (k < 0.03F) {
                continue;
            }
            int w = font.width(n.text) + 20;
            g.fill(mid - w / 2, y, mid + w / 2, y + 14, ARGB.color((int) (170 * k), 0x10141C));
            g.fill(mid - w / 2, y, mid - w / 2 + 2, y + 14, ARGB.color((int) (255 * k), n.colour));
            com.chiride.client.Faces.draw(g, n.who, mid - w / 2 + 4, y + 2, 10, ARGB.white(k));
            Text.left(g, font, n.text, mid - w / 2.0F + 17.0F, y + 3.0F, 1.0F, ARGB.white(k));
            y += 16;
        }
        Title t = title;
        if (t == null) {
            return;
        }
        float age = now - t.at;
        float in = Mth.clamp(age / 5.0F, 0.0F, 1.0F);
        float k = Math.min(in, Mth.clamp((t.ticks - age) / 8.0F, 0.0F, 1.0F));
        if (k < 0.03F) {
            return;
        }
        // under the VAR, if it is open
        float at = Math.max(g.guiHeight() * 0.3F, TopRow.top() + TopRow.below() + 6.0F);
        float pop = 1.0F + (1.0F - in) * 0.6F;
        float icon = t.icon == null ? 0.0F : 30.0F;
        float scale = Text.fit(font, t.text, g.guiWidth() - 36.0F - icon, 2.4F) * pop;
        if (t.icon != null) {
            float size = 28.0F * pop;
            float x = mid - font.width(t.text) * scale / 2.0F - size / 2.0F - 3.0F;
            Art.draw(g, t.icon, x - size / 2.0F, at + 4.5F * scale - size / 2.0F, t.size, t.size, size / t.size, ARGB.white(k));
        }
        Text.centered(g, font, t.text, mid + icon / 2.0F, at, scale, ARGB.color((int) (255 * k), t.colour));
        if (!t.under.getString().isEmpty()) {
            Text.centered(g, font, t.under, mid, at + 9.0F * scale + 5.0F, Text.fit(font, t.under, g.guiWidth() - 20.0F, 1.2F), ARGB.white(k));
        }
    }

    /** Silence in the hall. */
    private static void opening(GuiGraphicsExtractor g, Font font, float age) {
        int all = com.chiride.game.Match.OPENING + 30;
        if (age < 0.0F || age > all) {
            return;
        }
        float dark = Math.min(Mth.clamp(age / 6.0F, 0.0F, 1.0F), Mth.clamp((all - age) / 14.0F, 0.0F, 1.0F));
        g.fill(0, 0, g.guiWidth(), g.guiHeight(), ARGB.color((int) (190 * dark), 0x080408));
        // each knock is a blink of the lights
        for (int i = 0; i < 3; i++) {
            float k = age - i * 9.0F;
            if (k >= 0.0F && k < 5.0F) {
                g.fill(0, 0, g.guiWidth(), g.guiHeight(), ARGB.color((int) (60 * (1.0F - k / 5.0F)), 0xFFE8C0));
            }
        }
        int mid = g.guiWidth() / 2;
        float y = g.guiHeight() / 2.0F;
        float in = Mth.clamp((age - 18.0F) / 4.0F, 0.0F, 1.0F);
        if (in > 0.0F) {
            float size = 72.0F * (1.5F - 0.5F * in);
            float shake = age < 60.0F ? 0.0F : Mth.sin(age * 0.5F) * 1.5F;
            Art.draw(g, Art.FORBIDDEN, mid - size / 2.0F + shake, y - 54.0F - size / 2.0F, 64, 64, size / 64.0F, ARGB.white(in * dark));
        }
        Component a = Component.translatable("chiride.apertura.silenzio");
        Component b = Component.translatable("chiride.apertura.regola");
        Component c = Component.translatable("chiride.apertura.sotto", String.valueOf(openHearts));
        float k1 = Mth.clamp((age - 24.0F) / 6.0F, 0.0F, 1.0F) * dark;
        float k2 = Mth.clamp((age - 48.0F) / 6.0F, 0.0F, 1.0F) * dark;
        if (k1 > 0.03F) {
            Text.centered(g, font, a, mid, y - 10.0F, Text.fit(font, a, g.guiWidth() - 20.0F, 2.2F), ARGB.color((int) (255 * k1), 0xFFF0D0));
        }
        if (k2 > 0.03F) {
            float pop = 1.0F + 0.5F * (1.0F - Mth.clamp((age - 48.0F) / 5.0F, 0.0F, 1.0F));
            Text.centered(g, font, b, mid, y + 20.0F, Text.fit(font, b, g.guiWidth() - 20.0F, 2.0F) * pop, ARGB.color((int) (255 * k2), 0xFF6050));
            Text.centered(g, font, c, mid, y + 44.0F, Text.fit(font, c, g.guiWidth() - 20.0F, 1.1F), ARGB.white(k2));
        }
    }
}
