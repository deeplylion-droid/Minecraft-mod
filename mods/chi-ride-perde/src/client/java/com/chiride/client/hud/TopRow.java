package com.chiride.client.hud;

import com.chiride.client.mixin.BossHealthOverlayAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** What is in the middle at the top (the temptation, the VAR), and what has to make room for it. */
public final class TopRow {
    private TopRow() {
    }

    /** Where it begins: under the bars of the bosses. */
    static int top() {
        return 4 + ((BossHealthOverlayAccessor) Minecraft.getInstance().gui.hud.getBossOverlay()).chiride$events().size() * 19;
    }

    /** How much the things that were in the middle at the top have to come down. */
    public static int below() {
        return Math.max(TemptHud.height(), VarHud.height());
    }

    /** How wide what is there now is. */
    private static int width() {
        return Math.max(TemptHud.width(), VarHud.width());
    }

    /** How much what is at the top on a side, as wide as {@code x} pixels, has to come down on a small screen. */
    public static int down(GuiGraphicsExtractor g, int x) {
        int w = width();
        if (w == 0 || g.guiWidth() / 2 - w / 2 >= x + 6) {
            return 0;
        }
        return top() - 4 + below();
    }
}
