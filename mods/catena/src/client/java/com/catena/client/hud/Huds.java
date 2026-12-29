package com.catena.client.hud;

import com.catena.client.guide.GuideClient;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Everything on the screen, from the back to the front. */
public final class Huds {
    private Huds() {
    }

    public static void reset() {
        MateHud.reset();
        ScreenFx.reset();
        DrawHud.reset();
        DeathHud.reset();
        Roulette.reset();
        FinalHud.hide();
        Titles.reset();
    }

    public static void tick() {
        DrawHud.tick();
        DeathHud.tick();
        Roulette.tick();
        FinalHud.tick();
        Titles.tick();
        HintHud.tick();
    }

    public static void draw(GuiGraphicsExtractor g, DeltaTracker delta) {
        float partial = delta.getGameTimeDeltaPartialTick(false);
        ScreenFx.draw(g, partial);
        if (DeathHud.active()) {
            DeathHud.draw(g, partial);
            return;
        }
        if (DrawHud.active()) {
            DrawHud.draw(g, partial);
            return;
        }
        GuideClient.hud(g, delta);
        RaceHud.draw(g, partial);
        MateHud.draw(g, partial);
        HintHud.draw(g, partial);
        GuideClient.celebration(g, delta);
        FinalHud.draw(g, partial);
        Roulette.draw(g, partial);
        Titles.draw(g, partial);
    }
}
