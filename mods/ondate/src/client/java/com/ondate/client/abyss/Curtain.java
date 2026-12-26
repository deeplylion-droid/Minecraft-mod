package com.ondate.client.abyss;

import com.ondate.Ondate;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.phys.Vec3;

/**
 * The curtain of bubbles that covers the screen while the house leaves the surface (or comes back): it hides the change of
 * world, the loading screen included. And the wet glass when one's head is under the water that came in.
 */
public final class Curtain {
    private Curtain() {
    }

    private static final Identifier BUBBLES = Ondate.id("textures/gui/abisso/bolle.png");
    private static final Identifier WET = Ondate.id("textures/gui/abisso/vetro_bagnato.png");

    /** Milliseconds: it closes, stays at least, opens. */
    private static final int IN = 260;
    private static final int STAY = 2100;
    private static final int OUT = 1300;
    private static final int MOST = 14000;

    private static long since = -1L;
    private static long openAt = -1L;
    private static boolean down;
    private static float wet;
    private static boolean soaked;
    private static long last;

    static void start(boolean goingDown) {
        since = Util.getMillis();
        openAt = -1L;
        down = goingDown;
    }

    public static void clear() {
        since = -1L;
        wet = 0.0F;
        soaked = false;
    }

    static boolean closed() {
        return since >= 0L && Util.getMillis() - since > IN && openAt < 0L;
    }

    /** Is the world behind it ready? */
    private static boolean ready(Minecraft mc) {
        return mc.level != null && mc.player != null && mc.gui.screen() == null && AbyssClient.inSea() == down;
    }

    public static void draw(GuiGraphicsExtractor g) {
        if (since < 0L) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        long now = Util.getMillis();
        long age = now - since;
        if (openAt < 0L && age > IN + STAY && (ready(mc) || age > MOST)) {
            openAt = now;
        }
        float k = Mth.clamp(age / (float) IN, 0.0F, 1.0F);
        if (openAt >= 0L) {
            float t = (now - openAt) / (float) OUT;
            if (t >= 1.0F) {
                since = -1L;
                return;
            }
            k = 1.0F - t * t;
        }
        int W = g.guiWidth();
        int H = g.guiHeight();
        // the water behind the bubbles, darker at the bottom
        int a = (int) (255 * k);
        g.fillGradient(0, 0, W, H, ARGB.color(a, 34, 128, 168), ARGB.color(a, 4, 30, 62));
        float t = age / 1000.0F * (down ? 1.0F : -1.0F);
        layer(g, W, H, t * 260.0F, 24, 2.0F, k);
        layer(g, W, H, t * 430.0F, 70, 3.0F, k * 0.9F);
    }

    /** The tiling bubbles, running up (the house goes down) or down. */
    private static void layer(GuiGraphicsExtractor g, int W, int H, float up, int shift, float size, float alpha) {
        int step = Math.round(128 * size);
        int y0 = -Math.floorMod(Math.round(up), step);
        int c = ARGB.color((int) (255 * Mth.clamp(alpha, 0.0F, 1.0F)), 255, 255, 255);
        for (int y = y0; y < H; y += step) {
            for (int x = -shift; x < W; x += step) {
                g.blit(RenderPipelines.GUI_TEXTURED, BUBBLES, x, y, 0.0F, 0.0F, step, step, 128, 128, 128, 128, c);
            }
        }
    }

    /** Drops on the lens (under the rest of the HUD): when one comes out of the water, or stands by a jet. */
    public static void lens(GuiGraphicsExtractor g, float partial) {
        Minecraft mc = Minecraft.getInstance();
        boolean deep = AbyssClient.inSea() && AbyssClient.phase().deep() && mc.options.getCameraType().isFirstPerson() && mc.player != null && !mc.player.isSpectator();
        long now = Util.getMillis();
        float dt = Mth.clamp((now - last) / 1000.0F, 0.0F, 0.25F);
        last = now;
        if (deep && mc.player.isEyeInFluid(FluidTags.WATER)) {
            // the eyes are under: nothing on the glass, but it will be wet when they come out
            soaked = true;
            wet = Mth.approach(wet, 0.0F, dt * 4.0F);
        } else if (deep && (soaked || sprayed(mc))) {
            wet = Mth.approach(wet, 1.0F, dt * 5.0F);
            soaked &= wet < 1.0F;
        } else {
            wet = Mth.approach(wet, 0.0F, dt * (deep ? 0.22F : 2.0F));
            soaked = false;
        }
        if (wet > 0.01F) {
            g.blit(RenderPipelines.GUI_TEXTURED, WET, 0, 0, 0.0F, 0.0F, g.guiWidth(), g.guiHeight(), 256, 256, 256, 256,
                    ARGB.color((int) (150 * wet), 255, 255, 255));
        }
    }

    /** Is a jet of water hitting the face? */
    private static boolean sprayed(Minecraft mc) {
        Vec3 eye = mc.player.getEyePosition();
        for (AbyssClient.Hole h : AbyssClient.HOLES) {
            Vec3 at = Vec3.atCenterOf(h.pos()).add(Vec3.atLowerCornerOf(h.into().getUnitVec3i()).scale(1.3));
            if (at.distanceToSqr(eye) < 1.7 * 1.7) {
                return true;
            }
        }
        return false;
    }
}
