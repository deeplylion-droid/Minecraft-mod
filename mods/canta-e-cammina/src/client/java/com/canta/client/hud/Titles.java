package com.canta.client.hud;

import com.canta.ModSounds;
import com.canta.client.ClientShow;
import com.canta.client.Sounds;
import com.canta.client.fx.Notes;
import com.canta.client.fx.Shake;
import com.canta.net.Fx;
import com.canta.net.Net;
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

    private record Title(Component text, Component under, @Nullable Identifier icon, int size, int colour, int ticks, long at, boolean low) {
    }

    private static @Nullable Title title;
    /** Sounds and pictures that come some ticks after (the tomato after the boos...). */
    private static long tomatoAt = Long.MAX_VALUE;
    private static long crackAt = Long.MAX_VALUE;
    /** The seconds of the calibration still to be counted. */
    private static long countTo = Long.MIN_VALUE;

    public static void reset() {
        title = null;
        tomatoAt = crackAt = Long.MAX_VALUE;
        countTo = Long.MIN_VALUE;
    }

    private static long now() {
        Minecraft mc = Minecraft.getInstance();
        return mc.level == null ? 0L : mc.level.getGameTime();
    }

    private static void show(Component text, Component under, @Nullable Identifier icon, int size, int colour, int ticks) {
        title = new Title(text, under, icon, size, colour, ticks, now(), false);
    }

    /** Smaller and lower: what happens to the singer is there to be watched, not to be covered. */
    private static void showLow(Component text, Component under, @Nullable Identifier icon, int size, int colour, int ticks) {
        title = new Title(text, under, icon, size, colour, ticks, now(), true);
    }

    public static void event(Net.Event e) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer me = mc.player;
        if (me == null || mc.level == null) {
            return;
        }
        boolean mine = e.who().equals(me.getUUID());
        switch (e.kind()) {
            case Fx.OPENING -> {
                FinalHud.hide();
                reset();
                Curtain.start(e.text(), mine);
                Sounds.ui(ModSounds.START, 1.0F, 1.0F);
                if (mine) {
                    Sounds.ui(ModSounds.MICROPHONE, 1.0F, 0.8F);
                }
            }
            case Fx.STOPPED -> {
                reset();
                Curtain.reset();
                if (e.a() == 1) {
                    FinalHud.show(0, false);
                } else {
                    show(Component.translatable("canta.titolo.fine"), Component.translatable("canta.titolo.fine.sotto"), Art.MICROPHONE, 16, 0xFFB8F0A0, 60);
                }
                Sounds.ui(ModSounds.END, 1.0F, 1.0F);
            }
            case Fx.PAUSED -> show(Component.translatable(e.a() == 1 ? "canta.titolo.pausa" : "canta.titolo.riprende"),
                    Component.translatable(e.a() == 1 ? "canta.titolo.pausa.sotto" : "canta.titolo.riprende.sotto", ClientShow.singer()), Art.MICROPHONE, 16, 0xFFFFE080, 50);
            case Fx.FINE -> {
                Component name = Component.literal(e.text()).withColor(0xFFE0A0);
                HeartsHud.hit(e.who(), Component.translatable("canta.multa." + e.b(), name));
                if (mine) {
                    ScreenFx.hurt();
                    Shake.start(1.0F, 12);
                    crackAt = now() + 1;
                    show(Component.translatable("canta.titolo.multa"), Component.translatable(e.a() == 2 ? "canta.titolo.multa.uno" : "canta.titolo.multa.cuori", HeartsHud.hearts(e.a() / 2.0F)),
                            Art.HEART, 16, 0xFFFF5040, 26);
                }
            }
            case Fx.CLAP -> {
                Sounds.ui(ModSounds.CLAP, 0.95F + mc.level.getRandom().nextFloat() * 0.1F, 1.0F);
                Notes.petals(e.who());
                if (mine) {
                    show(Component.translatable("canta.titolo.applauso"), Component.translatable("canta.titolo.applauso.sotto", String.valueOf(e.a())), Art.note(3), 16, 0xFFFFD0F0, 60);
                }
            }
            case Fx.BOO -> {
                Sounds.ui(ModSounds.BOO, 0.95F + mc.level.getRandom().nextFloat() * 0.1F, 1.0F);
                Notes.tomatoes(e.who());
                if (mine) {
                    tomatoAt = now() + 21;
                    show(Component.translatable("canta.titolo.fischi"), Component.translatable("canta.titolo.fischi.sotto.io", String.valueOf(e.a())), Art.RED_LIGHT, 24, 0xFFFF7060, 60);
                } else {
                    showLow(Component.translatable("canta.titolo.fischi"), Component.translatable("canta.titolo.fischi.sotto", String.valueOf(e.a()), e.text()), Art.RED_LIGHT, 24, 0xFFFF7060, 70);
                }
            }
            case Fx.VICTORY -> {
                show(Component.translatable("canta.titolo.vittoria"), Component.translatable("canta.titolo.vittoria.sotto", e.text(), ClientShow.clock(e.a() * 20L)), Art.MICROPHONE, 16, 0xFFFFD24A, 110);
                FinalHud.show(104, true);
            }
            case Fx.SINGER -> {
                show(Component.translatable(mine ? "canta.titolo.cantante.io" : "canta.titolo.cantante", e.text()), Component.translatable(mine ? "canta.sipario.sotto.io" : "canta.sipario.sotto", e.text()),
                        Art.MICROPHONE, 16, 0xFFFFC0EC, 70);
                Sounds.ui(ModSounds.MICROPHONE, 1.0F, 1.0F);
            }
            case Fx.LEVEL -> {
                countTo = Long.MIN_VALUE;
                switch (e.a()) {
                    case 1 -> {
                        show(Component.translatable("canta.soglia.silenzio"), Component.translatable("canta.soglia.silenzio.sotto"), Art.MICROPHONE, 16, 0xFFFFF0B0, e.b());
                        countTo = now() + e.b();
                    }
                    case 2 -> {
                        show(Component.translatable("canta.soglia.canta"), Component.translatable("canta.soglia.canta.sotto"), Art.note(3), 16, 0xFF80FF90, e.b());
                        countTo = now() + e.b();
                    }
                    case 3 -> show(Component.translatable("canta.soglia.fatto"), Component.translatable("canta.soglia.fatto.sotto", String.valueOf(e.b())), Art.GREEN_LIGHT, 24, 0xFFB8F0A0, 70);
                    default -> show(Component.translatable("canta.soglia.niente"), Component.translatable("canta.soglia.niente.sotto"), Art.RED_LIGHT, 24, 0xFFFF7060, 90);
                }
                Sounds.ui(ModSounds.TICK, 1.0F, 1.0F);
            }
            case Fx.NOTHING -> show(Component.translatable("canta.titolo.niente"), Component.translatable(e.a() == 1 ? "canta.titolo.niente.sotto" : "canta.titolo.niente.senza"), Art.RED_LIGHT, 24, 0xFFFFB040, 160);
            default -> {
            }
        }
    }

    static void tick() {
        long now = now();
        if (title != null && (now - title.at > title.ticks || now < title.at)) {
            title = null;
        }
        if (now >= tomatoAt) {
            tomatoAt = Long.MAX_VALUE;
            ScreenFx.tomato();
        }
        if (now >= crackAt) {
            crackAt = Long.MAX_VALUE;
            Sounds.ui(ModSounds.HEART, 1.0F, 1.0F);
        }
        if (countTo > now && (countTo - now) % 20 == 0) {
            Sounds.ui((countTo - now) / 20 % 2 == 0 ? ModSounds.TICK : ModSounds.TOCK, 1.0F, 0.5F);
        }
    }

    static void draw(GuiGraphicsExtractor g, float partial) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || title == null || Curtain.on()) {
            return;
        }
        Title t = title;
        float now = now() + partial;
        float age = now - t.at;
        Font font = mc.font;
        float in = Mth.clamp(age / 5.0F, 0.0F, 1.0F);
        float k = Math.min(in, Mth.clamp((t.ticks - age) / 8.0F, 0.0F, 1.0F));
        if (k < 0.03F) {
            return;
        }
        int mid = g.guiWidth() / 2;
        float y = g.guiHeight() * (t.low ? 0.68F : 0.33F);
        float pop = 1.0F + (1.0F - in) * 0.5F;
        float scale = Text.fit(font, t.text, g.guiWidth() - 30.0F, t.low ? 1.6F : 2.4F) * pop;
        if (t.icon != null) {
            float size = (t.low ? 18.0F : 26.0F) * pop;
            float x = mid - font.width(t.text) * scale / 2.0F - size - 5.0F;
            Art.draw(g, t.icon, x, y + 4.5F * scale - size / 2.0F, t.size, t.size, size / t.size, ARGB.white(k));
        }
        Text.centered(g, font, t.text, mid, y, scale, ARGB.color((int) (255 * k), t.colour));
        if (!t.under.getString().isEmpty()) {
            Text.centered(g, font, t.under, mid, y + 9.0F * scale + 4.0F, Text.fit(font, t.under, g.guiWidth() - 20.0F, t.low ? 1.0F : 1.2F), ARGB.white(k));
        }
        if (countTo > now) {
            Component s = Component.literal(String.valueOf((int) Math.ceil((countTo - now) / 20.0)));
            Text.centered(g, font, s, mid, y + 9.0F * scale + 22.0F, 2.2F, ARGB.color((int) (255 * k), t.colour));
        }
    }
}
