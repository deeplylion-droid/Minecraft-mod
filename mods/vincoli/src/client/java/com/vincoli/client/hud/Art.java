package com.vincoli.client.hud;

import com.vincoli.Vincoli;
import com.vincoli.vincolo.Vincolo;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

/** The pictures of the HUD, at any size. */
public final class Art {
    private Art() {
    }

    static final int CARD_W = 80;
    static final int CARD_H = 112;

    static final Identifier BACK = Vincoli.id("textures/gui/carta_dorso.png");
    static final Identifier NO = Vincoli.id("textures/gui/non_puoi.png");
    static final Identifier LOCK = Vincoli.id("textures/gui/lucchetto.png");

    static Identifier card(Vincolo v) {
        return v.isJob() ? Vincoli.id("textures/gui/carta_" + v.id + ".png") : BACK;
    }

    static Identifier icon(Vincolo v) {
        return Vincoli.id("textures/gui/vincolo_" + v.id + ".png");
    }

    /** A whole picture of {@code w} x {@code h} pixels, drawn {@code scale} times as big. */
    static void draw(GuiGraphicsExtractor g, Identifier id, float x, float y, int w, int h, float scale, int colour) {
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(scale, scale);
        g.blit(RenderPipelines.GUI_TEXTURED, id, 0, 0, 0.0F, 0.0F, w, h, w, h, w, h, colour);
        g.pose().popMatrix();
    }

    /** The icon of a constraint, {@code size} pixels wide. */
    static void icon(GuiGraphicsExtractor g, Vincolo v, float x, float y, float size, int colour) {
        draw(g, icon(v), x, y, 32, 32, size / 32.0F, colour);
    }
}
