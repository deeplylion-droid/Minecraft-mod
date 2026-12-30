package com.chiride.client.hud;

import com.chiride.client.guide.GuideClient;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Everything on the screen, from the back to the front. */
public final class Huds {
    private Huds() {
    }

    public static void reset() {
        ScreenFx.reset();
        FinalHud.hide();
        VarHud.reset();
        TemptHud.reset();
        Titles.reset();
        PeopleHud.reset();
    }

    public static void tick() {
        ScreenFx.tick();
        FinalHud.tick();
        VarHud.tick();
        TemptHud.tick();
        Titles.tick();
        PeopleHud.tick();
    }

    public static void draw(GuiGraphicsExtractor g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            return;
        }
        float partial = delta.getGameTimeDeltaPartialTick(false);
        ScreenFx.draw(g, partial);
        GuideClient.hud(g, delta);
        if (!FinalHud.onScreen()) {
            PeopleHud.draw(g, partial);
            MeterHud.draw(g, partial);
            TemptHud.draw(g, partial);
            VarHud.draw(g, partial);
        }
        GuideClient.celebration(g, delta);
        FinalHud.draw(g, partial);
        Titles.draw(g, partial);
    }
}
