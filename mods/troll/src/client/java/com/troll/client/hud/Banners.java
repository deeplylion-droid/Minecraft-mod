package com.troll.client.hud;

import com.troll.client.fx.Clock;
import java.util.ArrayDeque;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;

/** The big announcements, one after the other: a picture, a title, a line under it. */
public final class Banners {
    private Banners() {
    }

    public record Banner(@Nullable Identifier picture, int picW, int picH, Component title, Component line, int colour, int ticks) {
    }

    private static final ArrayDeque<Banner> QUEUE = new ArrayDeque<>();
    private static @Nullable Banner now;
    private static float since;

    public static void show(Banner b) {
        if (QUEUE.size() < 4) {
            QUEUE.add(b);
        }
    }

    public static void reset() {
        QUEUE.clear();
        now = null;
    }

    public static void draw(GuiGraphicsExtractor g, DeltaTracker delta) {
        float t = Clock.now(delta.getGameTimeDeltaPartialTick(false));
        if (now != null && t - since > (QUEUE.isEmpty() ? now.ticks : Math.min(now.ticks, 50))) {
            now = null;
        }
        if (now == null) {
            now = QUEUE.poll();
            since = t;
        }
        if (now == null) {
            return;
        }
        Font font = Minecraft.getInstance().font;
        float age = t - since;
        float in = Mth.clamp(age / 6.0F, 0.0F, 1.0F);
        float out = Mth.clamp((now.ticks - age) / 12.0F, 0.0F, 1.0F);
        float a = Math.min(in, out);
        if (a <= 0.03F) {
            return;
        }
        int w = g.guiWidth();
        int y = Math.round(g.guiHeight() * 0.17F);
        // it drops in with a little bounce
        float pop = age < 8.0F ? 1.0F + 0.25F * Mth.sin(in * Mth.PI) : 1.0F;
        int white = ARGB.color((int) (a * 255.0F), 0xFFFFFF);
        int col = ARGB.color((int) (a * 255.0F), now.colour);
        int back = ARGB.color((int) (a * 130.0F), 0x04101C);
        int half = Math.min(w / 2, Math.max(font.width(now.title), font.width(now.line) / 2) + 46);
        g.fillGradient(w / 2 - half, y + 20, w / 2 + half, y + 58, ARGB.color(0, 0x04101C), back);
        if (now.picture != null) {
            g.pose().pushMatrix();
            g.pose().translate(w / 2.0F, y + 8.0F);
            g.pose().scale(pop, pop);
            g.blit(RenderPipelines.GUI_TEXTURED, now.picture, -now.picW / 2, -now.picH / 2, 0, 0, now.picW, now.picH, now.picW, now.picH, now.picW, now.picH, white);
            g.pose().popMatrix();
        }
        float scale = Math.min(2.0F, (w - 20.0F) / Math.max(1, font.width(now.title)));
        g.pose().pushMatrix();
        g.pose().translate(w / 2.0F, y + 32.0F);
        g.pose().scale(scale * pop, scale * pop);
        g.centeredText(font, now.title, 0, -4, col);
        g.pose().popMatrix();
        g.centeredText(font, now.line, w / 2, y + 46, white);
    }
}
