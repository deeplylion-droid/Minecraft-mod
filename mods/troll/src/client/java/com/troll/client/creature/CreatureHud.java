package com.troll.client.creature;

import com.troll.Troll;
import com.troll.client.fx.Clock;
import com.troll.creature.Creature;
import com.troll.creature.CreatureAir;
import com.troll.creature.CreatureAct;
import com.troll.creature.CreatureBody;
import com.troll.creature.CreatureFile;
import com.troll.creature.CreaturePower;
import com.troll.data.ModData;
import com.troll.net.Net;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;

/**
 * The creature's own HUD, in place of hotbar, hearts, food and air: the four powers with their recharge, the health,
 * the growth bar between its stage and the next, what it just ate, and the breath left when it is out of the water.
 */
public final class CreatureHud {
    private CreatureHud() {
    }

    private static final Identifier SLOTS = Troll.id("textures/gui/creatura/slot.png");
    private static final Identifier BAR = Troll.id("textures/gui/creatura/barra.png");
    private static final Identifier DROP = Troll.id("textures/gui/creatura/bolla.png");
    private static final Identifier SNOUT = Troll.id("textures/gui/creatura/muso.png");

    private record Bite(Component text, float at) {
    }

    private static final List<Bite> BITES = new ArrayList<>();
    private static float shown;
    private static float shownO;
    private static float health;
    private static float healthO;
    private static int stageShown = -1;
    private static float grewAt = -100.0F;

    static void reset() {
        BITES.clear();
        shown = shownO = 0.0F;
        stageShown = -1;
        health = healthO = 0.0F;
    }

    public static void ate(Net.Ate packet) {
        if (BITES.size() > 5) {
            BITES.remove(0);
        }
        float pts = packet.points();
        String n = pts >= 1.0F || pts == 0.0F ? String.valueOf(Math.round(pts)) : String.format(java.util.Locale.ITALIAN, "%.1f", pts);
        BITES.add(new Bite(Component.literal("+" + n + " ").withColor(0x9CFFB0).append(packet.what().copy().withColor(0xFFFFFF)), Clock.ticks()));
        grewAt = Clock.ticks();
    }

    static void tick(Minecraft mc) {
        LocalPlayer p = mc.player;
        Creature c = p == null ? null : p.getAttached(ModData.CREATURE);
        if (c == null) {
            stageShown = -1;
            return;
        }
        CreatureFile f = CreatureFile.client();
        float full = c.stage() >= f.last() ? 1.0F : Mth.clamp(c.growth() / Math.max(1.0F, f.stage(c.stage()).grow()), 0.0F, 1.0F);
        if (stageShown != c.stage()) {
            // a new stage: the bar starts again from the left
            stageShown = c.stage();
            shown = 0.0F;
        }
        shownO = shown;
        shown += (full - shown) * 0.2F;
        healthO = health;
        health += (Mth.clamp(p.getHealth() / Math.max(1.0F, p.getMaxHealth()), 0.0F, 1.0F) - health) * 0.35F;
        BITES.removeIf(b -> Clock.ticks() - b.at > 45.0F);
    }

    public static void draw(GuiGraphicsExtractor g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        Creature c = p == null ? null : p.getAttached(ModData.CREATURE);
        if (c == null || p.isSpectator()) {
            return;
        }
        float partial = delta.getGameTimeDeltaPartialTick(false);
        float t = Clock.now(partial);
        CreatureFile f = CreatureFile.client();
        Font font = mc.font;
        int w = g.guiWidth();
        int h = g.guiHeight();
        long now = p.level().getGameTime();
        int cx = w / 2;

        // the snout, low in the view, swaying with the swimming
        if (mc.options.getCameraType().isFirstPerson() && f.lookType() == null) {
            SharkPose pose = Swimmers.pose(p, partial);
            float k = 0.8F + Mth.clamp(pose.length, 0.0F, 9.0F) * 0.1F;
            float sway = Mth.sin(pose.swim * Mth.TWO_PI) * 5.0F * pose.going + pose.bend * 0.5F;
            float dive = pose.act == CreatureAct.BITE || pose.act == CreatureAct.CRUNCH ? -10.0F * Mth.sin(Mth.clamp(pose.actAge / 10.0F, 0.0F, 1.0F) * Mth.PI) : 0.0F;
            int sw = Math.round(176.0F * k);
            int sh = Math.round(66.0F * k);
            g.pose().pushMatrix();
            g.pose().translate(cx - sw / 2.0F + sway, h - sh * 0.72F - 6.0F + dive + Mth.sin(t * 0.09F) * 1.2F);
            g.blit(RenderPipelines.GUI_TEXTURED, SNOUT, 0, 0, 0, 0, sw, sh, 128, 48, 128, 48, 0xFFFFFFFF);
            g.pose().popMatrix();
        }
        Jaws.draw(g, partial);

        // powers
        int n = CreaturePower.ALL.length;
        int sx = cx - (n * 26 - 2) / 2;
        int sy = h - 27;
        for (int i = 0; i < n; i++) {
            power(g, font, p, f, c, i, sx + i * 26, sy, now, partial, t);
        }
        // growth
        int by = sy - 21;
        int bx = cx - 102;
        boolean last = c.stage() >= f.last();
        float full = Mth.lerp(partial, shownO, shown);
        g.blit(RenderPipelines.GUI_TEXTURED, BAR, bx, by, 0, 0, 204, 16, 204, 16, 256, 64, 0xFFFFFFFF);
        int fill = Math.round(200.0F * full);
        if (fill > 0) {
            g.blit(RenderPipelines.GUI_TEXTURED, BAR, bx + 2, by + 3, 0, last ? 32 : 16, fill, 10, fill, 10, 256, 64, 0xFFFFFFFF);
        }
        float flash = 1.0F - (t - grewAt) / 8.0F;
        if (flash > 0.0F && flash <= 1.0F) {
            g.fill(bx + 2, by + 3, bx + 2 + fill, by + 13, ARGB.color((int) (flash * 150.0F), 0xFFFFFF));
        }
        int body = SharkModels.body(c.stage(), f.last());
        icon(g, CreatureClient.stage(body), bx - 36, by, 0xFFFFFFFF);
        if (!last) {
            icon(g, CreatureClient.stage(SharkModels.body(c.stage() + 1, f.last())), bx + 208, by, 0xFF4A6A80);
        }
        Component words = last ? Component.literal(CreatureBody.stage(p).name())
                : Component.literal(Math.round(c.growth()) + " / " + Math.round(f.stage(c.stage()).grow()));
        g.pose().pushMatrix();
        g.pose().translate(cx, by + 5.0F);
        g.pose().scale(0.8F, 0.8F);
        g.centeredText(font, words, 0, 0, 0xFFFFFFFF);
        g.pose().popMatrix();
        // health, in the same frame
        int hy = by - 13;
        float hp = Mth.lerp(partial, healthO, health);
        g.fill(cx - 82, hy, cx + 82, hy + 9, 0xD0040A12);
        int col = hp > 0.5F ? 0xFFE04048 : hp > 0.25F || ((int) (t / 4.0F) & 1) == 0 ? 0xFFF05030 : 0xFFFFFFFF;
        int hw = Math.round(162.0F * hp);
        g.fillGradient(cx - 81, hy + 1, cx - 81 + hw, hy + 8, col, ARGB.multiply(col, 0xFFA0A0A0));
        g.outline(cx - 82, hy, 164, 9, 0xFF88A8B8);
        g.pose().pushMatrix();
        g.pose().translate(cx, hy + 1.6F);
        g.pose().scale(0.75F, 0.75F);
        g.centeredText(font, Component.literal(Mth.ceil(p.getHealth()) + " / " + Mth.ceil(p.getMaxHealth())), 0, 0, 0xFFFFFFFF);
        g.pose().popMatrix();
        // breath
        CreatureAir air = p.getAttached(ModData.CREATURE_AIR);
        CreatureFile.Stage s = CreatureBody.stage(p);
        if (air != null && s.dry() > 0) {
            int left = air.at(now, s.dry());
            if (air.dry() || left < s.dry()) {
                breath(g, font, cx, hy - 14, left / (float) s.dry(), left, air.dry(), t);
            }
        }
        // what it ate
        int ey = by + 2;
        for (int i = BITES.size() - 1; i >= 0; i--) {
            Bite b = BITES.get(i);
            float age = t - b.at;
            float a = Mth.clamp((45.0F - age) / 15.0F, 0.0F, 1.0F);
            if (a > 0.05F) {
                g.text(font, b.text, cx + 146, ey - Math.round(Math.min(age, 6.0F)) - (BITES.size() - 1 - i) * 10, ARGB.color((int) (a * 255.0F), 0xFFFFFF));
            }
        }
    }

    private static void icon(GuiGraphicsExtractor g, Identifier id, int x, int y, int colour) {
        g.blit(RenderPipelines.GUI_TEXTURED, id, x, y, 0, 0, 32, 16, 32, 16, 32, 16, colour);
    }

    private static void power(GuiGraphicsExtractor g, Font font, LocalPlayer p, CreatureFile f, Creature c, int i, int x, int y, long now, float partial, float t) {
        CreaturePower power = CreaturePower.ALL[i];
        boolean open = f.unlocked(power, c.stage());
        long wait = ModData.creatureReadyAt(p, i) - now;
        boolean ready = open && wait <= 0;
        int frame = !open ? 3 : wait > 0 ? 2 : 1;
        g.blit(RenderPipelines.GUI_TEXTURED, SLOTS, x, y, frame * 24, 0, 24, 24, 24, 24, 96, 24, 0xFFFFFFFF);
        Identifier icon = Troll.id("textures/gui/power/" + power.id + ".png");
        if (open) {
            g.blit(RenderPipelines.GUI_TEXTURED, icon, x + 3, y + 3, 0, 0, 18, 18, 32, 32, 32, 32, ready ? 0xFFFFFFFF : 0xFF6A7480);
            if (wait > 0) {
                float k = Mth.clamp((wait - partial) / Math.max(1.0F, f.power(power).cooldown()), 0.0F, 1.0F);
                g.fill(x + 3, y + 21 - Math.round(18.0F * k), x + 21, y + 21, 0x90000814);
                g.centeredText(font, Component.literal(String.valueOf((wait + 19) / 20)), x + 12, y + 8, 0xFFFFE080);
            }
        }
        if (i == CreatureClient.selected()) {
            int pulse = 190 + (int) (50 * Mth.sin(t * 0.25F));
            g.outline(x - 1, y - 1, 26, 26, ARGB.color(pulse, open ? 0xFFFFFF : 0x808890));
        }
        g.pose().pushMatrix();
        g.pose().translate(x + 2.0F, y + 1.5F);
        g.pose().scale(0.65F, 0.65F);
        g.text(font, Component.literal(String.valueOf(i + 1)), 0, 0, open ? 0xFFE8F8FF : 0xFF707880);
        g.pose().popMatrix();
    }

    /** Ten drops that go out one by one, and the seconds. */
    private static void breath(GuiGraphicsExtractor g, Font font, int cx, int y, float left, int ticks, boolean dry, float t) {
        int n = 10;
        int x = cx - n * 11 / 2 - 8;
        float have = left * n;
        for (int i = 0; i < n; i++) {
            float a = Mth.clamp(have - i, 0.0F, 1.0F);
            int bob = dry && left < 0.35F ? Math.round(Mth.sin(t * 0.9F + i) * 1.4F) : 0;
            g.blit(RenderPipelines.GUI_TEXTURED, DROP, x + i * 11, y + bob, 0, 0, 11, 11, 16, 16, 16, 16, a > 0.0F ? ARGB.color(90 + (int) (165 * a), 0xFFFFFF) : 0x50303840);
        }
        int colour = left < 0.35F && ((int) (t / 5.0F) & 1) == 0 ? 0xFFFF5040 : 0xFFD8F4FF;
        g.text(font, Component.literal((ticks + 19) / 20 + " s"), x + n * 11 + 4, y + 2, colour);
        if (dry && left <= 0.0F) {
            g.centeredText(font, Component.translatable("troll.creature.hud.dry"), cx, y - 11, 0xFFFF5040);
        }
    }
}
