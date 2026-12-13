package com.letale.client.run;

import com.letale.Letale;
import com.letale.ModSounds;
import com.letale.client.pose.Poses;
import com.letale.net.Net;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;

/**
 * The eyes open on a new attempt: black, the heart, a gasp, then the eyelids open (twice) on the sky,
 * lying on the ground somewhere else; the body sits up and stands. The others see each other lying
 * on the ground meanwhile ({@link Poses}).
 */
public final class WakeUp {
    private WakeUp() {
    }

    private static final Identifier EYELID = Letale.id("textures/gui/eyelid.png");
    /** Seconds: black, then the eyelids open, then they are open. */
    private static final float OPEN = 2.6F;
    private static final float AWAKE = OPEN + 2.4F;
    private static long startMs = -1;
    private static int attempt;
    private static int played;

    public static void start(Net.Wake wake) {
        Minecraft mc = Minecraft.getInstance();
        DeathCinematic.stop();
        startMs = System.currentTimeMillis();
        attempt = wake.attempt();
        played = 0;
        mc.getMusicManager().stopPlaying();
        if (mc.player != null) {
            mc.player.closeContainer();
        }
    }

    private static float time() {
        return startMs < 0 ? -1.0F : (System.currentTimeMillis() - startMs) / 1000.0F;
    }

    public static boolean playing() {
        float t = time();
        return t >= 0.0F && t < AWAKE + 0.4F;
    }

    public static void stop() {
        startMs = -1;
    }

    /** Sounds at their moments; the eyes held on the sky while lying, then down to the horizon. */
    public static void tick(Minecraft mc) {
        LocalPlayer p = mc.player;
        if (p != null) {
            float left = Poses.wakeLeft(p, 0.0F);
            if (left >= 0.0F) {
                float k = Mth.clamp(1.0F - left / Poses.GET_UP, 0.0F, 1.0F);
                k = k * k * (3.0F - 2.0F * k);
                float t = p.tickCount;
                float pitch = Mth.lerp(k, -72.0F, -4.0F) + Mth.sin(t * 0.065F) * 1.5F * (1.0F - k);
                p.setXRot(pitch);
                p.xRotO = pitch;
            }
        }
        float t = time();
        if (t < 0.0F) {
            return;
        }
        if (t >= AWAKE + 0.4F) {
            startMs = -1;
            return;
        }
        if (played == 0 && t >= 0.3F) {
            played = 1;
            mc.getSoundManager().play(SimpleSoundInstance.forUI(ModSounds.HEARTBEAT, 0.9F, 0.85F));
        }
        if (played == 1 && t >= 1.3F) {
            played = 2;
            mc.getSoundManager().play(SimpleSoundInstance.forUI(ModSounds.HEARTBEAT, 1.0F, 0.95F));
        }
        if (played == 2 && t >= OPEN - 0.35F) {
            played = 3;
            mc.getSoundManager().play(SimpleSoundInstance.forUI(ModSounds.WAKE_GASP, 1.0F, 1.0F));
        }
    }

    private static float fade(float t, float in, float full, float out, float end) {
        if (t <= in || t >= end) {
            return 0.0F;
        }
        if (t < full) {
            return (t - in) / (full - in);
        }
        return t > out ? 1.0F - (t - out) / (end - out) : 1.0F;
    }

    public static void draw(GuiGraphicsExtractor g) {
        float t = time();
        if (t < 0.0F || t >= AWAKE + 0.4F) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        Font font = mc.font;
        int w = g.guiWidth();
        int h = g.guiHeight();
        if (t < OPEN) {
            g.fill(0, 0, w, h, 0xFF000000);
            float a = fade(t, 0.3F, 0.8F, 1.7F, 2.2F);
            if (a > 0.02F) {
                Component c = Component.translatable("letale.wake.attempt", attempt).withStyle(ChatFormatting.BOLD);
                g.pose().pushMatrix();
                g.pose().translate(w / 2.0F, h / 2.0F - 10.0F);
                g.pose().scale(3.0F, 3.0F);
                g.text(font, c, -font.width(c) / 2, -4, ARGB.color((int) (255 * a), 200, 30, 30), false);
                g.pose().popMatrix();
                Component s = Component.translatable(attempt <= 1 ? "letale.wake.first" : "letale.wake.again");
                g.text(font, s, (w - font.width(s)) / 2, h / 2 + 18, ARGB.color((int) (200 * a), 170, 170, 170), false);
            }
            return;
        }
        // the eyelids: half open, shut again, then open for good; everything too bright at first
        float o;
        if (t < OPEN + 0.7F) {
            o = (t - OPEN) / 0.7F * 0.34F;
        } else if (t < OPEN + 1.1F) {
            o = Mth.lerp((t - OPEN - 0.7F) / 0.4F, 0.34F, 0.06F);
        } else {
            float k = Mth.clamp((t - OPEN - 1.1F) / (AWAKE - OPEN - 1.1F), 0.0F, 1.0F);
            o = Mth.lerp(k * k * (3.0F - 2.0F * k), 0.06F, 1.0F);
        }
        float glare = (1.0F - o) * 0.75F;
        g.fill(0, 0, w, h, ARGB.color((int) (255 * glare * 0.6F), 255, 245, 235));
        // the two lids seen from inside: an arch with the blur of the lashes (the lower one is the same picture turned round)
        float edge = (1.0F - o) * (h / 2.0F + 14.0F);
        int th = Math.max(16, w / 4);
        int ly = Math.round(edge - th * 12.5F / 64.0F - o * th * 51.5F / 64.0F);
        if (ly > 0) {
            g.fill(0, 0, w, ly, 0xFF000000);
            g.fill(0, h - ly, w, h, 0xFF000000);
        }
        if (ly + th > 0) {
            g.blit(RenderPipelines.GUI_TEXTURED, EYELID, 0, ly, 0.0F, 0.0F, w, th, 256, 64, 256, 64, 0xFFFFFFFF);
            g.blit(RenderPipelines.GUI_TEXTURED, EYELID, 0, h - ly - th, 256.0F, 64.0F, w, th, -256, -64, 256, 64, 0xFFFFFFFF);
        }
    }
}
