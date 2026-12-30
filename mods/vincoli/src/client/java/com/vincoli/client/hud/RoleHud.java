package com.vincoli.client.hud;

import com.vincoli.client.ClientGame;
import com.vincoli.vincolo.Vincolo;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;

/** Above the hotbar, always: what I have, with its symbol and its name. */
public final class RoleHud {
    private RoleHud() {
    }

    static final int HEIGHT = 16;
    /** From the bottom: over the hearts, the armour and vanilla's line of text. */
    static final int UP = 91;

    static void draw(GuiGraphicsExtractor g, float partial) {
        Minecraft mc = Minecraft.getInstance();
        int mask = ClientGame.mine();
        if (mask == 0 || mc.player == null || mc.level == null) {
            return;
        }
        Font font = mc.font;
        List<Vincolo> all = Vincolo.list(mask);
        boolean paused = ClientGame.paused();
        int width = -4;
        for (Vincolo v : all) {
            width += chip(font, v) + 4;
        }
        float scale = Math.min(1.0F, (g.guiWidth() - 12.0F) / Math.max(1, width));
        float hit = Titles.denied(partial);
        g.pose().pushMatrix();
        g.pose().translate(g.guiWidth() / 2.0F - width * scale / 2.0F, g.guiHeight() - UP + (1.0F - scale) * HEIGHT);
        g.pose().scale(scale, scale);
        int x = 0;
        for (Vincolo v : all) {
            int w = chip(font, v);
            int back = paused ? ARGB.color(150, 0x30, 0x30, 0x34) : ARGB.color(190, Mth.lerpInt(hit, 0x12, 0x70), 0x12, 0x18);
            g.fill(x, 0, x + w, HEIGHT, back);
            g.outline(x, 0, w, HEIGHT, 0xFF000000 | (paused ? 0x808080 : hit > 0.05F ? 0xE03030 : v.colour));
            Art.icon(g, v, x + 2.0F, 0.0F, 16.0F, paused ? 0x90FFFFFF : 0xFFFFFFFF);
            Component name = paused ? Component.literal(v.title().getString()).withColor(0xA0A0A0) : v.title();
            g.text(font, name, x + 20, 4, 0xFFFFFFFF);
            x += w + 4;
        }
        g.pose().popMatrix();
    }

    private static int chip(Font font, Vincolo v) {
        return font.width(v.title()) + 25;
    }
}
