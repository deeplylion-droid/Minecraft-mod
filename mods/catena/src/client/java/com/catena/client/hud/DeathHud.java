package com.catena.client.hud;

import com.catena.Catena;
import com.catena.ModSounds;
import com.catena.client.ClientGame;
import com.catena.client.Faces;
import com.catena.client.NameTags;
import com.catena.client.Sounds;
import com.catena.client.fx.Shake;
import com.catena.net.Net;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;

/** You died together: both faces on their chain, what happened, and the stamp on the one whose fault it was. */
public final class DeathHud {
    private DeathHud() {
    }

    private static final Identifier STAMP = Catena.id("textures/gui/timbro_colpa.png");
    private static final Identifier LINK = Catena.id("textures/gui/hud/maglia.png");
    /** The stamp slams at this tick. */
    private static final int SLAM = 20;
    /** Ticks after the time to come back at which vanilla's screen shows again (nobody took him back). */
    private static final int SAFETY = 60;

    private static Net.@Nullable Death death;
    private static int age;
    private static boolean alive;

    public static void receive(Net.Death d) {
        death = d;
        age = 0;
        alive = false;
        Sounds.ui(ModSounds.DIED, 1.0F, 1.0F);
    }

    public static void reset() {
        death = null;
    }

    static boolean active() {
        return death != null;
    }

    /** Vanilla's death screen stays hidden while ours is on (and before it arrives, in a race). */
    public static boolean hidesVanilla() {
        Minecraft mc = Minecraft.getInstance();
        if (death != null) {
            return age < death.ticks() + SAFETY;
        }
        return mc.player != null && mc.player.deathTime < 12 && ClientGame.running() && ClientGame.mine() != null;
    }

    static void tick() {
        Net.Death d = death;
        if (d == null) {
            return;
        }
        age++;
        if (age == SLAM) {
            Sounds.ui(ModSounds.STAMP, 1.0F, 1.0F);
            Shake.start(1.0F, 10);
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && mc.player.isAlive() && age > 5) {
            if (!alive) {
                // back on his feet: the scene fades
                alive = true;
                age = Math.max(age, d.ticks());
            }
            if (age > d.ticks() + 12) {
                death = null;
            }
        } else if (age > d.ticks() + SAFETY + 200) {
            death = null;
        }
    }

    static void draw(GuiGraphicsExtractor g, float partial) {
        Net.Death d = death;
        Minecraft mc = Minecraft.getInstance();
        if (d == null || mc.level == null) {
            return;
        }
        Font font = mc.font;
        float t = age + partial;
        float in = Mth.clamp(t / 7.0F, 0.0F, 1.0F);
        float out = alive ? Mth.clamp(1.0F - (t - d.ticks()) / 11.0F, 0.0F, 1.0F) : 1.0F;
        float k = Math.min(in, out);
        if (k < 0.02F) {
            return;
        }
        int w = g.guiWidth();
        int h = g.guiHeight();
        int mid = w / 2;
        int a = (int) (255 * k);
        g.fill(0, 0, w, h, ARGB.color((int) (225 * k), 14, 6, 8));
        float top = h * 0.1F;
        Component title = Component.translatable(d.ids().size() > 2 ? "catena.death.title.all" : d.ids().size() > 1 ? "catena.death.title" : "catena.death.title.alone");
        Text.centered(g, font, title, mid, top, Text.fit(font, title, w - 20.0F, 2.4F), ARGB.color(a, 0xFF5548));
        Text.centered(g, font, d.cause(), mid, top + 26.0F, Text.fit(font, d.cause(), w - 20.0F, 1.0F), ARGB.color(a, 0xE8E0DC));
        // the faces on their chain
        int n = d.ids().size();
        int size = n > 4 ? 34 : n > 2 ? 44 : 56;
        int gap = n > 4 ? 12 : n > 2 ? 26 : 62;
        int width = n * size + (n - 1) * gap;
        float fy = h * 0.31F;
        float x0 = mid - width / 2.0F;
        float hit = t - SLAM;
        int rgb = ClientGame.rgb(d.couple());
        for (int i = 0; i + 1 < n; i++) {
            float lx = x0 + (i + 1) * size + i * gap;
            int links = Math.max(2, gap / 7);
            for (int j = 0; j < links; j++) {
                float s = (j + 0.5F) / links;
                float sag = 4.0F * s * (1.0F - s) * 7.0F;
                g.pose().pushMatrix();
                g.pose().translate(lx + s * gap - 4.0F, fy + size * 0.5F - 4.0F + sag);
                g.blit(RenderPipelines.GUI_TEXTURED, LINK, 0, 0, (j & 1) * 8.0F, 0.0F, 8, 8, 8, 8, 16, 8, ARGB.color(a, j % 3 == 1 ? rgb : 0xD0D0D4));
                g.pose().popMatrix();
            }
        }
        float gx = mid;
        for (int i = 0; i < n; i++) {
            float fx = x0 + i * (size + gap);
            boolean guilty = d.ids().get(i).equals(d.guilty());
            float push = guilty && hit >= 0.0F && hit < 6.0F ? 4.0F * (1.0F - hit / 6.0F) : 0.0F;
            if (guilty) {
                gx = fx + size / 2.0F;
            }
            g.pose().pushMatrix();
            g.pose().translate(fx, fy + push);
            g.fill(-2, -2, size + 2, size + 2, ARGB.color(a, guilty && hit > 0.0F ? 0xC03028 : 0x303036));
            Faces.draw(g, d.ids().get(i), 0, 0, size, ARGB.color(a, guilty && hit > 0.0F ? 0xFFA8A0 : 0xB0B0B8));
            g.pose().popMatrix();
        }
        if (hit > -3.0F && n > 1) {
            float s = Mth.clamp((hit + 3.0F) / 3.0F, 0.0F, 1.0F);
            float big = Mth.lerp(s, 3.2F, 1.0F) * size / 104.0F;
            g.pose().pushMatrix();
            // low on the face: the eyes of the culprit must be seen
            g.pose().translate(gx, fy + size * 0.93F);
            g.pose().rotate(-0.22F);
            g.pose().scale(big, big);
            g.blit(RenderPipelines.GUI_TEXTURED, STAMP, -128, -48, 0.0F, 0.0F, 256, 96, 256, 96, 256, 96, ARGB.white(s * k));
            g.pose().popMatrix();
        }
        for (int i = 0; i < n; i++) {
            Component name = Component.literal(d.names().get(i));
            Text.centered(g, font, name, x0 + i * (size + gap) + size / 2.0F, fy + size + 5.0F, Text.fit(font, name, size + gap - 4.0F, 1.0F), ARGB.color(a, 0xFFFFFF));
        }
        if (hit > 4.0F) {
            float s = Mth.clamp((hit - 4.0F) / 6.0F, 0.0F, 1.0F);
            Component line = Component.literal(d.line());
            float ly = fy + size + 34.0F;
            Text.centered(g, font, line, mid, ly, Text.fit(font, line, w - 24.0F, 1.45F), ARGB.color((int) (a * s), 0xFFD24A));
            Component count = Component.empty().append(NameTags.glyph(NameTags.SKULL)).append(" ")
                    .append(Component.translatable(d.deaths() == 1 ? "catena.death.count.one" : "catena.death.count", d.deaths(), d.faults(), d.guiltyName()));
            Text.centered(g, font, count, mid, ly + 20.0F, Text.fit(font, count, w - 24.0F, 1.0F), ARGB.color((int) (a * s), 0xC8C0C0));
        }
        // the time to come back
        float left = Mth.clamp(1.0F - t / Math.max(1, d.ticks()), 0.0F, 1.0F);
        int bw = 120;
        int by = h - 26;
        g.fill(mid - bw / 2 - 1, by - 1, mid + bw / 2 + 1, by + 5, ARGB.color((int) (200 * k), 0x000000));
        g.fill(mid - bw / 2, by, mid - bw / 2 + Math.round(bw * left), by + 4, ARGB.color(a, 0xD84A3C));
    }
}
