package com.elementi.client.hud;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/** Text of any size. */
public final class Text {
    private Text() {
    }

    public static void centered(GuiGraphicsExtractor g, Font font, Component c, float x, float y, float scale, int colour) {
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(scale, scale);
        g.centeredText(font, c, 0, 0, colour);
        g.pose().popMatrix();
    }

    public static void left(GuiGraphicsExtractor g, Font font, Component c, float x, float y, float scale, int colour) {
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(scale, scale);
        g.text(font, c, 0, 0, colour);
        g.pose().popMatrix();
    }

    /** The size at which {@code c} fits in {@code width}, at most {@code most}. */
    public static float fit(Font font, Component c, float width, float most) {
        return Math.min(most, width / Math.max(1, font.width(c)));
    }
}
