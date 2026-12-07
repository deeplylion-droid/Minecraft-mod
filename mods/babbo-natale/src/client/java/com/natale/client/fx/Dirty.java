package com.natale.client.fx;

import com.natale.Natale;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;

/**
 * Reindeer poop on your screen: a splat hit close by covers the view, stays a few seconds, slides down
 * and fades (the Giant Reindeer's poop bombs).
 */
public final class Dirty {
    private Dirty() {
    }

    private static final Identifier[] SPLATS = {Natale.id("textures/gui/poop_splatter_0.png"), Natale.id("textures/gui/poop_splatter_1.png")};
    private static final int STAY = 100;
    private static final int FADE = 60;

    private static float amount;
    private static long startedAt;
    private static int variant;

    public static void splat(float strength) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || strength <= 0.0F) {
            return;
        }
        float now = left(mc, 0.0F);
        if (strength > now) {
            amount = Math.min(1.0F, strength);
            startedAt = mc.level.getGameTime();
            variant = mc.level.getRandom().nextInt(SPLATS.length);
        }
    }

    public static void reset() {
        amount = 0.0F;
    }

    private static float left(Minecraft mc, float partial) {
        if (mc.level == null || amount <= 0.0F) {
            return 0.0F;
        }
        float t = mc.level.getGameTime() - startedAt + partial;
        if (t < 0.0F || t > STAY + FADE) {
            return 0.0F;
        }
        return amount * (t < STAY ? 1.0F : 1.0F - (t - STAY) / FADE);
    }

    public static void hud(GuiGraphicsExtractor g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        float partial = delta.getGameTimeDeltaPartialTick(false);
        float a = left(mc, partial);
        if (a <= 0.0F) {
            return;
        }
        int w = g.guiWidth();
        int h = g.guiHeight();
        float t = mc.level.getGameTime() - startedAt + partial;
        // it slides down the screen
        int slide = Math.round(h * 0.12F * Math.min(1.0F, t / (STAY + FADE)));
        g.blit(RenderPipelines.GUI_TEXTURED, SPLATS[variant], 0, slide, 0, 0, w, h, 256, 256, 256, 256, ARGB.white(Math.min(1.0F, a * 1.15F)));
    }
}
