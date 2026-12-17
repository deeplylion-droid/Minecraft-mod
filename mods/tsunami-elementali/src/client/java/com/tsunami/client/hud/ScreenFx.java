package com.tsunami.client.hud;

import com.tsunami.power.Gild;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;

/**
 * What the new elements do to your own screen: the white flash of the thunder (the Lord of the Storm's clap,
 * the storm's lightning), the lag of the glitch (the picture breaks into shifted bands and coloured blocks, it
 * stutters), and the gold frame of who is a golden statue.
 */
public final class ScreenFx {
    private ScreenFx() {
    }

    /** How long the flash fades, in ticks. */
    public static final int FLASH_TICKS = 14;

    private static float flash;
    private static long flashAt = Long.MIN_VALUE;
    private static long lagUntil = Long.MIN_VALUE;
    private static long lagFrom = Long.MIN_VALUE;

    public static void reset() {
        flash = 0.0F;
        flashAt = Long.MIN_VALUE;
        lagUntil = Long.MIN_VALUE;
    }

    private static long now() {
        Minecraft mc = Minecraft.getInstance();
        return mc.level == null ? 0L : mc.level.getGameTime();
    }

    public static void flash(float strength) {
        long t = now();
        float left = flashLeft(t, 0.0F);
        flash = Math.min(1.0F, Math.max(left, strength));
        flashAt = t;
    }

    public static void lag(int ticks) {
        long t = now();
        if (t >= lagUntil) {
            lagFrom = t;
        }
        lagUntil = Math.max(lagUntil, t + ticks);
    }

    public static boolean lagging() {
        return now() < lagUntil;
    }

    private static float flashLeft(long t, float partial) {
        float age = t - flashAt + partial;
        if (age < 0.0F || age > FLASH_TICKS) {
            return 0.0F;
        }
        float k = 1.0F - age / FLASH_TICKS;
        return flash * k * k;
    }

    /** Over the HUD (it stays with F1 off only when the HUD is drawn; the flash is a real one, it covers everything). */
    public static void draw(GuiGraphicsExtractor g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            return;
        }
        float partial = delta.getGameTimeDeltaPartialTick(false);
        long t = mc.level.getGameTime();
        int w = g.guiWidth();
        int h = g.guiHeight();
        // the golden statue: a frame of gold that you cannot get out of
        if (Gild.isStatue(mc.player)) {
            float pulse = 0.75F + 0.25F * Mth.sin((t + partial) * 0.3F);
            int a = (int) (150 * pulse);
            int b = Math.max(12, h / 8);
            for (int i = 0; i < b; i++) {
                int alpha = (int) (a * (1.0F - (float) i / b));
                int c = ARGB.color(alpha, 255, 196, 48);
                g.fill(i, i, w - i, i + 1, c);
                g.fill(i, h - i - 1, w - i, h - i, c);
                g.fill(i, i + 1, i + 1, h - i - 1, c);
                g.fill(w - i - 1, i + 1, w - i, h - i - 1, c);
            }
            g.fill(0, 0, w, h, ARGB.color(46, 255, 200, 60));
        }
        // the lag
        if (t < lagUntil) {
            RandomSource r = RandomSource.create(t * 31L + (long) (partial * 3.0F));
            int bands = 5 + r.nextInt(6);
            for (int i = 0; i < bands; i++) {
                int y = r.nextInt(h);
                int bh = 2 + r.nextInt(Math.max(3, h / 18));
                int shift = r.nextInt(31) - 15;
                int col = r.nextBoolean() ? ARGB.color(110, 255, 43, 214) : ARGB.color(110, 22, 242, 255);
                g.fill(Math.max(0, shift), y, Math.min(w, w + shift), y + bh, col);
            }
            int blocks = 6 + r.nextInt(10);
            for (int i = 0; i < blocks; i++) {
                int bw = 6 + r.nextInt(40);
                int bh = 4 + r.nextInt(18);
                int x = r.nextInt(Math.max(1, w - bw));
                int y = r.nextInt(Math.max(1, h - bh));
                int k = r.nextInt(4);
                int col = switch (k) {
                    case 0 -> ARGB.color(200, 0, 0, 0);
                    case 1 -> ARGB.color(170, 255, 43, 214);
                    case 2 -> ARGB.color(170, 22, 242, 255);
                    default -> ARGB.color(150, 255, 255, 255);
                };
                g.fill(x, y, x + bw, y + bh, col);
            }
            // now and then the whole picture "freezes": a grey veil for a frame
            if (((t - lagFrom) / 3) % 2 == 0) {
                g.fill(0, 0, w, h, ARGB.color(40, 20, 0, 30));
            }
        }
        float f = flashLeft(t, partial);
        if (f > 0.003F) {
            g.fill(0, 0, w, h, ARGB.color((int) (255 * Math.min(1.0F, f)), 235, 246, 255));
        }
    }
}
