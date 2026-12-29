package com.catena.client.hud;

import com.catena.ModSounds;
import com.catena.client.Sounds;
import com.catena.mishap.Mishap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;

/** The mishaps go round on the screen and stop on one. */
public final class Roulette {
    private Roulette() {
    }

    private static final int CELL = 40;

    private static int winner = -1;
    private static int length;
    private static int age;
    private static int lastCell;

    public static void spin(int mishap, int ticks) {
        winner = mishap;
        length = Math.max(20, ticks);
        age = 0;
        lastCell = -1;
        Sounds.ui(ModSounds.MISHAP, 1.0F, 1.0F);
    }

    public static void reset() {
        winner = -1;
    }

    static boolean active() {
        return winner >= 0;
    }

    /** How many cells have gone by at {@code t}: fast, then slower and slower; it stops a bit before the end. */
    private static float travelled(float t) {
        float k = Mth.clamp(t / (length - 14.0F), 0.0F, 1.0F);
        float e = 1.0F - (float) Math.pow(1.0F - k, 3.0);
        return e * (Mishap.values().length * 4 + winner);
    }

    static void tick() {
        if (winner < 0) {
            return;
        }
        age++;
        int cell = Math.round(travelled(age));
        if (cell != lastCell && age < length - 10) {
            lastCell = cell;
            Sounds.ui(net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK.value(), 1.5F, 0.25F);
        }
        if (age > length + 3) {
            winner = -1;
        }
    }

    static void draw(GuiGraphicsExtractor g, float partial) {
        if (winner < 0) {
            return;
        }
        Font font = Minecraft.getInstance().font;
        float t = age + partial;
        float k = Math.min(Mth.clamp(t / 6.0F, 0.0F, 1.0F), Mth.clamp((length + 3.0F - t) / 5.0F, 0.0F, 1.0F));
        if (k < 0.02F) {
            return;
        }
        int mid = g.guiWidth() / 2;
        int y = Math.round(g.guiHeight() * 0.2F);
        int half = 2 * CELL + CELL / 2;
        Component title = Component.translatable("catena.roulette");
        Text.centered(g, font, title, mid, y - 18.0F, 1.6F, ARGB.color((int) (255 * k), 0xFFC04A));
        g.fill(mid - half - 3, y - 3, mid + half + 3, y + CELL + 3, ARGB.color((int) (220 * k), 0x141418));
        g.enableScissor(mid - half, y, mid + half, y + CELL);
        float at = travelled(t);
        int n = Mishap.values().length;
        int first = Mth.floor(at) - 3;
        for (int i = first; i <= first + 7; i++) {
            Mishap m = Mishap.values()[Math.floorMod(i, n)];
            float cx = mid + (i - at) * CELL;
            float near = Mth.clamp(1.0F - Math.abs(cx - mid) / (CELL * 0.9F), 0.0F, 1.0F);
            float s = 0.82F + 0.3F * near;
            g.pose().pushMatrix();
            g.pose().translate(cx, y + CELL / 2.0F);
            g.pose().scale(s, s);
            g.blit(RenderPipelines.GUI_TEXTURED, RaceHud.mishap(m.id), -16, -16, 0.0F, 0.0F, 32, 32, 32, 32, 32, 32, ARGB.color((int) ((120 + 135 * near) * k), 0xFFFFFF));
            g.pose().popMatrix();
        }
        g.disableScissor();
        boolean stopped = t > length - 14.0F;
        int c = stopped && ((int) (t / 2.0F) & 1) == 0 ? 0xFFFFFF : Mishap.values()[winner].color;
        g.outline(mid - CELL / 2, y - 2, CELL, CELL + 4, ARGB.color((int) (255 * k), c));
        g.outline(mid - CELL / 2 - 1, y - 3, CELL + 2, CELL + 6, ARGB.color((int) (255 * k), c));
    }
}
