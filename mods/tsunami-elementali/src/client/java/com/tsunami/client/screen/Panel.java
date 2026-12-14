package com.tsunami.client.screen;

import com.tsunami.Tsunami;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

/** The bunker's screens share the console's panel (248 x 180 at the top left of a 256 x 256 texture). */
final class Panel {
    private Panel() {
    }

    static final Identifier TEXTURE = Tsunami.id("textures/gui/console.png");
    static final int W = 248;
    static final int H = 180;

    static void draw(GuiGraphicsExtractor g, int x, int y) {
        g.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, x, y, 0, 0, W, H, W, H, 256, 256, 0xFFFFFFFF);
    }

    static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }
}
