package com.letale.client.leprosy;

import com.letale.Letale;
import com.mojang.blaze3d.platform.NativeImage;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;

/**
 * The colour of a player's skin, read once from the lower middle of the face of his skin (the most
 * common colour there): the leper's ears, nose and fingers are tinted with it.
 */
public final class SkinTone {
    private SkinTone() {
    }

    /** While the skin is not readable: a common skin colour. */
    public static final int DEFAULT = 0xFFD9A07A;
    private static final Map<Identifier, Integer> CACHE = new HashMap<>();
    private static final Map<Identifier, Long> RETRY = new HashMap<>();

    public static int of(Identifier skin) {
        Integer c = CACHE.get(skin);
        if (c != null) {
            return c;
        }
        long now = System.currentTimeMillis();
        Long retry = RETRY.get(skin);
        if (retry != null && now < retry) {
            return DEFAULT;
        }
        NativeImage image = read(skin);
        if (image == null) {
            RETRY.put(skin, now + 1000L);
            return DEFAULT;
        }
        int tone;
        try (NativeImage src = image) {
            tone = sample(src);
        } catch (RuntimeException e) {
            tone = DEFAULT;
        }
        CACHE.put(skin, tone);
        return tone;
    }

    private static int sample(NativeImage src) {
        int scale = Math.max(1, src.getWidth() / 64);
        Map<Integer, Integer> counts = new HashMap<>();
        int best = -1;
        int bestCount = 0;
        for (int y = 12; y < 15; y++) {
            for (int x = 9; x < 15; x++) {
                int argb = src.getPixel(x * scale, y * scale);
                if (argb >>> 24 < 128) {
                    continue;
                }
                int bin = argb & 0xE0E0E0;
                int n = counts.merge(bin, 1, Integer::sum);
                if (n > bestCount) {
                    bestCount = n;
                    best = bin;
                }
            }
        }
        if (best < 0) {
            return DEFAULT;
        }
        long r = 0;
        long g = 0;
        long b = 0;
        int n = 0;
        for (int y = 12; y < 15; y++) {
            for (int x = 9; x < 15; x++) {
                int argb = src.getPixel(x * scale, y * scale);
                if (argb >>> 24 >= 128 && (argb & 0xE0E0E0) == best) {
                    r += argb >> 16 & 255;
                    g += argb >> 8 & 255;
                    b += argb & 255;
                    n++;
                }
            }
        }
        return 0xFF000000 | (int) (r / n) << 16 | (int) (g / n) << 8 | (int) (b / n);
    }

    private static NativeImage read(Identifier source) {
        Minecraft mc = Minecraft.getInstance();
        try {
            AbstractTexture texture = mc.getTextureManager().getTexture(source);
            if (texture instanceof DynamicTexture dynamic && dynamic.getPixels() != null) {
                NativeImage pixels = dynamic.getPixels();
                NativeImage copy = new NativeImage(pixels.getWidth(), pixels.getHeight(), true);
                copy.copyFrom(pixels);
                return copy;
            }
            Optional<Resource> resource = mc.getResourceManager().getResource(source);
            if (resource.isPresent()) {
                try (InputStream in = resource.get().open()) {
                    return NativeImage.read(in);
                }
            }
        } catch (Exception e) {
            Letale.LOG.debug("Skin {} not readable yet", source, e);
        }
        return null;
    }
}
