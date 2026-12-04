package com.naufraghi.client.fx;

import com.naufraghi.ModSounds;
import com.naufraghi.Naufraghi;
import com.naufraghi.data.ModData;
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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The shipwreck scene of the first entrance, on the client: five seconds of black with the storm in
 * the ears, then the eyes open (twice) on the sky, lying on the sand; the castaway sits up and the
 * name of the game appears. The others see them lying on the shore meanwhile.
 */
public final class Intro {
    private Intro() {
    }

    private static final Identifier LOGO = Naufraghi.id("textures/gui/logo.png");
    private static final Identifier EYELID = Naufraghi.id("textures/gui/eyelid.png");
    /** Seconds: the eyes start opening, are open, the castaway is up. */
    private static final float OPEN = 5.9F;
    private static final float AWAKE = 8.2F;
    private static final float UP = 9.4F;
    private static long startMs = -1;
    private static float seconds;
    private static int played;
    private static boolean logo;

    public static void start(int ticks) {
        Minecraft mc = Minecraft.getInstance();
        startMs = System.currentTimeMillis();
        seconds = ticks / 20.0F;
        played = 0;
        logo = mc.getResourceManager().getResource(LOGO).isPresent();
        mc.getMusicManager().stopPlaying();
    }

    private static float time() {
        return startMs < 0 ? -1.0F : (System.currentTimeMillis() - startMs) / 1000.0F;
    }

    public static boolean playing() {
        float t = time();
        return t >= 0.0F && t < seconds;
    }

    /** Sounds at their moments; the eyes held on the sky while lying. */
    public static void tick(Minecraft mc) {
        float t = time();
        if (t < 0.0F) {
            return;
        }
        if (t >= seconds || mc.player == null) {
            startMs = -1;
            return;
        }
        if (played == 0) {
            played = 1;
            mc.getSoundManager().play(SimpleSoundInstance.forUI(ModSounds.INTRO_STORM, 1.0F, 1.0F));
        }
        if (played == 1 && t >= OPEN - 0.3F) {
            played = 2;
            mc.getSoundManager().play(SimpleSoundInstance.forUI(ModSounds.INTRO_COUGH, 1.0F, 1.0F));
        }
        if (played == 2 && t >= OPEN + 0.9F) {
            played = 3;
            mc.getSoundManager().play(SimpleSoundInstance.forUI(ModSounds.INTRO_WAKE, 1.0F, 0.8F));
        }
        LocalPlayer p = mc.player;
        if (t < UP) {
            // on the back, looking at the sky; sitting up, the eyes come down to the horizon
            float k = Mth.clamp((t - AWAKE) / (UP - AWAKE), 0.0F, 1.0F);
            k = k * k * (3.0F - 2.0F * k);
            float pitch = Mth.lerp(k, -72.0F, -4.0F) + Mth.sin(t * 1.3F) * 1.5F * (1.0F - k);
            p.setXRot(pitch);
            p.xRotO = pitch;
        }
    }

    /** The yaw a castaway is drawn lying with while they come round on the sand, or null. */
    public static @Nullable Float lying(LivingEntity entity, float partial) {
        Long until = entity.getAttached(ModData.LYING);
        if (until == null || entity.level().getGameTime() >= until) {
            return null;
        }
        return entity.getYRot() + 180.0F;
    }

    /** The eyes of the castaway lying on the sand (first person), or null. */
    public static @Nullable Vec3 eyes(Entity entity, float partial) {
        float t = time();
        if (t < 0.0F || t >= UP || entity != Minecraft.getInstance().player) {
            return null;
        }
        float k = Mth.clamp((t - AWAKE) / (UP - AWAKE), 0.0F, 1.0F);
        k = k * k * (3.0F - 2.0F * k);
        Vec3 pos = entity.getPosition(partial);
        return new Vec3(pos.x, pos.y + Mth.lerp(k, 0.32F, entity.getEyeHeight()), pos.z);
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
        if (t < 0.0F || t >= seconds) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        Font font = mc.font;
        int w = g.guiWidth();
        int h = g.guiHeight();
        if (t < OPEN) {
            g.fill(0, 0, w, h, 0xFF000000);
            // lightning through the eyelids with the thunder, twice
            float flash = Math.max(Math.max(0.0F, 1.0F - Math.abs(t - 2.08F) / 0.12F), Math.max(0.0F, 1.0F - Math.abs(t - 2.4F) / 0.08F) * 0.6F);
            if (flash > 0.0F) {
                g.fill(0, 0, w, h, ARGB.color((int) (70 * flash), 200, 215, 255));
            }
            caption(g, font, "naufraghi.intro.1", w, h, fade(t, 0.5F, 1.2F, 2.9F, 3.5F));
            caption(g, font, "naufraghi.intro.2", w, h, fade(t, 3.7F, 4.2F, 5.0F, 5.6F));
            return;
        }
        if (t < AWAKE + 0.6F) {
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
            g.fill(0, 0, w, h, ARGB.color((int) (255 * glare * 0.6F), 255, 250, 235));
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
        // the name of the game
        float title = fade(t, UP + 0.2F, UP + 1.2F, seconds - 1.2F, seconds - 0.1F);
        if (title > 0.0F) {
            int a = (int) (255 * title);
            if (logo) {
                float scale = Math.min(2.0F, w / 320.0F);
                int lw = (int) (256 * scale);
                int lh = (int) (64 * scale);
                g.blit(RenderPipelines.GUI_TEXTURED, LOGO, (w - lw) / 2, (int) (h * 0.26F) - lh / 2, 0.0F, 0.0F, lw, lh, 256, 64, 256, 64,
                        ARGB.color(a, 255, 255, 255));
            } else if (a > 6) {
                Component name = Component.literal("NAUFRAGHI");
                g.pose().pushMatrix();
                g.pose().translate(w / 2.0F, h * 0.2F);
                g.pose().scale(4.0F, 4.0F);
                g.text(font, name, -font.width(name) / 2, 0, ARGB.color(a, 233, 185, 58), true);
                g.pose().popMatrix();
            }
        }
    }

    private static void caption(GuiGraphicsExtractor g, Font font, String key, int w, int h, float alpha) {
        if (alpha <= 0.02F) {
            return;
        }
        Component c = Component.translatable(key);
        g.text(font, c, (w - font.width(c)) / 2, h / 2 - 4, ARGB.color((int) (255 * alpha), 200, 200, 210), false);
    }
}
