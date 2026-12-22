package com.troll.client.render;

import com.mojang.blaze3d.platform.NativeImage;
import com.troll.Troll;
import com.troll.client.ClientState;
import com.troll.config.TrollConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

/**
 * The character's colours on the art. Crown, corrupted pixels, wheel and icons are painted in magenta
 * and cyan; when the character file has other colours every texture is painted again once, on this
 * client: magenta and purple turn into the first colour, cyan into the second, with the same light and
 * dark. White, black, greys and the antivirus' green stay as they are.
 */
public final class Tint {
    private Tint() {
    }

    private static final TrollConfig BASE = TrollConfig.defaults();
    private static final Map<Identifier, Identifier> DONE = new HashMap<>();
    private static int c1;
    private static int c2;
    private static int round;

    /** The character has colours of his own (not the Glitch King's). */
    public static boolean custom() {
        TrollConfig cfg = ClientState.config;
        return cfg.color() != BASE.color() || cfg.color2() != BASE.color2();
    }

    /** The texture to draw instead of this one. */
    public static Identifier of(Identifier texture) {
        if (!custom()) {
            return texture;
        }
        TrollConfig cfg = ClientState.config;
        if (cfg.color() != c1 || cfg.color2() != c2) {
            for (Map.Entry<Identifier, Identifier> e : DONE.entrySet()) {
                if (!e.getKey().equals(e.getValue())) {
                    Minecraft.getInstance().getTextureManager().release(e.getValue());
                }
            }
            DONE.clear();
            c1 = cfg.color();
            c2 = cfg.color2();
            round++;
        }
        Identifier done = DONE.get(texture);
        if (done == null) {
            done = paint(texture);
            DONE.put(texture, done);
        }
        return done;
    }

    private static Identifier paint(Identifier texture) {
        Minecraft mc = Minecraft.getInstance();
        try (InputStream in = mc.getResourceManager().open(texture)) {
            NativeImage image = NativeImage.read(in);
            float[] first = hsv(c1);
            float[] second = hsv(c2);
            for (int y = 0; y < image.getHeight(); y++) {
                for (int x = 0; x < image.getWidth(); x++) {
                    int argb = image.getPixel(x, y);
                    if ((argb >>> 24) != 0) {
                        image.setPixel(x, y, turn(argb, first, second));
                    }
                }
            }
            Identifier id = Troll.id("tinted/" + round + "/" + texture.getPath());
            mc.getTextureManager().register(id, new DynamicTexture(id::toString, image));
            return id;
        } catch (Exception e) {
            Troll.LOGGER.warn("Could not paint {} in the character's colours", texture, e);
            return texture;
        }
    }

    private static int turn(int argb, float[] first, float[] second) {
        float[] c = hsv(argb);
        if (c[1] < 0.12F) {
            return argb;
        }
        float[] to;
        if (c[0] >= 150.0F && c[0] < 225.0F) {
            to = second;
        } else if (c[0] >= 225.0F && c[0] < 345.0F) {
            to = first;
        } else {
            return argb;
        }
        return (argb & 0xFF000000) | rgb(to[0], c[1] * to[1], c[2] * to[2]);
    }

    /** Hue in degrees, saturation and value 0-1. */
    private static float[] hsv(int rgb) {
        float r = ((rgb >> 16) & 255) / 255.0F;
        float g = ((rgb >> 8) & 255) / 255.0F;
        float b = (rgb & 255) / 255.0F;
        float max = Math.max(r, Math.max(g, b));
        float d = max - Math.min(r, Math.min(g, b));
        float h = 0.0F;
        if (d > 0.0F) {
            if (max == r) {
                h = 60.0F * ((g - b) / d);
            } else if (max == g) {
                h = 60.0F * ((b - r) / d + 2.0F);
            } else {
                h = 60.0F * ((r - g) / d + 4.0F);
            }
        }
        return new float[]{h < 0.0F ? h + 360.0F : h, max <= 0.0F ? 0.0F : d / max, max};
    }

    private static int rgb(float h, float s, float v) {
        float c = v * s;
        float k = h / 60.0F;
        float x = c * (1.0F - Math.abs(k % 2.0F - 1.0F));
        float r = 0.0F;
        float g = 0.0F;
        float b = 0.0F;
        switch ((int) k % 6) {
            case 0 -> {
                r = c;
                g = x;
            }
            case 1 -> {
                r = x;
                g = c;
            }
            case 2 -> {
                g = c;
                b = x;
            }
            case 3 -> {
                g = x;
                b = c;
            }
            case 4 -> {
                r = x;
                b = c;
            }
            default -> {
                r = c;
                b = x;
            }
        }
        float m = v - c;
        return (Math.round((r + m) * 255.0F) << 16) | (Math.round((g + m) * 255.0F) << 8) | Math.round((b + m) * 255.0F);
    }
}
