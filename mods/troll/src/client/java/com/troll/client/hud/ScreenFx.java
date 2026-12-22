package com.troll.client.hud;

import com.troll.Troll;
import com.troll.client.ClientState;
import com.troll.client.TrollClient;
import com.troll.client.render.Tint;
import com.troll.config.TrollConfig;
import com.troll.data.Status;
import com.troll.item.AntivirusItem;
import com.troll.power.Power;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;

import java.util.Locale;

/**
 * What a player's own screen does: the picture breaking when a trick hits him, the tricks working on
 * him with their time (inverted controls, ghost blocks, floating), the lag, the antivirus installing
 * and protecting, and the king's big "you are the glitch" moment. Drawn over everything, even with the
 * HUD hidden: it is part of the picture, not of the interface.
 */
public final class ScreenFx {
    private ScreenFx() {
    }

    private static final Identifier FRAME = Troll.id("textures/gui/antivirus_frame.png");
    private static final Identifier SPINNER = Troll.id("textures/gui/lag_spinner.png");
    private static final Identifier PING = Troll.id("textures/gui/ping.png");
    private static final Identifier SHIELD = Troll.id("textures/gui/power/antivirus.png");
    private static final Identifier[] NOISE = {Troll.id("textures/gui/glitch_noise_0.png"), Troll.id("textures/gui/glitch_noise_1.png"),
            Troll.id("textures/gui/glitch_noise_2.png"), Troll.id("textures/gui/glitch_noise_3.png")};
    private static final Identifier[] ICONS = new Identifier[Power.ALL.length];

    static {
        for (Power p : Power.ALL) {
            ICONS[p.ordinal()] = Troll.id("textures/gui/power/" + p.id + ".png");
        }
    }

    private static final int NW = 256;
    private static final int NH = 144;
    private static final int GREEN = 0xFF60FF90;
    /** The lines about the tricks working on you: a bit bigger than the vanilla text, the viewers read them too. */
    private static final float LABEL = 1.25F;

    private static int clock;
    private static int glitchFrom = -1000;
    private static int glitchUntil = -1000;
    private static int hitAt = -1000;
    private static Power hitBy;
    private static int blockedAt = -1000;
    private static int protectedAt = -1000;
    private static int shuffledAt = -1000;
    private static int crownedAt = -1000;
    private static float shake;
    private static float oShake;

    public static void reset() {
        glitchFrom = glitchUntil = hitAt = blockedAt = protectedAt = shuffledAt = crownedAt = -1000;
        shake = oShake = 0.0F;
    }

    // ------------------------------------------------------------------ events

    public static void glitch(int ticks) {
        if (clock + ticks > glitchUntil) {
            glitchUntil = clock + ticks;
            glitchFrom = clock;
        }
    }

    public static void jolt(float amount) {
        shake = Math.min(2.5F, Math.max(shake, amount));
    }

    public static void hit(Power p) {
        hitAt = clock;
        hitBy = p;
    }

    public static void blocked() {
        blockedAt = clock;
    }

    public static void protectedNow() {
        protectedAt = clock;
    }

    public static void shuffled() {
        shuffledAt = clock;
        glitch(14);
    }

    public static void crowned() {
        crownedAt = clock;
    }

    public static void tick() {
        clock++;
        oShake = shake;
        shake *= 0.8F;
        if (shake < 0.01F) {
            shake = 0.0F;
        }
    }

    /** The shader breaking the picture: steady at first, then it comes and goes like a bad signal. */
    public static boolean glitchOn() {
        if (clock >= glitchUntil) {
            return false;
        }
        float t = (clock - glitchFrom) / (float) Math.max(1, glitchUntil - glitchFrom);
        return t < 0.45F || Mth.frac(Mth.sin(clock * 12.9898F) * 43758.547F) > (t - 0.45F) * 1.6F;
    }

    public static float shake(float partial) {
        return Mth.lerp(partial, oShake, shake);
    }

    public static float time(float partial) {
        return clock + partial;
    }

    // ------------------------------------------------------------------ drawing

    public static void draw(GuiGraphicsExtractor g, float partial) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) {
            return;
        }
        int w = g.guiWidth();
        int h = g.guiHeight();
        long now = mc.level.getGameTime();
        Status s = ClientState.status();
        TrollConfig cfg = ClientState.config;
        float t = clock + partial;

        if (s.ghost(now)) {
            // everything is a bit colder and paler when the ground no longer holds you
            float k = 0.5F + 0.5F * Mth.sin(t * 0.25F);
            g.fill(0, 0, w, h, ARGB.color((int) (26 + 14 * k), 0xA0, 0xE8, 0xFF));
        }
        if (s.immune(now)) {
            float fade = Mth.clamp((s.immuneUntil() - now) / 30.0F, 0.0F, 1.0F);
            float pulse = 0.45F + 0.15F * Mth.sin(t * 0.12F);
            g.blit(RenderPipelines.GUI_TEXTURED, FRAME, 0, 0, 0, 0, w, h, 256, 144, 256, 144,
                    ARGB.color((int) (255 * pulse * (0.4F + 0.6F * fade)), 255, 255, 255));
        }
        if (s.lagging(now)) {
            lag(g, mc.font, w, h, t);
        }
        if (glitchOn()) {
            noise(g, w, h, t);
        }
        if (clock - shuffledAt < 16) {
            hotbar(g, w, h, t);
        }
        effects(g, mc.font, w, h, s, now, cfg, t);
        if (s.installUntil() > now) {
            install(g, mc.font, w, h, 1.0F - (s.installUntil() - now - partial) / AntivirusItem.INSTALL_TICKS, t);
        }
        if (clock - blockedAt < 26) {
            blockedFlash(g, mc.font, w, h, clock - blockedAt + partial);
        }
        if (clock - hitAt < 34 && hitBy != null) {
            hitLabel(g, mc.font, w, h, clock - hitAt + partial, cfg);
        }
        if (clock - crownedAt < 100) {
            crownedTitle(g, mc.font, w, h, clock - crownedAt + partial, cfg);
        }
    }

    /** Torn slices and coloured blocks over the whole picture, a new arrangement every couple of ticks. */
    private static void noise(GuiGraphicsExtractor g, int w, int h, float t) {
        long seed = (long) (t / 2.0F);
        float left = Mth.clamp((glitchUntil - t) / 12.0F, 0.0F, 1.0F);
        int frame = (int) Math.floorMod(seed * 7, 4L);
        float ox = (rnd(seed, 1) - 0.5F) * 14.0F;
        g.blit(RenderPipelines.GUI_TEXTURED, Tint.of(NOISE[frame]), (int) ox - 8, 0, 0, 0, w + 16, h, NW, NH, NW, NH,
                ARGB.color((int) (150 * (0.35F + 0.65F * left)), 255, 255, 255));
        int bars = 3 + (int) (rnd(seed, 2) * 6);
        for (int i = 0; i < bars; i++) {
            int y = (int) (rnd(seed, 10 + i) * h);
            int bh = 1 + (int) (rnd(seed, 30 + i) * h * 0.05F);
            int x = (int) ((rnd(seed, 50 + i) - 0.2F) * w);
            int bw = (int) (w * (0.1F + rnd(seed, 70 + i) * 0.7F));
            int c = switch ((int) (rnd(seed, 90 + i) * 5)) {
                case 0 -> 0xFFFFFF;
                case 1 -> 0x000000;
                case 2 -> ClientState.config.color2();
                default -> ClientState.config.color();
            };
            g.fill(x, y, x + bw, y + bh, ARGB.color((int) (110 * left * (0.3F + 0.7F * rnd(seed, 110 + i))), c));
        }
    }

    private static float rnd(long seed, int salt) {
        long x = seed * 341873128712L + salt * 132897987541L;
        x = (x ^ (x >>> 13)) * 1274126177L;
        x ^= x >>> 16;
        return (x & 0xFFFFF) / (float) 0x100000;
    }

    /** The hotbar being shaken like a snow globe. */
    private static void hotbar(GuiGraphicsExtractor g, int w, int h, float t) {
        long seed = (long) (t / 2.0F) + 999;
        int x0 = w / 2 - 91;
        int y0 = h - 23;
        for (int i = 0; i < 9; i++) {
            float k = rnd(seed, i);
            int bx = x0 + i * 20 + 2 + (int) ((rnd(seed, 20 + i) - 0.5F) * 8.0F);
            int c = i % 2 == 0 ? ClientState.config.color() : ClientState.config.color2();
            g.fill(bx, y0 + 2 + (int) (k * 12.0F), bx + 16, y0 + 4 + (int) (k * 12.0F) + (int) (rnd(seed, 40 + i) * 5.0F),
                    ARGB.color(170, c));
        }
    }

    /** Frozen: darker, a spinner in the middle and a ping nobody wants to see. */
    private static void lag(GuiGraphicsExtractor g, Font font, int w, int h, float t) {
        g.fill(0, 0, w, h, 0x48000010);
        int frame = (int) (t / 2.0F) % 8;
        int cx = w / 2;
        int cy = h / 2 - 34;
        g.blit(RenderPipelines.GUI_TEXTURED, SPINNER, cx - 16, cy - 16, 0, frame * 32, 32, 32, 32, 32, 32, 256, 0xFFFFFFFF);
        int ping = 900 + (int) (rnd((long) (t / 3.0F), 5) * 9000.0F);
        Component text = Component.literal(ping + " ms");
        int tw = font.width(text) + 12;
        g.blit(RenderPipelines.GUI_TEXTURED, PING, cx - tw / 2, cy + 20, 0, 0, 10, 10, 16, 16, 16, 16, 0xFFFF4040);
        g.text(font, text, cx - tw / 2 + 12, cy + 21, 0xFFFF6060);
        g.centeredText(font, Component.translatable("troll.lag.reconnecting"), cx, cy + 34, 0xFFE0E0E0);
    }

    /** One line for each trick working on you now, with its icon and the seconds left. */
    private static void effects(GuiGraphicsExtractor g, Font font, int w, int h, Status s, long now, TrollConfig cfg, float t) {
        int y = 34;
        if (s.inverted(now)) {
            y = effect(g, font, w, y, Power.INVERTITI, cfg, s.invertedUntil() - now, t);
        }
        if (s.ghost(now)) {
            y = effect(g, font, w, y, Power.FANTASMA, cfg, s.ghostUntil() - now, t);
        }
        if (s.floating(now)) {
            y = effect(g, font, w, y, Power.FLUTTUA, cfg, s.floatUntil() - now, t);
        }
        if (s.immune(now)) {
            Component label = Component.translatable("troll.antivirus.active", (s.immuneUntil() - now + 19) / 20);
            int tw = font.width(label) + 20;
            int x = -tw / 2;
            g.pose().pushMatrix();
            g.pose().translate(w / 2.0F, y);
            g.pose().scale(LABEL, LABEL);
            g.blit(RenderPipelines.GUI_TEXTURED, SHIELD, x, 0, 0, 0, 16, 16, 32, 32, 32, 32, 0xFFFFFFFF);
            g.text(font, label, x + 20, 4, GREEN);
            float k = Mth.clamp((s.immuneUntil() - now) / Math.max(1.0F, cfg.antivirusSeconds() * 20.0F), 0.0F, 1.0F);
            g.fill(x, 17, x + tw, 18, 0x80102010);
            g.fill(x, 17, x + (int) (tw * k), 18, GREEN);
            g.pose().popMatrix();
        }
    }

    private static int effect(GuiGraphicsExtractor g, Font font, int w, int y, Power p, TrollConfig cfg, long left, float t) {
        TrollConfig.PowerCfg pc = cfg.power(p);
        Component label = Component.literal(pc.name().toUpperCase(Locale.ITALIAN) + "  " + (left + 19) / 20);
        int tw = font.width(label) + 20;
        // the line itself jumps now and then
        int jx = rnd((long) (t / 3.0F), p.ordinal()) < 0.15F ? (int) ((rnd((long) (t / 2.0F), 3) - 0.5F) * 10.0F) : 0;
        int c = ((int) (t / 4.0F) & 1) == 0 ? ClientState.color() : ClientState.color2();
        g.pose().pushMatrix();
        g.pose().translate(w / 2.0F, y);
        g.pose().scale(LABEL, LABEL);
        int x = -tw / 2 + jx;
        g.blit(RenderPipelines.GUI_TEXTURED, icon(p), x, 0, 0, 0, 16, 16, 32, 32, 32, 32, 0xFFFFFFFF);
        if (jx != 0) {
            g.text(font, label, x + 21, 5, ClientState.color2());
        }
        g.text(font, label, x + 20, 4, 0xFFFFFFFF);
        float k = Mth.clamp(left / (float) Math.max(1, pc.duration()), 0.0F, 1.0F);
        g.fill(x, 17, x + tw, 18, 0x80000000);
        g.fill(x, 17, x + (int) (tw * k), 18, c);
        g.pose().popMatrix();
        return y + (int) (23 * LABEL);
    }

    public static Identifier icon(Power p) {
        return Tint.of(ICONS[p.ordinal()]);
    }

    private static void install(GuiGraphicsExtractor g, Font font, int w, int h, float k, float t) {
        k = Mth.clamp(k, 0.0F, 1.0F);
        int bw = 130;
        int x = w / 2 - bw / 2;
        int y = h - 78;
        g.fill(x - 4, y - 14, x + bw + 4, y + 14, 0xB0061008);
        g.outline(x - 4, y - 14, bw + 8, 28, 0xFF2A7A44);
        g.centeredText(font, Component.translatable("troll.antivirus.installing", (int) (k * 100.0F)), w / 2, y - 11, GREEN);
        g.fill(x, y, x + bw, y + 6, 0xFF0C2012);
        int fill = (int) (bw * k);
        for (int i = 0; i < fill; i += 6) {
            g.fill(x + i, y + 1, Math.min(x + fill, x + i + 5), y + 5, 0xFF3CD070);
        }
        g.pose().pushMatrix();
        g.pose().translate(w / 2.0F, y + 8.0F);
        g.pose().scale(0.6F, 0.6F);
        g.centeredText(font, Component.translatable("troll.antivirus.dont_unplug"), 0, 0, 0xFF80A088);
        g.pose().popMatrix();
    }

    private static void blockedFlash(GuiGraphicsExtractor g, Font font, int w, int h, float age) {
        if (age < 9.0F) {
            g.fill(0, 0, w, h, ARGB.color((int) (110 * (1.0F - age / 9.0F)), 0x60, 0xFF, 0x90));
        }
        float pop = 1.0F + Math.max(0.0F, 1.0F - age / 5.0F) * 0.8F;
        float a = Mth.clamp((26.0F - age) / 8.0F, 0.0F, 1.0F);
        g.pose().pushMatrix();
        g.pose().translate(w / 2.0F, h / 2.0F - 46.0F);
        g.pose().scale(2.0F * pop, 2.0F * pop);
        g.centeredText(font, Component.translatable("troll.blocked"), 0, 0, ARGB.color((int) (255 * a), 0x60, 0xFF, 0x90));
        g.pose().popMatrix();
    }

    /** What has just hit you, big for a second: the others have to understand what is going on. */
    private static void hitLabel(GuiGraphicsExtractor g, Font font, int w, int h, float age, TrollConfig cfg) {
        float a = Mth.clamp((34.0F - age) / 10.0F, 0.0F, 1.0F);
        if (a <= 0.02F) {
            return;
        }
        Component title = Component.literal(cfg.name().toUpperCase(Locale.ITALIAN) + ": " + cfg.power(hitBy).name());
        float jitter = age < 12.0F ? (rnd((long) (age / 1.5F), 7) - 0.5F) * 8.0F : 0.0F;
        g.pose().pushMatrix();
        g.pose().translate(w / 2.0F + jitter, h / 2.0F - 60.0F);
        float big = Math.min(1.4F, w * 0.9F / Math.max(1, font.width(title)));
        g.pose().scale(big, big);
        g.centeredText(font, title, 1, 0, ARGB.color((int) (200 * a), cfg.color2()));
        g.centeredText(font, title, -1, 0, ARGB.color((int) (200 * a), cfg.color()));
        g.centeredText(font, title, 0, 0, ARGB.color((int) (255 * a), 0xFFFFFF));
        g.pose().popMatrix();
    }

    /** The king's moment: the character's name, broken in two colours, and how to open the wheel. */
    private static void crownedTitle(GuiGraphicsExtractor g, Font font, int w, int h, float age, TrollConfig cfg) {
        float in = Mth.clamp(age / 8.0F, 0.0F, 1.0F);
        float a = in * Mth.clamp((100.0F - age) / 15.0F, 0.0F, 1.0F);
        if (a <= 0.02F) {
            return;
        }
        Component title = Component.translatable("troll.you_are", cfg.name().toUpperCase(Locale.ITALIAN));
        long seed = (long) (age / 2.5F);
        float split = age < 30.0F || rnd(seed, 2) < 0.1F ? 1.0F + rnd(seed, 1) * 2.5F : 0.6F;
        g.pose().pushMatrix();
        g.pose().translate(w / 2.0F, h / 3.0F);
        // a long name gets a smaller title, never one that leaves the screen
        float big = Math.min(2.6F, w * 0.9F / Math.max(1, font.width(title)));
        float scale = big * (1.0F + (1.0F - in) * 0.58F);
        g.pose().scale(scale, scale);
        g.centeredText(font, title, Math.round(split), 0, ARGB.color((int) (210 * a), cfg.color2()));
        g.centeredText(font, title, -Math.round(split), 0, ARGB.color((int) (210 * a), cfg.color()));
        g.centeredText(font, title, 0, 0, ARGB.color((int) (255 * a), 0xFFFFFF));
        g.pose().popMatrix();
        if (age > 14.0F) {
            g.centeredText(font, Component.translatable("troll.you_are.hint", TrollClient.WHEEL.getTranslatedKeyMessage()), w / 2, h / 3 + 32,
                    ARGB.color((int) (255 * a), 0xE0E0E0));
        }
    }
}
