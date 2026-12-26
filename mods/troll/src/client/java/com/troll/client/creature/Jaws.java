package com.troll.client.creature;

import com.troll.Troll;
import com.troll.client.fx.Clock;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;

/** Two rows of teeth shutting on the screen: from inside, when you bite; around you, when you are bitten. */
public final class Jaws {
    private Jaws() {
    }

    private static final Identifier UP = Troll.id("textures/gui/creatura/fauci_su.png");
    private static final Identifier DOWN = Troll.id("textures/gui/creatura/fauci_giu.png");
    private static final float LENGTH = 11.0F;
    private static float at = -100.0F;
    private static float bitten = -100.0F;
    private static boolean wide;

    /** You bite. {@code big} = the block-crushing bite. */
    public static void bite(boolean big) {
        at = Clock.ticks();
        wide = big;
    }

    /** Something bit you. */
    public static void bitten() {
        bitten = Clock.ticks();
    }

    public static void reset() {
        at = -100.0F;
        bitten = -100.0F;
    }

    public static float redness(float partial) {
        float age = Clock.now(partial) - bitten;
        return age < 0.0F || age > 14.0F ? 0.0F : 1.0F - age / 14.0F;
    }

    public static void draw(GuiGraphicsExtractor g, float partial) {
        float age = Clock.now(partial) - at;
        if (age >= 0.0F && age < LENGTH) {
            teeth(g, age / LENGTH, wide ? 0.62F : 0.5F, 1.0F);
        }
    }

    /** Over everything, also for who is not the creature. */
    public static void drawBitten(GuiGraphicsExtractor g, float partial) {
        float hurt = Clock.now(partial) - bitten;
        if (hurt >= 0.0F && hurt < LENGTH) {
            float a = 1.0F - hurt / 14.0F;
            g.fill(0, 0, g.guiWidth(), g.guiHeight(), ARGB.color((int) (a * 90.0F), 0xB00010));
            teeth(g, Math.min(1.0F, 0.2F + hurt / LENGTH), 0.6F, 1.0F);
        }
    }

    /** {@code k} 0-1: open, snap (at 0.45), open again. */
    private static void teeth(GuiGraphicsExtractor g, float k, float reach, float alpha) {
        int w = g.guiWidth();
        int h = g.guiHeight();
        float shut = k < 0.45F ? (k / 0.45F) * (k / 0.45F) : 1.0F - (k - 0.45F) / 0.55F;
        int tall = Math.round(w * 96.0F / 256.0F * 0.8F);
        int y = Math.round(Mth.lerp(shut, -tall, h * reach - tall + 4.0F));
        int white = ARGB.color((int) (alpha * 255.0F), 0xFFFFFF);
        g.blit(RenderPipelines.GUI_TEXTURED, UP, 0, y, 0, 0, w, tall, 256, 96, 256, 96, white);
        int y2 = Math.round(Mth.lerp(shut, h, h - h * reach - 4.0F));
        g.blit(RenderPipelines.GUI_TEXTURED, DOWN, 0, y2, 0, 0, w, tall, 256, 96, 256, 96, white);
        // the inside of the mouth goes dark behind the teeth
        if (y > 0) {
            g.fill(0, 0, w, y, 0xFF1C0408);
        }
        if (y2 + tall < h) {
            g.fill(0, y2 + tall, w, h, 0xFF1C0408);
        }
    }
}
