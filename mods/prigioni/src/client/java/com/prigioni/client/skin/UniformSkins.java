package com.prigioni.client.skin;

import com.mojang.blaze3d.platform.NativeImage;
import com.prigioni.Prigioni;
import java.io.InputStream;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.ClientAsset;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;
import org.jspecify.annotations.Nullable;

/**
 * The striped uniform on a prisoner player: a copy of their skin with the uniform painted over body, arms and legs
 * ({@code textures/entity/uniform/prison_uniform(_slim).png}: only those parts are opaque, the head and the hands are
 * not), and the outer layers of body, arms and legs cleared, so no jacket of theirs covers the stripes. The head,
 * the hair and the hat layer stay theirs. One copy per skin.
 */
public final class UniformSkins {
    private UniformSkins() {
    }

    public static final Identifier WIDE = Prigioni.id("textures/entity/uniform/prison_uniform.png");
    public static final Identifier SLIM = Prigioni.id("textures/entity/uniform/prison_uniform_slim.png");

    /** The outer layers of body, arms and legs, in pixels of a 64x64 skin: x0, y0, x1, y1. */
    private static final int[][] OUTER = {
            {16, 32, 40, 48},
            {40, 32, 56, 48},
            {48, 48, 64, 64},
            {0, 32, 16, 48},
            {0, 48, 16, 64},
    };

    private static final Map<String, Identifier> CACHE = new HashMap<>();
    private static final Map<String, PlayerSkin> SKINS = new HashMap<>();
    private static final Set<String> FAILED = new HashSet<>();
    private static final Map<String, Long> RETRY = new HashMap<>();

    /** The skin in uniform, or the skin itself while it is not ready. */
    public static PlayerSkin dressed(PlayerSkin skin) {
        boolean slim = skin.model() == PlayerModelType.SLIM;
        Identifier source = skin.body().texturePath();
        Identifier out = texture(source, slim);
        if (out == null) {
            return skin;
        }
        String key = source + (slim ? "#slim" : "#wide");
        PlayerSkin cached = SKINS.get(key);
        if (cached == null || cached.cape() != skin.cape() || cached.model() != skin.model()) {
            cached = new PlayerSkin(new ClientAsset.ResourceTexture(out, out), skin.cape(), skin.elytra(), skin.model(), skin.secure());
            SKINS.put(key, cached);
        }
        return cached;
    }

    /** The uniform copy of a skin texture (for the arm in first person), or null while not ready. */
    public static @Nullable Identifier texture(Identifier source, boolean slim) {
        String key = source + (slim ? "#slim" : "#wide");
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
        NativeImage skin = read(source);
        NativeImage uniform = read(slim ? SLIM : WIDE);
        if (skin == null || uniform == null) {
            if (skin != null) {
                skin.close();
            }
            if (uniform != null) {
                uniform.close();
            }
            RETRY.put(key, now + 1000L);
            return null;
        }
        RETRY.remove(key);
        try (NativeImage src = skin; NativeImage uni = uniform) {
            int w = src.getWidth();
            int h = src.getHeight();
            int scale = Math.max(1, w / 64);
            NativeImage out = new NativeImage(w, h, true);
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    int sx = x / scale;
                    int sy = y / scale;
                    int argb = src.getPixel(x, y);
                    if (outer(sx, sy)) {
                        argb = 0;
                    }
                    if (sx < uni.getWidth() && sy < uni.getHeight()) {
                        int u = uni.getPixel(sx, sy);
                        if (u >>> 24 > 0) {
                            argb = u;
                        }
                    }
                    out.setPixel(x, y, argb);
                }
            }
            String path = "uniform/" + (slim ? "slim/" : "wide/") + source.getNamespace() + "/"
                    + source.getPath().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9/._-]", "_");
            Identifier id = Prigioni.id(path);
            Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(id::toString, out));
            CACHE.put(key, id);
            return id;
        } catch (RuntimeException e) {
            Prigioni.LOG.warn("Could not dress the skin {} in the uniform", source, e);
            FAILED.add(key);
            return null;
        }
    }

    private static boolean outer(int x, int y) {
        for (int[] r : OUTER) {
            if (x >= r[0] && x < r[2] && y >= r[1] && y < r[3]) {
                return true;
            }
        }
        return false;
    }

    private static @Nullable NativeImage read(Identifier source) {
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
            Prigioni.LOG.debug("Skin {} not readable yet", source, e);
        }
        return null;
    }

    public static void reset() {
        CACHE.clear();
        SKINS.clear();
        FAILED.clear();
        RETRY.clear();
    }
}
