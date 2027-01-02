package com.ascensore.client.hud;

import com.ascensore.client.fx.Scare;
import com.ascensore.client.lift.ClientLift;
import com.ascensore.game.Run;
import com.ascensore.lift.LiftState;
import com.ascensore.lift.Phase;
import com.ascensore.net.Fx;
import com.ascensore.net.Net;
import com.ascensore.people.Kind;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;

/** The black, and the few words on it: the rule at the start, who got in, the attempt, who was left outside, the numbers at the end. */
public final class Cards {
    private Cards() {
    }

    private enum Show {
        NONE, INTRO, AGAIN, OUTSIDE, TAKEN, RUN
    }

    private static Show show = Show.NONE;
    private static long at;
    private static int number;
    private static int floors = 50;

    private static @Nullable Component line;
    private static @Nullable Component under;
    private static long lineAt;
    private static float lineSeconds;

    /** Everybody must do something now: 1 = the lever, 3 = the arm; 0 = nothing. */
    private static int hurry;
    private static long hurryAt;
    private static long hurryHit;

    private static Net.@Nullable Result result;
    private static long resultAt;

    public static void reset() {
        show = Show.NONE;
        line = null;
        under = null;
        result = null;
        hurry = 0;
    }

    private static float since(long t) {
        return (System.nanoTime() - t) / 1.0E9F;
    }

    private static void show(Show s, int n) {
        show = s;
        at = System.nanoTime();
        number = n;
    }

    public static void event(Net.Event e) {
        switch (e.kind()) {
            case Fx.INTRO -> {
                reset();
                Scare.stop();
                floors = Math.max(2, ClientLift.state().floors());
                show(Show.INTRO, e.a());
            }
            case Fx.AGAIN -> {
                Scare.stop();
                show(Show.AGAIN, e.a());
            }
            case Fx.OUTSIDE -> show(Show.OUTSIDE, 0);
            case Fx.RUN -> {
                Scare.stop();
                show(Show.RUN, 0);
            }
            case Fx.LEFT -> say(Component.translatable("ascensore.left"), e.b() > 1 ? Component.translatable("ascensore.left.up.more", e.b()) : e.b() == 1 ? Component.translatable("ascensore.left.up") : null, 3.4F);
            case Fx.WHISPER -> say(Component.translatable(e.text()), null, e.a() / 20.0F);
            case Fx.JAM -> {
                if (e.a() == 2) {
                    hurryHit = System.nanoTime();
                } else {
                    hurry = e.a();
                    hurryAt = hurryHit = System.nanoTime();
                }
            }
            case Fx.STOPPED -> reset();
            default -> {
            }
        }
    }

    /** The arm of the hatch has just been hit. */
    public static boolean hurts() {
        return hurry >= 3 && since(hurryHit) < 0.2F && since(hurryAt) > 0.25F;
    }

    public static void taken() {
        show(Show.TAKEN, 0);
    }

    public static void result(Net.Result r) {
        result = r;
        resultAt = System.nanoTime();
    }

    private static void say(Component a, @Nullable Component b, float seconds) {
        line = a;
        under = b;
        lineAt = System.nanoTime();
        lineSeconds = seconds;
    }

    private static float smooth(float k) {
        k = Mth.clamp(k, 0.0F, 1.0F);
        return k * k * (3.0F - 2.0F * k);
    }

    /** How black the screen is. */
    public static float black() {
        float out = 0.0F;
        Phase phase = ClientLift.phase();
        float t = since(at);
        switch (show) {
            case INTRO, AGAIN -> {
                float in = show == Show.AGAIN ? 1.0F : smooth(t / 0.42F);
                // it opens when the lift starts
                boolean over = phase != Phase.INTRO && phase != Phase.LOST && t > 1.0F;
                float gone = over ? smooth(ClientLift.age(ClientLift.partial()) / 22.0F) : 0.0F;
                out = in * (1.0F - gone);
                if (over && gone >= 1.0F || t > 20.0F) {
                    show = Show.NONE;
                }
            }
            case OUTSIDE -> out = smooth(t / 0.3F);
            case TAKEN -> out = Scare.time() >= 0.0F && Scare.card() < 0.0F ? 0.0F : 1.0F;
            case RUN -> {
                out = 1.0F - smooth((t - 0.1F) / 0.5F);
                if (t > 2.6F) {
                    show = Show.NONE;
                }
            }
            default -> {
            }
        }
        if (Scare.what() != null && Scare.what().lost()) {
            float c = Scare.card();
            if (c >= 0.0F || Scare.time() < 0.55F && Scare.time() >= 0.0F) {
                out = 1.0F;
            }
        }
        if ((show == Show.OUTSIDE || show == Show.TAKEN) && (phase == Phase.OFF || phase == Phase.HALL || t > 40.0F)) {
            show = Show.NONE;
        }
        return out;
    }

    // ------------------------------------------------------------------ drawing

    private static void text(GuiGraphicsExtractor g, Component c, float x, float y, float scale, int rgb, float alpha) {
        int a = (int) (255.0F * Mth.clamp(alpha, 0.0F, 1.0F));
        if (a < 5) {
            return;
        }
        Font font = Minecraft.getInstance().font;
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(scale, scale);
        g.text(font, c, -font.width(c) / 2, -4, ARGB.color(a, rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255), true);
        g.pose().popMatrix();
    }

    /** The biggest scale that fits, up to {@code most}. */
    private static float fit(GuiGraphicsExtractor g, Component c, float most) {
        return Math.min(most, g.guiWidth() * 0.86F / Math.max(20, Minecraft.getInstance().font.width(c)));
    }

    private static float in(float t, float from) {
        return smooth((t - from) / 0.45F);
    }

    public static void draw(GuiGraphicsExtractor g) {
        if (!ClientLift.here() && show == Show.NONE) {
            result = null;
            return;
        }
        int w = g.guiWidth();
        int h = g.guiHeight();
        float cx = w / 2.0F;
        float black = black();
        if (Scare.showing()) {
            // the edges close in, red
            int a = (int) (70 + 60 * Mth.sin(Scare.time() * 40.0F));
            g.fillGradient(0, 0, w, h / 3, ARGB.color(a, 90, 0, 0), 0);
            g.fillGradient(0, h - h / 3, w, h, 0, ARGB.color(a, 90, 0, 0));
        }
        if (black > 0.003F) {
            g.fill(0, 0, w, h, ARGB.color((int) (255.0F * Math.min(1.0F, black)), 0, 0, 0));
        }
        float t = since(at);
        switch (show) {
            case INTRO -> {
                float k = black;
                Component title = Component.translatable("ascensore.title").withStyle(ChatFormatting.BOLD);
                // a bulb that does not want to stay on
                float flick = t < 1.5F && ((int) (t * 22.0F) * 7 % 5 == 0) ? 0.25F : 1.0F;
                text(g, title, cx, h * 0.30F, fit(g, title, 4.0F), 0xF0E8D8, in(t, 0.55F) * k * flick);
                Component a = Component.translatable("ascensore.rule.1", floors);
                text(g, a, cx, h * 0.48F, fit(g, a, 1.6F), 0xC8C4BC, in(t, 1.5F) * k);
                Component b = Component.translatable("ascensore.rule.2").withStyle(ChatFormatting.BOLD);
                text(g, b, cx, h * 0.60F, fit(g, b, 2.2F), 0xE02222, in(t, 2.5F) * k);
                Component c = Component.translatable("ascensore.rule.3");
                text(g, c, cx, h * 0.72F, fit(g, c, 1.6F), 0xC8C4BC, in(t, 3.7F) * k);
            }
            case AGAIN -> {
                Component title = Component.translatable("ascensore.again", number).withStyle(ChatFormatting.BOLD);
                text(g, title, cx, h * 0.44F, fit(g, title, 4.0F), 0xF0E8D8, in(t, 0.25F) * black);
                Component a = Component.translatable("ascensore.again.under", ClientLift.state().floors());
                text(g, a, cx, h * 0.57F, fit(g, a, 1.6F), 0xA8A49C, in(t, 0.8F) * black);
            }
            case OUTSIDE, TAKEN -> {
                if (black > 0.5F) {
                    float s = show == Show.TAKEN ? Scare.card() : t;
                    Component title = Component.translatable(show == Show.TAKEN ? "ascensore.taken" : "ascensore.outside").withStyle(ChatFormatting.BOLD);
                    text(g, title, cx, h * 0.42F, fit(g, title, 3.2F), 0xE02222, in(s, 0.25F));
                    Component a = Component.translatable("ascensore.outside.under");
                    text(g, a, cx, h * 0.56F, fit(g, a, 1.6F), 0xC8C4BC, in(s, 0.9F));
                }
            }
            case RUN -> {
                Component title = Component.translatable("ascensore.run").withStyle(ChatFormatting.BOLD);
                float a = smooth(t / 0.15F) * (1.0F - smooth((t - 1.7F) / 0.6F));
                text(g, title, cx, h * 0.38F, fit(g, title, 5.0F + 0.25F * Mth.sin(t * 26.0F)), 0xFFE04A, a);
            }
            default -> {
            }
        }
        lost(g, cx, h);
        if (hurry != 0 && black < 0.5F && ClientLift.here()) {
            if (ClientLift.phase() == Phase.LOST || ClientLift.phase() == Phase.FLOOR || since(hurryAt) > 30.0F) {
                hurry = 0;
            } else {
                String what = hurry == 1 ? "ascensore.jam" : hurry == 4 ? "ascensore.arm.has" : "ascensore.arm";
                Component c = Component.translatable(what).withStyle(ChatFormatting.BOLD);
                float s = since(hurryAt);
                float pop = 1.0F + 0.16F * (1.0F - smooth(since(hurryHit) / 0.16F));
                int rgb = (int) (s * 6.0F) % 2 == 0 ? 0xFF3A2A : 0xFFD8C8;
                text(g, c, cx, h * 0.24F, fit(g, c, 3.0F) * pop, rgb, smooth(s / 0.12F));
                Component how = Component.translatable(what + ".how");
                text(g, how, cx, h * 0.32F, fit(g, how, 1.5F), 0xF0E8D8, smooth((s - 0.35F) / 0.3F));
            }
        }
        if (line != null) {
            float s = since(lineAt);
            float a = smooth(s / 0.25F) * (1.0F - smooth((s - lineSeconds) / 0.5F));
            text(g, line.copy().withStyle(ChatFormatting.BOLD), cx, h * 0.68F, fit(g, line, 2.4F), 0xFFFFFF, a);
            if (under != null) {
                text(g, under, cx, h * 0.76F, fit(g, under, 1.5F), 0xC8C4BC, a * smooth((s - 0.6F) / 0.3F));
            }
            if (s > lineSeconds + 0.6F) {
                line = null;
            }
        }
        if (ClientLift.state().paused() && ClientLift.here()) {
            Component c = Component.translatable("ascensore.paused").withStyle(ChatFormatting.BOLD);
            text(g, c, cx, h * 0.10F, 2.0F, 0xFFE04A, 0.75F + 0.25F * Mth.sin(since(0L) * 4.0F));
        }
        results(g, cx, h);
    }

    private static void lost(GuiGraphicsExtractor g, float cx, int h) {
        Net.Scare s = Scare.what();
        float t = Scare.card();
        if (s == null || !s.lost() || t < 0.0F || show == Show.AGAIN) {
            return;
        }
        Kind k = Kind.byId(s.kind());
        String name = k != null ? k.name() : s.skin();
        boolean person = k == null && name.isEmpty();
        Component title = Component.translatable(person ? "ascensore.lost.person" : "ascensore.lost").withStyle(ChatFormatting.BOLD);
        text(g, title, cx, h * 0.33F, fit(g, title, 3.0F), 0xD8D2C8, in(t, 0.35F));
        if (!person) {
            Component who = Component.literal(name.toUpperCase(java.util.Locale.ROOT)).withStyle(ChatFormatting.BOLD);
            float pop = 1.0F + 0.35F * (1.0F - smooth((t - 0.9F) / 0.18F));
            text(g, who, cx, h * 0.48F, fit(g, who, 4.2F) * pop, 0xE02222, smooth((t - 0.9F) / 0.1F));
        }
        Component where = Component.translatable("ascensore.lost.where", s.floor(), Run.clock(s.time()));
        text(g, where, cx, h * 0.63F, fit(g, where, 1.6F), 0xA8A49C, in(t, 1.6F));
        if (!s.who().isEmpty()) {
            Component lever = Component.translatable("ascensore.lost.lever", s.who());
            text(g, lever, cx, h * 0.71F, fit(g, lever, 1.6F), 0xA8A49C, in(t, 2.1F));
        }
    }

    private static void results(GuiGraphicsExtractor g, float cx, int h) {
        Net.Result r = result;
        if (r == null) {
            return;
        }
        float t = since(resultAt);
        float a = smooth(t / 0.5F) * (1.0F - smooth((t - 12.0F) / 0.6F));
        if (t > 13.0F) {
            result = null;
            return;
        }
        List<String> keys = r.keys();
        int rows = keys.size();
        int row = 15;
        // as wide as the longest name needs
        Font font = Minecraft.getInstance().font;
        int wide = 0;
        for (int i = 0; i < rows; i++) {
            wide = Math.max(wide, font.width(Component.translatable("ascensore.win." + keys.get(i))) + font.width(r.values().get(i)));
        }
        int half = Math.max(118, wide / 2 + 20);
        int top = h / 2 - (rows * row + 44) / 2;
        int x0 = (int) cx - half;
        int x1 = (int) cx + half;
        g.fill(x0, top, x1, top + rows * row + 50, ARGB.color((int) (205 * a), 8, 8, 10));
        g.fill(x0, top, x1, top + 2, ARGB.color((int) (255 * a), 200, 160, 90));
        Component title = Component.translatable("ascensore.win").withStyle(ChatFormatting.BOLD);
        text(g, title, cx, top + 20, 2.4F, 0xF6E6B8, a);
        for (int i = 0; i < rows; i++) {
            float k = a * smooth((t - 0.5F - i * 0.22F) / 0.3F);
            int alpha = (int) (255 * k);
            if (alpha < 5) {
                continue;
            }
            int y = top + 40 + i * row;
            g.text(font, Component.translatable("ascensore.win." + keys.get(i)), x0 + 12, y, ARGB.color(alpha, 190, 186, 178), true);
            Component v = Component.literal(r.values().get(i));
            g.text(font, v, x1 - 12 - font.width(v), y, ARGB.color(alpha, 255, 246, 214), true);
        }
    }
}
