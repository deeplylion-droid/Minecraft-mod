package com.naufraghi.client.sun;

import com.naufraghi.Naufraghi;
import com.naufraghi.data.ModData;
import com.naufraghi.data.Sunburn;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;

/**
 * The sun on the HUD: a small sun right of the water droplets that fills up red as the skin burns (its
 * rays shine while the sun is beating on you); a warm haze at the edges of the screen when sunburnt,
 * a dazzling glare that comes and goes with sunstroke.
 */
public final class SunHud {
    private SunHud() {
    }

    private static final Identifier EMPTY = Naufraghi.id("hud/sun_empty");
    private static final Identifier FULL = Naufraghi.id("hud/sun_full");
    private static final Identifier RAYS = Naufraghi.id("hud/sun_rays");
    private static final Identifier OIL = Naufraghi.id("hud/sun_oil");
    private static final Identifier HAZE = Naufraghi.id("textures/gui/heat_haze.png");
    private static final int SIZE = 13;
    /** Smoothed values for the overlays, so they fade instead of jumping. */
    private static float haze;
    private static float glare;
    private static long lastTick = -1;

    /** The icon, right of the droplets (y = the droplets' row). */
    public static void icon(GuiGraphicsExtractor g, Player player, int y, int xRight) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.gameMode == null || !mc.gameMode.canHurtPlayer() || player != mc.player) {
            return;
        }
        Sunburn s = ModData.sunburn(player);
        if (s.heat() <= 0 && !s.exposed()) {
            return;
        }
        long now = player.level().getGameTime();
        float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        int x = xRight + 3;
        int yy = y - 2;
        // trembles when it is bad
        if (s.stage() >= 3 && (now / 2) % 5 == 0) {
            yy += (now / 2) % 2 == 0 ? -1 : 1;
        }
        if (s.exposed()) {
            float pulse = 0.55F + 0.45F * Mth.sin((now + partial) * 0.25F);
            g.blitSprite(RenderPipelines.GUI_TEXTURED, RAYS, x, yy, SIZE, SIZE, ARGB.white(pulse));
        }
        g.blitSprite(RenderPipelines.GUI_TEXTURED, EMPTY, x, yy, SIZE, SIZE);
        int filled = Math.round(SIZE * Math.min(1.0F, s.heat() / (float) Sunburn.MAX));
        if (filled > 0) {
            g.blitSprite(RenderPipelines.GUI_TEXTURED, FULL, SIZE, SIZE, 0, SIZE - filled, x, yy + SIZE - filled, SIZE, filled);
        }
        if (s.oiled(now) || s.soothed(now)) {
            g.blitSprite(RenderPipelines.GUI_TEXTURED, OIL, x + 8, yy + 8, 7, 7);
        }
    }

    /** Haze and glare over the whole screen (drawn under the rest of the HUD). */
    public static void overlay(GuiGraphicsExtractor g) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || mc.level == null) {
            return;
        }
        Sunburn s = ModData.sunburn(p);
        long now = mc.level.getGameTime();
        if (now != lastTick) {
            lastTick = now;
            float hazeTarget = s.heat() < Sunburn.BURNT ? 0.0F : 0.35F + 0.65F * (s.heat() - Sunburn.BURNT) / (float) (Sunburn.MAX - Sunburn.BURNT);
            if (!s.exposed()) {
                hazeTarget *= 0.5F;
            }
            haze += (hazeTarget - haze) * 0.05F;
            glare += ((s.stage() >= 3 && s.exposed() ? 1.0F : 0.0F) - glare) * 0.04F;
        }
        if (haze < 0.01F && glare < 0.01F) {
            return;
        }
        float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        float t = now + partial;
        int w = g.guiWidth();
        int h = g.guiHeight();
        float scale = mc.options.screenEffectScale().get().floatValue();
        if (haze > 0.01F) {
            float pulse = 0.85F + 0.15F * Mth.sin(t * 0.06F);
            int a = (int) (255 * Mth.clamp(haze * pulse * (0.4F + 0.6F * scale), 0.0F, 1.0F));
            g.blit(RenderPipelines.GUI_TEXTURED, HAZE, 0, 0, 0.0F, 0.0F, w, h, 256, 256, 256, 256, ARGB.color(a, 255, 255, 255));
        }
        if (glare > 0.01F) {
            // a glare that swells and fades, every few seconds
            float wave = Mth.sin(t * 0.045F);
            float flash = Math.max(0.0F, wave) * Math.max(0.0F, wave);
            int a = (int) (150 * glare * flash * (0.3F + 0.7F * scale));
            if (a > 0) {
                g.fill(0, 0, w, h, ARGB.color(a, 255, 250, 225));
            }
        }
    }
}
