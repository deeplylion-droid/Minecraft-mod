package com.naufraghi.client.hud;

import com.naufraghi.Naufraghi;
import com.naufraghi.data.ModData;
import com.naufraghi.data.Thirst;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;

/**
 * Ten water droplets above the food bar. When the bar is low the droplets tremble like the food bar
 * does when you are starving; the air bubbles move up a row to make room (HudMixin).
 */
public final class ThirstHud {
    private ThirstHud() {
    }

    private static final Identifier FULL = Naufraghi.id("hud/thirst_full");
    private static final Identifier HALF = Naufraghi.id("hud/thirst_half");
    private static final Identifier EMPTY = Naufraghi.id("hud/thirst_empty");
    private static int ticks;

    public static boolean visible(Player player) {
        Minecraft mc = Minecraft.getInstance();
        return mc.gameMode != null && mc.gameMode.canHurtPlayer() && player == mc.player;
    }

    public static void draw(GuiGraphicsExtractor g, Player player, int y, int xRight) {
        if (!visible(player)) {
            return;
        }
        ticks++;
        int level = ModData.thirst(player).level();
        for (int i = 0; i < 10; i++) {
            int x = xRight - i * 8 - 9;
            int yo = y;
            if (level <= 6 && (ticks / 3 + i * 7) % (level * 3 + 4) == 0) {
                yo += (i % 2 == 0) ? -1 : 1;
            }
            g.blitSprite(RenderPipelines.GUI_TEXTURED, EMPTY, x, yo, 9, 9);
            if (i * 2 + 1 < level) {
                g.blitSprite(RenderPipelines.GUI_TEXTURED, FULL, x, yo, 9, 9);
            } else if (i * 2 + 1 == level) {
                g.blitSprite(RenderPipelines.GUI_TEXTURED, HALF, x, yo, 9, 9);
            }
        }
    }

    public static int max() {
        return Thirst.MAX;
    }
}
