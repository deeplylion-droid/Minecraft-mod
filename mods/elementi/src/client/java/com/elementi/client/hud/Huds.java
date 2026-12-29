package com.elementi.client.hud;

import com.elementi.client.guide.GuideClient;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Everything on the screen, from the back to the front. */
public final class Huds {
    private Huds() {
    }

    public static void reset() {
        ScreenFx.reset();
        ElementHud.reset();
        CardsHud.reset();
        FinalHud.hide();
        Titles.reset();
    }

    public static void tick() {
        ElementHud.tick();
        CardsHud.tick();
        FinalHud.tick();
        Titles.tick();
    }

    public static void draw(GuiGraphicsExtractor g, DeltaTracker delta) {
        float partial = delta.getGameTimeDeltaPartialTick(false);
        ScreenFx.draw(g, partial);
        if (CardsHud.covers()) {
            CardsHud.draw(g, partial);
            return;
        }
        GuideClient.hud(g, delta);
        if (!FinalHud.onScreen()) {
            TeamHud.draw(g, partial);
        }
        ElementHud.draw(g, partial);
        GuideClient.celebration(g, delta);
        FinalHud.draw(g, partial);
        CardsHud.draw(g, partial);
        Titles.draw(g, partial);
    }
}
