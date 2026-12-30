package com.chiride.client.hud;

import com.chiride.ModSounds;
import com.chiride.client.ClientMatch;
import com.chiride.client.Sounds;
import com.chiride.game.Temptation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;

/** The sign of the temptation: big when it comes, then a small line with the time left. */
public final class TemptHud {
    private TemptHud() {
    }

    private static final int BIG = 74;
    /** The music begins when the drum roll and its ta-daa are over. */
    public static final int MUSIC = 30;

    private static @Nullable Temptation what;
    private static String by = "";
    private static int age = 1000;
    private static boolean music;

    public static void reset() {
        what = null;
        age = 1000;
        stopMusic();
    }

    private static void stopMusic() {
        if (music) {
            music = false;
            Sounds.stopLoop();
        }
    }

    static void begin(Temptation t, String ghost) {
        what = t;
        by = ghost;
        age = 0;
    }

    static void tick() {
        age++;
        boolean dance = ClientMatch.tempted(Temptation.DANCE);
        if (dance && !music && age >= MUSIC) {
            music = true;
            Sounds.loop(ModSounds.DANCE, 0.55F);
        } else if (!dance) {
            stopMusic();
        }
    }

    /** Ticks since the music began: one beat every ten. */
    public static float dancing(float partial) {
        return age - MUSIC + partial;
    }

    private static boolean big() {
        return what != null && age < BIG;
    }

    static int height() {
        return big() ? 52 : ClientMatch.tempt() != null ? 17 : 0;
    }

    static int width() {
        return big() ? 258 : ClientMatch.tempt() != null ? 120 : 0;
    }

    static void draw(GuiGraphicsExtractor g, float partial) {
        Font font = Minecraft.getInstance().font;
        int mid = g.guiWidth() / 2;
        int y = TopRow.top();
        if (big()) {
            float t = age + partial;
            float in = Mth.clamp(t / 7.0F, 0.0F, 1.0F);
            float out = Mth.clamp((BIG - t) / 7.0F, 0.0F, 1.0F);
            float drop = (1.0F - in) * (1.0F - in) * -60.0F + (1.0F - out) * (1.0F - out) * -60.0F;
            float swing = Mth.sin(t * 0.35F) * 0.05F * Math.max(0.0F, 1.0F - t / 40.0F);
            float s = Math.min(1.0F, (g.guiWidth() - 16.0F) / 256.0F);
            g.pose().pushMatrix();
            g.pose().translate(mid, y + drop);
            g.pose().rotate(swing);
            g.pose().scale(s, s);
            Art.draw(g, Art.SIGN, -128.0F, 0.0F, 256, 48, 1.0F, 0xFFFFFFFF);
            // the bulbs that run
            float glow = 0.5F + 0.5F * Mth.sin(t * 0.7F);
            Art.draw(g, Art.icon(what), -122.0F, 8.0F, 32, 32, 1.0F, 0xFFFFFFFF);
            Art.draw(g, Art.icon(what), 90.0F, 8.0F, 32, 32, 1.0F, 0xFFFFFFFF);
            Component name = Component.translatable("chiride.tentazione." + what.id);
            Component under = by.isEmpty() ? Component.translatable("chiride.tentazione." + what.id + ".sotto") : Component.translatable("chiride.tentazione.da", by);
            Text.centered(g, font, name, 0.0F, 12.0F, Text.fit(font, name, 162.0F, 1.5F), ARGB.color(255, Mth.lerpInt(glow, 0xFF, 0xFF), Mth.lerpInt(glow, 0xF0, 0xD8), Mth.lerpInt(glow, 0xB0, 0x50)));
            Text.centered(g, font, under, 0.0F, 28.0F, Text.fit(font, under, 162.0F, 0.95F), 0xFFFFFFFF);
            g.pose().popMatrix();
            return;
        }
        Temptation t = ClientMatch.tempt();
        if (t == null || VarHud.height() > 0) {
            return;
        }
        Component line = Component.translatable("chiride.tentazione." + t.id);
        int left = ClientMatch.temptLeft();
        g.fill(mid - 60, y, mid + 60, y + 14, 0xB0301838);
        g.fill(mid - 60, y + 13, mid - 60 + Math.round(120.0F * left / ClientMatch.temptAll()), y + 14, 0xFFFFC840);
        Art.draw(g, Art.icon(t), mid - 59.0F, y, 32, 32, 0.41F, 0xFFFFFFFF);
        Text.left(g, font, line, mid - 44.0F, y + 3.0F, Text.fit(font, line, 80.0F, 0.95F), 0xFFFFE8B0);
        Component n = Component.literal(String.valueOf((left + 19) / 20));
        g.text(font, n, mid + 57 - font.width(n), y + 3, 0xFFFFFFFF);
    }
}
