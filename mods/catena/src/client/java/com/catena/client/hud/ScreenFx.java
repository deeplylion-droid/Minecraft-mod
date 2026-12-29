package com.catena.client.hud;

import com.catena.Catena;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;

/** What lands on the screen: a poop in the face, the flash of the electric chain. */
public final class ScreenFx {
    private ScreenFx() {
    }

    private static final Identifier SPLAT = Catena.id("textures/gui/schizzo.png");
    private static final int SPLAT_TICKS = 110;

    private static long splatAt = Long.MIN_VALUE / 2;
    private static float splatX;
    private static float splatY;
    private static float splatTurn;
    private static long zapAt = Long.MIN_VALUE / 2;

    public static void reset() {
        splatAt = zapAt = Long.MIN_VALUE / 2;
    }

    private static long now() {
        Minecraft mc = Minecraft.getInstance();
        return mc.level == null ? 0L : mc.level.getGameTime();
    }

    public static void splat() {
        splatAt = now();
        splatX = (float) (Math.random() - 0.5) * 0.12F;
        splatY = (float) (Math.random() - 0.5) * 0.1F;
        splatTurn = (float) (Math.random() * Math.PI * 2.0);
    }

    public static void zap() {
        zapAt = now();
    }

    static void draw(GuiGraphicsExtractor g, float partial) {
        long now = now();
        int w = g.guiWidth();
        int h = g.guiHeight();
        float zap = now - zapAt + partial;
        if (zap < 9.0F) {
            float k = 1.0F - zap / 9.0F;
            boolean on = ((int) (zap * 1.4F) & 1) == 0;
            g.fill(0, 0, w, h, ARGB.color((int) ((on ? 120 : 50) * k), 0xBF, 0xE6, 0xFF));
        }
        float age = now - splatAt + partial;
        if (age < SPLAT_TICKS) {
            float in = Mth.clamp(age / 2.5F, 0.0F, 1.0F);
            float out = Mth.clamp((SPLAT_TICKS - age) / 45.0F, 0.0F, 1.0F);
            float size = h * 1.05F * (0.55F + 0.45F * in);
            float slide = Math.max(0.0F, age - 14.0F) * 0.0011F * h;
            g.pose().pushMatrix();
            g.pose().translate(w * (0.5F + splatX), h * (0.47F + splatY) + slide);
            g.pose().rotate(splatTurn);
            g.pose().scale(size / 256.0F, size / 256.0F);
            g.blit(RenderPipelines.GUI_TEXTURED, SPLAT, -128, -128, 0.0F, 0.0F, 256, 256, 256, 256, 256, 256, ARGB.white(out));
            g.pose().popMatrix();
        }
    }
}
