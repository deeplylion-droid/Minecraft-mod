package com.canta.client.hud;

import com.canta.Canta;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;

/** The pictures of the HUD, at any size, and the small ones that go inside a text. */
public final class Art {
    private Art() {
    }

    static final Identifier GREEN_BAR = Canta.id("textures/gui/barra_verde.png");
    static final Identifier RED_BAR = Canta.id("textures/gui/barra_rossa.png");
    static final Identifier GREEN_LIGHT = Canta.id("textures/gui/semaforo_verde.png");
    static final Identifier RED_LIGHT = Canta.id("textures/gui/semaforo_rosso.png");
    static final Identifier METER = Canta.id("textures/gui/volume.png");
    static final Identifier MICROPHONE = Canta.id("textures/gui/microfono.png");
    static final Identifier HEART = Canta.id("textures/gui/cuore_perso.png");
    static final Identifier TOMATO = Canta.id("textures/gui/pomodoro.png");

    static Identifier note(int i) {
        return Canta.id("textures/gui/nota_" + Math.floorMod(i, 4) + ".png");
    }

    private static final FontDescription ICONS = new FontDescription.Resource(Canta.id("icone"));
    public static final char GO = '\ue000';
    public static final char STOP = '\ue001';
    public static final char MIC = '\ue002';
    public static final char LOST = '\ue003';

    /** A picture inside a text (white, so it keeps its colours). */
    public static MutableComponent glyph(char c) {
        return Component.literal(String.valueOf(c)).withStyle(s -> s.withFont(ICONS).withColor(0xFFFFFF));
    }

    /** A whole picture of {@code w} x {@code h} pixels, drawn {@code scale} times as big. */
    static void draw(GuiGraphicsExtractor g, Identifier id, float x, float y, int w, int h, float scale, int colour) {
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(scale, scale);
        g.blit(RenderPipelines.GUI_TEXTURED, id, 0, 0, 0.0F, 0.0F, w, h, w, h, w, h, colour);
        g.pose().popMatrix();
    }
}
