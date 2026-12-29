package com.elementi.client.hud;

import com.elementi.Elementi;
import com.elementi.element.Element;
import com.elementi.element.Exclusive;
import com.elementi.element.Power;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

/** The pictures of the HUD, at any size. */
public final class Art {
    private Art() {
    }

    static final int CARD_W = 80;
    static final int CARD_H = 112;

    static final Identifier SHEET = Elementi.id("textures/gui/hud_elemento.png");
    static final Identifier BACK = Elementi.id("textures/gui/carta_dorso.png");
    static final Identifier NO = Elementi.id("textures/gui/scudo_no.png");
    static final Identifier LOCK = Elementi.id("textures/gui/lucchetto.png");

    static Identifier card(Element e) {
        return Elementi.id("textures/gui/carta_" + e.id + ".png");
    }

    static Identifier symbol(Element e) {
        return Elementi.id("textures/gui/simbolo_" + e.id + ".png");
    }

    static Identifier power(Power p) {
        return Elementi.id("textures/gui/potere_" + p.element.id + (p.second() ? "_2" : "_1") + ".png");
    }

    static Identifier price(Element e) {
        return Elementi.id("textures/gui/prezzo_" + e.id + ".png");
    }

    static Identifier only(Exclusive x) {
        return Elementi.id("textures/gui/solo_" + x.element.id + ".png");
    }

    /** A whole picture of {@code w} x {@code h} pixels, drawn {@code scale} times as big. */
    static void draw(GuiGraphicsExtractor g, Identifier id, float x, float y, int w, int h, float scale, int colour) {
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(scale, scale);
        g.blit(RenderPipelines.GUI_TEXTURED, id, 0, 0, 0.0F, 0.0F, w, h, w, h, w, h, colour);
        g.pose().popMatrix();
    }

    /** A piece of the HUD's sheet. */
    static void sheet(GuiGraphicsExtractor g, int x, int y, int u, int v, int w, int h, int colour) {
        g.blit(RenderPipelines.GUI_TEXTURED, SHEET, x, y, u, v, w, h, w, h, 128, 64, colour);
    }
}
