package com.chiride.client.hud;

import com.chiride.ChiRide;
import com.chiride.game.Temptation;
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

    static final Identifier FORBIDDEN = gui("vietato");
    static final Identifier FACES = gui("facce");
    static final Identifier METER = gui("risometro");
    static final Identifier HEART_ICON = gui("cuore");
    static final Identifier BROKEN = gui("cuore_perso");
    static final Identifier SAD_CLOWN = gui("fuori");
    static final Identifier VAR = gui("var");
    static final Identifier GUILTY = gui("timbro_riso");
    static final Identifier INNOCENT = gui("timbro_innocente");
    static final Identifier SIGN = gui("insegna");

    private static Identifier gui(String name) {
        return ChiRide.id("textures/gui/" + name + ".png");
    }

    public static Identifier icon(Temptation t) {
        return gui("tentazione_" + t.id);
    }

    private static final FontDescription SYMBOLS = new FontDescription.Resource(ChiRide.id("simboli"));
    public static final char HEART = '\ue000';
    public static final char LOST = '\ue001';
    public static final char NOSE = '\ue002';
    public static final char NO = '\ue003';
    public static final char SCREEN = '\ue004';
    private static final char FACE = '\ue005';
    public static final char CLOWN = '\ue009';

    /** Which of the four faces: straight, trembling, about to burst, laughing. */
    public static int mood(float meter) {
        return meter < 0.3F ? 0 : meter < 0.55F ? 1 : meter < 0.82F ? 2 : 3;
    }

    public static char face(float meter) {
        return (char) (FACE + mood(meter));
    }

    /** A picture inside a text (white, so it keeps its colours). */
    public static MutableComponent glyph(char c) {
        return Component.literal(String.valueOf(c)).withStyle(s -> s.withFont(SYMBOLS).withColor(0xFFFFFF));
    }

    /** A whole picture of {@code w} x {@code h} pixels, drawn {@code scale} times as big. */
    public static void draw(GuiGraphicsExtractor g, Identifier id, float x, float y, int w, int h, float scale, int colour) {
        piece(g, id, x, y, 0, 0, w, h, w, h, scale, colour);
    }

    /** A piece of a picture. */
    static void piece(GuiGraphicsExtractor g, Identifier id, float x, float y, int u, int v, int w, int h, int tw, int th, float scale, int colour) {
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(scale, scale);
        g.blit(RenderPipelines.GUI_TEXTURED, id, 0, 0, u, v, w, h, w, h, tw, th, colour);
        g.pose().popMatrix();
    }

    static void face(GuiGraphicsExtractor g, float meter, float x, float y, float size, int colour) {
        piece(g, FACES, x, y, mood(meter) * 24, 0, 24, 24, 96, 24, size / 24.0F, colour);
    }
}
