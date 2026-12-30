package com.canta.client.hud;

import com.canta.client.guide.GuideClient;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Everything on the screen, from the back to the front. */
public final class Huds {
    private Huds() {
    }

    public static void reset() {
        ScreenFx.reset();
        FinalHud.hide();
        Curtain.reset();
        Titles.reset();
        HeartsHud.reset();
    }

    public static void tick() {
        ScreenFx.tick();
        FinalHud.tick();
        Curtain.tick();
        Titles.tick();
        HeartsHud.tick();
    }

    public static void draw(GuiGraphicsExtractor g, DeltaTracker delta) {
        float partial = delta.getGameTimeDeltaPartialTick(false);
        ScreenFx.draw(g, partial);
        GuideClient.hud(g, delta);
        if (!FinalHud.onScreen()) {
            HeartsHud.draw(g, partial);
        }
        BarHud.draw(g, partial);
        GuideClient.celebration(g, delta);
        FinalHud.draw(g, partial);
        Titles.draw(g, partial);
        Curtain.draw(g, partial);
    }
}
