package com.naufraghi.client.sun;

import com.mojang.blaze3d.platform.NativeImage;
import com.naufraghi.Naufraghi;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.ClientAsset;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.world.entity.player.PlayerSkin;

import java.io.InputStream;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Sunburn on the player's own skin: a copy of the skin where the bare skin (anything close to the
 * colour of the face) turns red, patchy and stronger on nose, cheeks, forehead and shoulders; sunburnt
 * skin peels, sunstroke raises blisters. Clothes keep their colours. One copy per skin and stage.
 */
public final class BurntSkins {
    private BurntSkins() {
    }

    private static final Map<String, Identifier> CACHE = new HashMap<>();
    private static final Set<String> FAILED = new HashSet<>();
    private static final Map<String, PlayerSkin> SKINS = new HashMap<>();
    private static final Map<String, Long> RETRY = new HashMap<>();

    /** The burnt version of this skin for a stage (1..3), or the skin itself while it is not ready. */
    public static PlayerSkin burnt(PlayerSkin skin, int stage) {
        if (stage <= 0) {
            return skin;
        }
        Identifier source = skin.body().texturePath();
        Identifier burnt = texture(source, stage);
        if (burnt == null) {
            return skin;
        }
        String key = source + "#" + stage;
        PlayerSkin cached = SKINS.get(key);
        if (cached == null || cached.cape() != skin.cape() || cached.model() != skin.model()) {
            cached = new PlayerSkin(new ClientAsset.ResourceTexture(burnt, burnt), skin.cape(), skin.elytra(), skin.model(), skin.secure());
            SKINS.put(key, cached);
        }
        return cached;
    }

    /** The burnt version of a skin texture (for the arm in first person), or the texture itself. */
    public static Identifier texture(Identifier source, int stage) {
        if (stage <= 0) {
            return source;
        }
        String key = source + "#" + stage;
        Identifier cached = CACHE.get(key);
        if (cached != null) {
            return cached;
        }
        if (FAILED.contains(key)) {
            return null;
        }
        long now = System.currentTimeMillis();
        Long retry = RETRY.get(key);
        if (retry != null && now < retry) {
            return null;
        }
        NativeImage image = read(source);
        if (image == null) {
            RETRY.put(key, now + 1000L);
            return null;
        }
        RETRY.remove(key);
        try (NativeImage src = image) {
            int w = src.getWidth();
            int h = src.getHeight();
            NativeImage out = new NativeImage(w, h, true);
            int scale = Math.max(1, w / 64);
            float[] tone = skinColour(src, scale);
            int seed = source.hashCode();
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    int argb = src.getPixel(x, y);
                    out.setPixel(x, y, tone == null ? argb : burn(argb, x / scale, y / scale, tone, stage, seed));
                }
            }
            String path = "burnt/" + stage + "/" + source.getNamespace() + "/" + source.getPath().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9/._-]", "_");
            Identifier id = Naufraghi.id(path);
            Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(id::toString, out));
            CACHE.put(key, id);
            return id;
        } catch (RuntimeException e) {
            Naufraghi.LOGGER.warn("Could not make a sunburnt skin from {}", source, e);
            FAILED.add(key);
            return null;
        }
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
            Naufraghi.LOGGER.debug("Skin {} not readable yet", source, e);
        }
        return null;
    }

    /** The skin's own colour: the most common colour of the lower face, or null if the face is empty. */
    private static float[] skinColour(NativeImage src, int scale) {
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
            return null;
        }
        float r = 0;
        float g = 0;
        float b = 0;
        int n = 0;
        for (int y = 12; y < 15; y++) {
            for (int x = 9; x < 15; x++) {
                int argb = src.getPixel(x * scale, y * scale);
                if (argb >>> 24 >= 128 && (argb & 0xE0E0E0) == best) {
                    r += (argb >> 16 & 255) / 255.0F;
                    g += (argb >> 8 & 255) / 255.0F;
                    b += (argb & 255) / 255.0F;
                    n++;
                }
            }
        }
        return new float[]{r / n, g / n, b / n};
    }

    /** How close to the face's colour a pixel must be to count as bare skin, by part of the body. */
    private static float tolerance(int x, int y) {
        if (y < 16) {
            return x >= 32 ? 0.12F : 0.21F;
        }
        boolean arm = x >= 40 && x < 56 && y >= 16 && y < 32 || x >= 32 && x < 48 && y >= 48;
        boolean sleeve = x >= 40 && x < 56 && y >= 32 && y < 48 || x >= 48 && y >= 48;
        if (arm) {
            return 0.19F;
        }
        if (sleeve) {
            return 0.12F;
        }
        return 0.14F;
    }

    /** Parts that get the sun first: more red there. */
    private static float exposed(int x, int y) {
        // nose and cheeks, forehead
        if (x >= 8 && x < 16 && y >= 12 && y < 15) {
            return 0.18F;
        }
        if (x >= 8 && x < 16 && y >= 8 && y < 10) {
            return 0.1F;
        }
        // top of the head, back of the neck
        if (x >= 8 && x < 16 && y < 8 || x >= 24 && x < 32 && y >= 12 && y < 16) {
            return 0.12F;
        }
        // shoulders: the tops of the arms and of the body
        if (x >= 44 && x < 48 && y >= 16 && y < 20 || x >= 36 && x < 40 && y >= 48 && y < 52 || x >= 20 && x < 28 && y >= 16 && y < 20) {
            return 0.18F;
        }
        // the upper arms
        if (x >= 40 && x < 56 && y >= 20 && y < 24 || x >= 32 && x < 48 && y >= 52 && y < 56) {
            return 0.1F;
        }
        return 0.0F;
    }

    private static float hash(int x, int y, int seed, int salt) {
        int hsh = x * 73856093 ^ y * 19349663 ^ seed * 83492791 ^ salt * 2654435;
        hsh ^= hsh >>> 13;
        hsh *= 0x5bd1e995;
        hsh ^= hsh >>> 15;
        return (hsh & 0xFFFF) / 65535.0F;
    }

    /** Smooth patches two skin pixels wide. */
    private static float patch(int x, int y, int seed) {
        int cx = x >> 1;
        int cy = y >> 1;
        float fx = (x & 1) * 0.5F + 0.25F;
        float fy = (y & 1) * 0.5F + 0.25F;
        float a = hash(cx, cy, seed, 7);
        float b = hash(cx + 1, cy, seed, 7);
        float c = hash(cx, cy + 1, seed, 7);
        float d = hash(cx + 1, cy + 1, seed, 7);
        return (a * (1 - fx) + b * fx) * (1 - fy) + (c * (1 - fx) + d * fx) * fy;
    }

    private static int burn(int argb, int x, int y, float[] tone, int stage, int seed) {
        int a = argb >>> 24;
        if (a == 0) {
            return argb;
        }
        float r = (argb >> 16 & 255) / 255.0F;
        float g = (argb >> 8 & 255) / 255.0F;
        float b = (argb & 255) / 255.0F;
        float dr = r - tone[0];
        float dg = g - tone[1];
        float db = b - tone[2];
        float distance = (float) Math.sqrt(dr * dr + dg * dg + db * db);
        if (distance >= tolerance(x, y)) {
            return argb;
        }
        float amount = switch (stage) {
            case 1 -> 0.4F;
            case 2 -> 0.64F;
            default -> 0.86F;
        };
        amount *= 0.78F + 0.44F * patch(x, y, seed);
        amount = Math.min(1.0F, amount + exposed(x, y) * (0.6F + 0.4F * stage));
        // burnt skin: red, the green and blue sink; dark skin gets a deeper red
        float br = Math.min(1.0F, r * 1.12F + 0.14F);
        float bg = g * 0.58F;
        float bb = b * 0.5F;
        float nr = r + (br - r) * amount;
        float ng = g + (bg - g) * amount;
        float nb = b + (bb - b) * amount;
        if (stage >= 2 && hash(x, y, seed, 3) < (stage == 2 ? 0.05F : 0.08F)) {
            // peeling: whitish flakes
            nr = nr * 0.3F + 0.98F * 0.7F;
            ng = ng * 0.3F + 0.86F * 0.7F;
            nb = nb * 0.3F + 0.80F * 0.7F;
        } else if (stage >= 3 && hash(x, y, seed, 5) < 0.035F) {
            // a blister: light and glossy
            nr = 1.0F;
            ng = 0.94F;
            nb = 0.78F;
        } else if (stage >= 3 && hash(x, y - 1, seed, 5) < 0.035F) {
            // the raw red under a blister
            nr = Math.min(1.0F, nr * 0.9F + 0.05F);
            ng *= 0.6F;
            nb *= 0.6F;
        }
        return a << 24 | channel(nr) << 16 | channel(ng) << 8 | channel(nb);
    }

    private static int channel(float v) {
        return Math.max(0, Math.min(255, Math.round(v * 255.0F)));
    }

    public static void clear() {
        CACHE.clear();
        FAILED.clear();
        SKINS.clear();
        RETRY.clear();
    }
}
