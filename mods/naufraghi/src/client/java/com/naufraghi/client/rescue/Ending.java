package com.naufraghi.client.rescue;

import com.naufraghi.ModSounds;
import com.naufraghi.Naufraghi;
import com.naufraghi.net.Net;
import com.naufraghi.shell.ShellKind;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The ending, when the ship has taken the castaways aboard: the screen fades, "SALVATI!", the sunset
 * with the ship sailing away, and the titles: who they were, how many days, what they did. 37
 * seconds, with its own music; then the game goes on (Tobia stays on his island).
 */
public final class Ending {
    private Ending() {
    }

    private static final Identifier SUNSET = Naufraghi.id("textures/gui/ending_sunset.png");
    private static final Identifier LOGO = Naufraghi.id("textures/gui/logo.png");
    public static final int TICKS = 20 * 37;
    private static Net.@Nullable Ending data;
    private static long startMs;
    private static boolean sunset;
    private static boolean logo;
    private static final List<Object[]> LINES = new ArrayList<>();

    public static void start(Net.Ending payload) {
        Minecraft mc = Minecraft.getInstance();
        data = payload;
        startMs = System.currentTimeMillis();
        sunset = mc.getResourceManager().getResource(SUNSET).isPresent();
        logo = mc.getResourceManager().getResource(LOGO).isPresent();
        mc.getMusicManager().stopPlaying();
        mc.getSoundManager().play(SimpleSoundInstance.forUI(ModSounds.ENDING_THEME, 1.0F, 1.0F));
        LINES.clear();
        line("naufraghi.ending.castaways", 0xFFE9B93A, 1.4F);
        for (String name : payload.names()) {
            LINES.add(new Object[]{Component.literal(name), 0xFFFFFFFF, 1.2F});
        }
        gap();
        line(Component.translatable("naufraghi.ending.days", payload.day()), 0xFFFFFFFF, 1.0F);
        line(Component.translatable("naufraghi.ending.shells", payload.shells(), ShellKind.COUNT), 0xFFFFFFFF, 1.0F);
        line(Component.translatable("naufraghi.ending.sharks", payload.sharks()), 0xFFFFFFFF, 1.0F);
        line(Component.translatable("naufraghi.ending.anacondas", payload.anacondas()), 0xFFFFFFFF, 1.0F);
        line(Component.translatable("naufraghi.ending.deaths", payload.deaths()), 0xFFFFFFFF, 1.0F);
        gap();
        line("naufraghi.ending.tobia.1", 0xFFE9D9B4, 1.0F);
        line("naufraghi.ending.tobia.2", 0xFFE9D9B4, 1.0F);
        gap();
        line("naufraghi.ending.thanks", 0xFFE9B93A, 1.2F);
    }

    private static void line(String key, int color, float scale) {
        LINES.add(new Object[]{Component.translatable(key), color, scale});
    }

    private static void line(Component text, int color, float scale) {
        LINES.add(new Object[]{text, color, scale});
    }

    private static void gap() {
        LINES.add(new Object[]{Component.empty(), 0, 1.0F});
    }

    public static boolean playing() {
        return data != null;
    }

    private static float fade(float t, float in, float full, float out, float end) {
        if (t <= in || t >= end) {
            return 0.0F;
        }
        if (t < full) {
            return (t - in) / (full - in);
        }
        return t > out ? 1.0F - (t - out) / (end - out) : 1.0F;
    }

    public static void draw(GuiGraphicsExtractor g) {
        if (data == null) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        float t = (System.currentTimeMillis() - startMs) / 1000.0F;
        if (t > TICKS / 20.0F || mc.level == null) {
            data = null;
            return;
        }
        Font font = mc.font;
        int w = g.guiWidth();
        int h = g.guiHeight();
        // black in, black out
        float black = fade(t, 0.0F, 2.0F, 34.5F, 37.0F);
        g.fill(0, 0, w, h, ARGB.color((int) (255 * black), 4, 6, 10));
        // the sunset, from 6 seconds on
        float sun = fade(t, 6.0F, 9.0F, 33.0F, 35.0F);
        if (sunset && sun > 0.0F) {
            // cover the screen, keep the proportions (256x144), pixels sharp
            float scale = Math.max(w / 256.0F, h / 144.0F);
            int dw = Mth.ceil(256 * scale);
            int dh = Mth.ceil(144 * scale);
            int drift = (int) ((t - 6.0F) * 0.6F);
            g.blit(RenderPipelines.GUI_TEXTURED, SUNSET, (w - dw) / 2 - drift / 2, (h - dh) / 2, 0.0F, 0.0F, dw + drift, dh, 256, 144, 256, 144,
                    ARGB.color((int) (255 * sun), 255, 255, 255));
            g.fill(0, 0, w, h, ARGB.color((int) (90 * sun), 0, 0, 0));
        }
        // "SALVATI!" and the day
        float title = fade(t, 2.2F, 3.2F, 7.0F, 9.0F);
        if (title > 0.0F) {
            Component big = Component.translatable("naufraghi.ending.title");
            float s = 5.0F + (t - 2.2F) * 0.12F;
            text(g, font, big, w / 2.0F, h * 0.36F, s, ARGB.color((int) (255 * title), 233, 185, 58));
            float sub = fade(t, 3.6F, 4.4F, 7.0F, 9.0F);
            if (sub > 0.0F) {
                text(g, font, Component.translatable("naufraghi.ending.day", data.day()), w / 2.0F, h * 0.36F + 12.0F * s * 0.5F + 26.0F, 2.0F,
                        ARGB.color((int) (255 * sub), 255, 255, 255));
            }
        }
        // the titles scroll up from 10 to 30 seconds
        if (t > 10.0F && t < 31.5F) {
            float total = 0.0F;
            for (Object[] l : LINES) {
                total += 14.0F * (Float) l[2] + 4.0F;
            }
            float k = (t - 10.0F) / 20.0F;
            float y = h + 10.0F - k * (h + total + 30.0F);
            for (Object[] l : LINES) {
                float s = (Float) l[2];
                Component c = (Component) l[0];
                if (y > -30.0F && y < h + 10.0F && !c.getString().isEmpty()) {
                    float edge = Math.min(1.0F, Math.min((y + 20.0F) / 40.0F, (h - y) / 40.0F));
                    text(g, font, c, w / 2.0F, y, 1.6F * s, ARGB.color((int) (255 * Mth.clamp(edge, 0.0F, 1.0F)), ARGB.red((Integer) l[1]),
                            ARGB.green((Integer) l[1]), ARGB.blue((Integer) l[1])));
                }
                y += 14.0F * s * 1.6F + 6.0F;
            }
        }
        // the name of the game, at the end
        float end = fade(t, 30.5F, 31.5F, 34.0F, 35.5F);
        if (end > 0.0F) {
            int a = (int) (255 * end);
            if (logo) {
                float scale = Math.min(2.0F, w / 320.0F);
                int lw = (int) (256 * scale);
                int lh = (int) (64 * scale);
                g.blit(RenderPipelines.GUI_TEXTURED, LOGO, (w - lw) / 2, (int) (h * 0.4F) - lh / 2, 0.0F, 0.0F, lw, lh, 256, 64, 256, 64,
                        ARGB.color(a, 255, 255, 255));
            } else {
                text(g, font, Component.literal("NAUFRAGHI"), w / 2.0F, h * 0.38F, 5.0F, ARGB.color(a, 233, 185, 58));
            }
            text(g, font, Component.translatable("naufraghi.ending.end"), w / 2.0F, h * 0.4F + 70.0F, 1.6F, ARGB.color(a, 255, 255, 255));
        }
    }

    /** Text centred on x, its top at y, at a scale. */
    private static void text(GuiGraphicsExtractor g, Font font, Component c, float x, float y, float scale, int color) {
        if (ARGB.alpha(color) < 6) {
            return;
        }
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(scale, scale);
        g.text(font, c, -font.width(c) / 2, 0, color, true);
        g.pose().popMatrix();
    }
}
