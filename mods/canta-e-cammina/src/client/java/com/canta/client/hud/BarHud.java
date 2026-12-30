package com.canta.client.hud;

import com.canta.client.ClientShow;
import com.canta.client.mixin.BossHealthOverlayAccessor;
import com.canta.game.ShowData;
import com.canta.net.Net;
import com.canta.voice.Singing;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;

/** The rule of the video, in the middle at the top: green with "ANNA SINGS: MOVE!", red with "STOP!". Under it, for the singer, how loud she is. */
public final class BarHud {
    private BarHud() {
    }

    private static final int W = 240;
    private static final int H = 28;
    /** Pixels taken at the top when the bar is there. */
    public static final int HEIGHT = 34;

    /** Is there a bar at all? */
    public static boolean shown() {
        return switch (ClientShow.phase()) {
            case RUNNING, FINISHED -> true;
            default -> false;
        };
    }

    /** Where it begins: under the bars of the bosses. */
    private static int top() {
        return 4 + ((BossHealthOverlayAccessor) Minecraft.getInstance().gui.hud.getBossOverlay()).canta$events().size() * 19;
    }

    /** How much the things that were in the middle at the top have to come down. */
    public static int below() {
        return (shown() ? HEIGHT : 0) + (ClientShow.meter() != null ? 20 : 0);
    }

    /**
     * How much what is at the top on the left, as wide as {@code x} pixels, has to come down on a small screen: under the bar, and for the
     * singer also under her meter with its line of text.
     */
    public static int down(GuiGraphicsExtractor g, int x) {
        int middle = g.guiWidth() / 2;
        if (!shown() || middle - W / 2 >= x + 4) {
            return 0;
        }
        int under = top() - 4 + HEIGHT;
        return ClientShow.meter() != null && middle - 77 < x + 4 ? under + 26 : under;
    }

    private static Component text(boolean me) {
        String name = ClientShow.singer();
        if (ClientShow.phase() == ShowData.Phase.FINISHED) {
            return Component.translatable("canta.barra.drago");
        }
        if (ClientShow.flag(Net.PAUSED)) {
            return Component.translatable("canta.barra.pausa");
        }
        if (ClientShow.flag(Net.WAITING)) {
            return Component.translatable("canta.barra.aspetta", name.toUpperCase());
        }
        if (ClientShow.green()) {
            return me ? Component.translatable("canta.barra.verde.io") : Component.translatable("canta.barra.verde", name.toUpperCase());
        }
        return Component.translatable(me ? "canta.barra.rosso.io" : "canta.barra.rosso");
    }

    static void draw(GuiGraphicsExtractor g, float partial) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            return;
        }
        Font font = mc.font;
        int y = top();
        boolean me = ClientShow.meSinger();
        if (shown()) {
            boolean counts = ClientShow.counts();
            boolean green = ClientShow.green() || !counts;
            float age = ClientShow.lightAge() + partial;
            float time = mc.level.getGameTime() + partial;
            float pop = age < 7.0F ? 1.0F + 0.22F * Mth.sin(age / 7.0F * Mth.PI) * (1.0F - age / 9.0F) : 1.0F;
            float shake = !green && age < 9.0F ? Mth.sin(age * 2.7F) * 5.0F * (1.0F - age / 9.0F) : 0.0F;
            // in the green it dances, in the red it does not move
            float beat = green && counts ? Math.abs(Mth.sin(time * 0.31F)) * 1.6F : 0.0F;
            g.pose().pushMatrix();
            g.pose().translate(g.guiWidth() / 2.0F + shake, y + H / 2.0F - beat);
            g.pose().scale(pop, pop);
            int tint = counts || ClientShow.phase() == ShowData.Phase.FINISHED ? 0xFFFFFFFF : 0xFF9A9AA4;
            Art.draw(g, green ? Art.GREEN_BAR : Art.RED_BAR, -W / 2.0F, -H / 2.0F, W, H, 1.0F, tint);
            float light = green ? 1.0F : 1.0F + 0.1F * Mth.sin(time * 0.5F);
            Art.draw(g, green ? Art.GREEN_LIGHT : Art.RED_LIGHT, -W / 2.0F + 17.0F - 12.0F * light, -12.0F * light, 24, 24, light, tint);
            Component c = text(me);
            float scale = Text.fit(font, c, 172.0F, green ? 1.25F : me ? 1.25F : 1.7F);
            Text.centered(g, font, c, 0.0F, -4.0F * scale, scale, green ? 0xFFEAFFEA : 0xFFFFECEA);
            if (green && counts) {
                notes(g, time);
            }
            g.pose().popMatrix();
            y += HEIGHT;
        }
        Net.Meter m = ClientShow.meter();
        if (m != null) {
            meter(g, font, m, y);
        }
    }

    /** Two little notes that come out of the ends of the bar and go up. */
    private static void notes(GuiGraphicsExtractor g, float time) {
        for (int i = 0; i < 4; i++) {
            float t = (time / 34.0F + i * 0.25F) % 1.0F;
            float side = i % 2 == 0 ? -1.0F : 1.0F;
            float x = side * (W / 2.0F + 4.0F + t * 12.0F) + Mth.sin(t * 9.0F + i) * 3.0F;
            float a = Math.min(1.0F, 3.0F * t) * Math.min(1.0F, 2.5F * (1.0F - t));
            int rgb = Mth.hsvToRgb((i * 0.21F + time / 400.0F) % 1.0F, 0.45F, 1.0F);
            Art.draw(g, Art.note((int) (time / 34.0F + i * 0.25F) + i), x - 6.0F, 8.0F - t * 22.0F, 16, 16, 0.75F, ARGB.color((int) (255 * a), rgb));
        }
    }

    /** How loud she is and how loud she has to be; next to it, what the mod hears. */
    private static void meter(GuiGraphicsExtractor g, Font font, Net.Meter m, int y) {
        int x = g.guiWidth() / 2 - 52;
        int level = Mth.clamp(m.level(), 0, 100);
        int colour = m.hears() == Singing.SONG ? 0xFF58E070 : m.hears() == Singing.TALK ? 0xFFFFC840 : 0xFF8A93A8;
        g.fill(x - 16, y - 8, x + 108, y + 13, 0x70000000);
        Art.draw(g, Art.MICROPHONE, x - 15.0F, y - 3.0F, 16, 16, 0.8F, 0xFFFFFFFF);
        g.blit(RenderPipelines.GUI_TEXTURED, Art.METER, x, y, 0.0F, 0.0F, 104, 10, 104, 10, 128, 16);
        g.fill(x + 2, y + 2, x + 2 + level, y + 8, colour);
        g.fill(x + 2, y + 2, x + 2 + level, y + 4, ARGB.color(70, 0xFFFFFF));
        int at = x + 2 + Mth.clamp(m.threshold(), 0, 100);
        g.blit(RenderPipelines.GUI_TEXTURED, Art.METER, at - 3, y - 6, 112.0F, 0.0F, 7, 9, 7, 9, 128, 16);
        if (m.hears() == Singing.TALK) {
            Component c = Component.translatable("canta.volume.parla");
            float s = Text.fit(font, c, 150.0F, 1.0F);
            Text.centered(g, font, c, g.guiWidth() / 2.0F, y + 15.0F, s, 0xFFFFD870);
        }
    }
}
