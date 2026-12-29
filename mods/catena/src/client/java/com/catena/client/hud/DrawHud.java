package com.catena.client.hud;

import com.catena.Catena;
import com.catena.ModSounds;
import com.catena.client.ClientGame;
import com.catena.client.Faces;
import com.catena.client.Sounds;
import com.catena.client.fx.Shake;
import com.catena.net.Net;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;

/** The draw of the couples: the faces spin in the iron frames, stop one after the other, and the chain closes with a clank. */
public final class DrawHud {
    private DrawHud() {
    }

    private static final Identifier FRAME = Catena.id("textures/gui/estrazione.png");
    private static final Identifier LINK = Catena.id("textures/gui/hud/maglia.png");
    private static final int W = 236;
    private static final int H = 52;
    /** Ticks into a row at which the first face stops, and the second (then the chain closes). */
    private static final float FIRST = 24.0F;
    private static final float SECOND = 38.0F;
    /** A couple made by hand: the two faces come in and slam. */
    private static final float SLAM = 16.0F;
    /** How long into its sound the padlock snaps (ticks). */
    private static final int SNAP = 12;

    private static Net.@Nullable Draw draw;
    private static int age;
    private static final List<UUID> POOL = new ArrayList<>();

    public static void receive(Net.Draw d) {
        draw = d;
        age = 0;
        POOL.clear();
        for (Net.Row r : d.rows()) {
            POOL.addAll(r.ids());
        }
    }

    public static void reset() {
        if (draw != null) {
            Sounds.stopLoop();
        }
        draw = null;
    }

    static boolean active() {
        return draw != null;
    }

    static void tick() {
        if (draw == null) {
            return;
        }
        int each = draw.each();
        for (int i = 0; i < draw.rows().size(); i++) {
            Net.Row r = draw.rows().get(i);
            int t = age - i * each;
            if (t == 4 && !r.chosen()) {
                Sounds.loop(ModSounds.DRAW, 0.8F);
            }
            if (!r.chosen() && t == (int) FIRST) {
                Sounds.ui(ModSounds.SHACKLE, 1.15F, 0.7F);
            }
            int closes = (int) (r.chosen() ? SLAM : SECOND);
            if (t == closes - SNAP) {
                Sounds.stopLoop();
                Sounds.ui(ModSounds.DRAWN, 1.0F, 1.0F);
            }
            if (t == closes) {
                Shake.start(0.5F, 8);
            }
        }
        age++;
        if (age > draw.rows().size() * each + 60) {
            reset();
        }
    }

    static void draw(GuiGraphicsExtractor g, float partial) {
        Net.Draw d = draw;
        Minecraft mc = Minecraft.getInstance();
        if (d == null || mc.level == null) {
            return;
        }
        Font font = mc.font;
        float now = age + partial;
        float in = Mth.clamp(now / 8.0F, 0.0F, 1.0F);
        g.fill(0, 0, g.guiWidth(), g.guiHeight(), ARGB.color((int) (190 * in), 8, 8, 12));
        int n = d.rows().size();
        float scale = Math.min(1.0F, Math.min((g.guiHeight() - 44.0F) / (n * (H + 5.0F)), (g.guiWidth() - 16.0F) / W));
        float total = n * (H + 5.0F) * scale;
        float top = Math.max(34.0F, (g.guiHeight() - total) / 2.0F + 8.0F);
        Text.centered(g, font, Component.translatable("catena.draw.title"), g.guiWidth() / 2.0F, top - 26.0F, 2.0F, ARGB.color((int) (255 * in), 0xFFFFFF));
        for (int i = 0; i < n; i++) {
            float t = now - i * d.each();
            if (t < 0.0F) {
                continue;
            }
            float slide = Mth.clamp(t / 7.0F, 0.0F, 1.0F);
            slide = 1.0F - (1.0F - slide) * (1.0F - slide);
            g.pose().pushMatrix();
            g.pose().translate(g.guiWidth() / 2.0F - W * scale / 2.0F + (1.0F - slide) * ((i & 1) == 0 ? -g.guiWidth() : g.guiWidth()), top + i * (H + 5.0F) * scale);
            g.pose().scale(scale, scale);
            row(g, font, d.rows().get(i), t);
            g.pose().popMatrix();
        }
    }

    private static void row(GuiGraphicsExtractor g, Font font, Net.Row r, float t) {
        float closes = r.chosen() ? SLAM : SECOND;
        boolean done = t >= closes;
        int rgb = ClientGame.rgb(r.id());
        g.blit(RenderPipelines.GUI_TEXTURED, FRAME, 0, 0, 0.0F, done ? 56.0F : 0.0F, W, H, W, H, 256, 128);
        if (done) {
            float flash = Mth.clamp(1.0F - (t - closes) / 8.0F, 0.0F, 1.0F);
            if (flash > 0.0F) {
                g.fill(0, 0, W, H, ARGB.color((int) (170 * flash), 0xFFFFFF));
            }
        }
        int people = r.ids().size();
        face(g, r, 0, 8, 8, 36, t, FIRST, -1.0F);
        face(g, r, people - 1, 192, 8, 36, t, SECOND, 1.0F);
        if (people > 2) {
            face(g, r, 1, 105, 8, 26, t, (FIRST + SECOND) / 2.0F, 0.0F);
        }
        // the chain between the two windows closes from both sides
        float grow = done ? Mth.clamp((t - closes) / 4.0F + 0.6F, 0.0F, 1.0F) : Mth.clamp(t / closes, 0.0F, 1.0F) * 0.42F;
        int links = 19;
        for (int i = 0; i < links; i++) {
            float k = (i + 0.5F) / links;
            float side = Math.min(k, 1.0F - k) * 2.0F;
            if (side > grow) {
                continue;
            }
            float lx = 50.0F + k * 136.0F - 4.0F;
            if (people > 2 && lx > 98.0F && lx < 130.0F) {
                continue;
            }
            float shake = done && t - closes < 10.0F ? Mth.sin(t * 3.0F + i) * (1.0F - (t - closes) / 10.0F) * 1.6F : 0.0F;
            g.pose().pushMatrix();
            g.pose().translate(lx, (people > 2 ? 15.0F : 10.0F) + shake);
            g.blit(RenderPipelines.GUI_TEXTURED, LINK, 0, 0, (i & 1) * 8.0F, 0.0F, 8, 8, 8, 8, 16, 8, i % 5 == 2 ? 0xFF000000 | rgb : 0xFFD8D8DC);
            g.pose().popMatrix();
        }
        // the names, then the name of the couple
        if (done) {
            float pop = 1.0F + 0.5F * Mth.clamp(1.0F - (t - closes) / 5.0F, 0.0F, 1.0F);
            Component names = Component.literal(String.join(people > 2 ? ", " : " + ", r.names()));
            Component ship = r.ship().isEmpty() ? names : Component.literal(r.ship()).withColor(rgb);
            float s = Text.fit(font, ship, 128.0F, people > 2 ? 1.2F : 1.7F);
            Text.centered(g, font, ship, 118.0F, (people > 2 ? 34.0F : 21.0F) - (pop - 1.0F) * 4.0F, s * pop, 0xFF000000 | rgb);
            if (!r.ship().isEmpty() && people < 3) {
                Text.centered(g, font, names, 118.0F, 38.0F, Text.fit(font, names, 128.0F, 0.75F), 0xFFC8C8C8);
            }
        }
    }

    /** A window: faces flicking by, slower and slower, until the right one. */
    private static void face(GuiGraphicsExtractor g, Net.Row r, int who, int x, int y, int size, float t, float stop, float from) {
        UUID id = r.ids().get(who);
        float slam = 0.0F;
        if (r.chosen()) {
            float k = Mth.clamp((t - 6.0F) / (SLAM - 6.0F), 0.0F, 1.0F);
            slam = from * 70.0F * (1.0F - k * k);
            if (t < 6.0F) {
                return;
            }
        } else if (t < stop) {
            float k = t / stop;
            float turns = (1.0F - (1.0F - k) * (1.0F - k)) * stop * 0.75F;
            id = POOL.isEmpty() ? id : POOL.get(Math.floorMod((int) turns * 5 + who * 3, POOL.size()));
            float roll = turns - (int) turns;
            if (r.chosen() || POOL.size() < 2) {
                roll = 0.0F;
            }
            // the reel: the next face pushes this one down
            int cut = Math.round(roll * size * 0.35F);
            Faces.draw(g, id, x, y, size, 0xFFB8B8B8);
            g.fill(x, y, x + size, y + cut, 0xA0000000);
            return;
        }
        float pop = Mth.clamp(1.0F - (t - stop) / 5.0F, 0.0F, 1.0F);
        g.pose().pushMatrix();
        g.pose().translate(x + size / 2.0F + slam, y + size / 2.0F);
        float s = 1.0F + 0.18F * pop;
        g.pose().scale(s, s);
        Faces.draw(g, id, -size / 2, -size / 2, size, -1);
        g.pose().popMatrix();
    }
}
