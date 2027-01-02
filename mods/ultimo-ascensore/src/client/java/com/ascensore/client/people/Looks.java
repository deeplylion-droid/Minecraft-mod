package com.ascensore.client.people;

import com.ascensore.Ascensore;
import com.ascensore.net.Net;
import com.ascensore.people.Skins;
import com.ascensore.people.Tell;
import com.mojang.blaze3d.platform.NativeImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;
import org.jspecify.annotations.Nullable;

/**
 * The textures of who comes: the skins (of the jar, of the server's folder, of the players), the same skins with something wrong in them, and for the
 * monsters the skin torn, stained and stretched by what came out of it. Everything is put together here, once, the first time it is needed.
 */
public final class Looks {
    private Looks() {
    }

    /** A skin ready to be worn: 64x64. */
    public record Skin(Identifier texture, boolean slim) {
    }

    private record Pixels(Identifier source, boolean slim, int[] argb) {
    }

    private record Made(Identifier id, DynamicTexture texture) {
    }

    /** How many textures put together are kept: the oldest goes when a new one comes. */
    private static final int KEEP = 90;

    private static final Map<String, Net.SkinPng> SENT = new HashMap<>();
    private static final Map<String, Pixels> PIXELS = new HashMap<>();
    private static final Map<String, Boolean> SLIM = new HashMap<>();
    private static final LinkedHashMap<String, Made> MADE = new LinkedHashMap<>(64, 0.75F, true);
    private static int counter;

    public static void clear() {
        for (Made m : MADE.values()) {
            Minecraft.getInstance().getTextureManager().release(m.id);
        }
        MADE.clear();
        PIXELS.clear();
        SLIM.clear();
    }

    /** The server's own skins. */
    public static void receive(Net.SkinPng p) {
        SENT.put(p.id(), p);
        PIXELS.remove(p.id());
    }

    // ------------------------------------------------------------------ the skins

    private static @Nullable PlayerSkin player(String id) {
        ClientPacketListener c = Minecraft.getInstance().getConnection();
        try {
            UUID uuid = UUID.fromString(id.substring(7));
            PlayerInfo info = c == null ? null : c.getPlayerInfo(uuid);
            return info != null ? info.getSkin() : DefaultPlayerSkin.get(uuid);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static boolean slimOfTheJar(String id) {
        return SLIM.computeIfAbsent(id, k -> {
            for (Skins.Ready r : Skins.ready()) {
                if (r.id().equals(k)) {
                    return r.slim();
                }
            }
            return false;
        });
    }

    /** What a person wears. */
    public static Skin skin(String id, int tells) {
        int marks = tells & (Tell.OCCHI.bit() | Tell.OCCHI_BIANCHI.bit() | Tell.SORRISO.bit() | Tell.SANGUE.bit());
        if (marks == 0) {
            if (id.startsWith("player:")) {
                PlayerSkin s = player(id);
                if (s != null) {
                    return new Skin(s.body().texturePath(), s.model() == PlayerModelType.SLIM);
                }
            } else if (!id.startsWith("file:") && !id.isEmpty()) {
                return new Skin(Ascensore.id("textures/skin/" + id + ".png"), slimOfTheJar(id));
            }
        }
        Pixels p = pixels(id);
        String key = "skin/" + id + "/" + marks + "/" + p.source;
        Identifier t = made(key, () -> {
            int[] px = p.argb.clone();
            mark(px, marks);
            return image(px, 64);
        });
        return new Skin(t, p.slim);
    }

    /** The pixels of a skin, as they are now (a player's skin may still be on its way). */
    private static Pixels pixels(String id) {
        Identifier source;
        boolean slim;
        if (id.startsWith("player:")) {
            PlayerSkin s = player(id);
            source = s == null ? DefaultPlayerSkin.getDefaultTexture() : s.body().texturePath();
            slim = s != null && s.model() == PlayerModelType.SLIM;
        } else if (id.startsWith("file:")) {
            Net.SkinPng sent = SENT.get(id);
            source = Ascensore.id("sent/" + id.substring(5).replaceAll("[^a-z0-9/._-]", "_"));
            slim = sent != null && sent.slim();
        } else {
            source = Ascensore.id("textures/skin/" + id + ".png");
            slim = slimOfTheJar(id);
        }
        Pixels known = PIXELS.get(id);
        if (known != null && known.source.equals(source)) {
            return known;
        }
        int[] argb = null;
        try (NativeImage im = id.startsWith("file:") && SENT.containsKey(id) ? NativeImage.read(SENT.get(id).png()) : read(source)) {
            if (im != null) {
                argb = new int[64 * 64];
                int k = Math.max(1, im.getWidth() / 64);
                for (int y = 0; y < 64; y++) {
                    for (int x = 0; x < 64; x++) {
                        argb[y * 64 + x] = y * k < im.getHeight() ? im.getPixel(x * k, y * k) : 0;
                    }
                }
            }
        } catch (IOException | RuntimeException e) {
            Ascensore.LOG.warn("Cannot read the skin {}: {}", id, e.toString());
        }
        if (argb == null) {
            // not there yet: somebody else's for now, without remembering it
            return new Pixels(Ascensore.id("none"), false, fallback());
        }
        Pixels p = new Pixels(source, slim, argb);
        PIXELS.put(id, p);
        return p;
    }

    private static int @Nullable [] fallback;

    private static int[] fallback() {
        if (fallback == null) {
            int[] out = new int[64 * 64];
            try (NativeImage im = read(DefaultPlayerSkin.getDefaultTexture())) {
                if (im != null) {
                    for (int y = 0; y < 64; y++) {
                        for (int x = 0; x < 64; x++) {
                            out[y * 64 + x] = im.getPixel(x, y);
                        }
                    }
                }
            } catch (IOException | RuntimeException e) {
                Ascensore.LOG.warn("No default skin", e);
            }
            fallback = out;
        }
        return fallback;
    }

    private static @Nullable NativeImage read(Identifier source) throws IOException {
        Minecraft mc = Minecraft.getInstance();
        AbstractTexture texture = source.getPath().startsWith("textures/") ? null : mc.getTextureManager().getTexture(source);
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
        return null;
    }

    // ------------------------------------------------------------------ the monsters

    /** The skin of the person it was, twice as fine, with the wounds of this monster painted over it. */
    public static Identifier body(String kind, String skin, int tells) {
        Pixels p = pixels(skin);
        int marks = tells & Tell.SANGUE.bit();
        return made("body/" + kind + "/" + skin + "/" + marks + "/" + p.source, () -> {
            int[] base = p.slim ? widen(p.argb) : p.argb.clone();
            mark(base, marks);
            int[] out = new int[128 * 128];
            for (int y = 0; y < 128; y++) {
                for (int x = 0; x < 128; x++) {
                    out[y * 128 + x] = base[y / 2 * 64 + x / 2];
                }
            }
            int[] over = picture("textures/mostri/" + kind + "_pelle.png", 128);
            if (over != null) {
                for (int i = 0; i < out.length; i++) {
                    out[i] = (over[i] & 0xFFFFFF) == 0xFF00FF && over[i] >>> 24 > 250 ? 0 : over(out[i], over[i]);
                }
            }
            return image(out, 128);
        });
    }

    /** The monster's own texture, its flesh in the colour of the person's skin where it has to be. */
    public static Identifier own(String kind, String skin) {
        Identifier plain = Ascensore.id("textures/mostri/" + kind + ".png");
        if (!exists("textures/mostri/" + kind + "_tono.png")) {
            return plain;
        }
        Pixels p = pixels(skin);
        int tone = tone(p.argb);
        return made("own/" + kind + "/" + tone, () -> {
            try (NativeImage own = read(plain); NativeImage mask = read(Ascensore.id("textures/mostri/" + kind + "_tono.png"))) {
                int w = own.getWidth();
                int h = own.getHeight();
                NativeImage out = new NativeImage(w, h, true);
                for (int y = 0; y < h; y++) {
                    for (int x = 0; x < w; x++) {
                        int c = own.getPixel(x, y);
                        int m = mask.getPixel(x, y);
                        if (m >>> 24 > 0) {
                            int r = Math.min(255, (int) ((m >> 16 & 255) / 255.0F * (tone >> 16 & 255) * 1.18F));
                            int g = Math.min(255, (int) ((m >> 8 & 255) / 255.0F * (tone >> 8 & 255) * 1.18F));
                            int b = Math.min(255, (int) ((m & 255) / 255.0F * (tone & 255) * 1.18F));
                            c = c & 0xFF000000 | r << 16 | g << 8 | b;
                        }
                        out.setPixel(x, y, c);
                    }
                }
                return out;
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
        });
    }

    private static final Map<String, Boolean> EXISTS = new HashMap<>();

    /** Is this file in the resources? */
    public static boolean exists(String path) {
        return EXISTS.computeIfAbsent(path, p -> Minecraft.getInstance().getResourceManager().getResource(Ascensore.id(p)).isPresent());
    }

    public static void reloaded() {
        EXISTS.clear();
        clear();
        fallback = null;
    }

    /** The person's skin: the most common colour of the lower half of the face. */
    public static int tone(int[] argb) {
        Map<Integer, int[]> bins = new HashMap<>();
        int[] best = null;
        for (int y = 12; y < 16; y++) {
            for (int x = 8; x < 16; x++) {
                int c = argb[y * 64 + x];
                int key = (c >> 16 & 255) / 24 << 16 | (c >> 8 & 255) / 24 << 8 | (c & 255) / 24;
                int[] b = bins.computeIfAbsent(key, k -> new int[4]);
                b[0]++;
                b[1] += c >> 16 & 255;
                b[2] += c >> 8 & 255;
                b[3] += c & 255;
                if (best == null || b[0] > best[0]) {
                    best = b;
                }
            }
        }
        return best == null ? 0xC08A6E : best[1] / best[0] << 16 | best[2] / best[0] << 8 | best[3] / best[0];
    }

    /** The arms of a slim skin stretched to four pixels: all the monsters have normal arms. */
    private static int[] widen(int[] src) {
        int[] out = src.clone();
        int[][] arms = {{40, 16}, {40, 32}, {32, 48}, {48, 48}};
        for (int[] a : arms) {
            int ax = a[0];
            int ay = a[1];
            for (int y = 0; y < 4; y++) {
                for (int x = 0; x < 4; x++) {
                    int s = Math.min(2, x * 3 / 4);
                    out[(ay + y) * 64 + ax + 4 + x] = src[(ay + y) * 64 + ax + 4 + s];
                    out[(ay + y) * 64 + ax + 8 + x] = src[(ay + y) * 64 + ax + 7 + s];
                }
            }
            for (int y = 4; y < 16; y++) {
                for (int x = 0; x < 4; x++) {
                    int s = Math.min(2, x * 3 / 4);
                    out[(ay + y) * 64 + ax + 4 + x] = src[(ay + y) * 64 + ax + 4 + s];
                    out[(ay + y) * 64 + ax + 8 + x] = src[(ay + y) * 64 + ax + 7 + x];
                    out[(ay + y) * 64 + ax + 12 + x] = src[(ay + y) * 64 + ax + 11 + s];
                }
            }
        }
        return out;
    }

    // ------------------------------------------------------------------ what is wrong with them

    /** Which row of the face the eyes are on: the one with the most white in it. */
    private static int eyes(int[] px) {
        int row = 12;
        int most = 0;
        for (int y = 10; y <= 13; y++) {
            int n = 0;
            for (int x : new int[]{9, 10, 13, 14}) {
                int c = px[y * 64 + x];
                int lo = Math.min(c >> 16 & 255, Math.min(c >> 8 & 255, c & 255));
                if (lo > 200) {
                    n++;
                }
            }
            if (n > most) {
                most = n;
                row = y;
            }
        }
        return row;
    }

    private static void mark(int[] px, int marks) {
        int tone = tone(px);
        if (Tell.OCCHI.in(marks) || Tell.OCCHI_BIANCHI.in(marks)) {
            int y = eyes(px);
            boolean white = Tell.OCCHI_BIANCHI.in(marks);
            for (int x : new int[]{9, 10, 13, 14}) {
                px[y * 64 + x] = white ? 0xFFF2F2EC : 0xFF050506;
                // hollow under them
                if (y + 1 < 16) {
                    px[(y + 1) * 64 + x] = mix(px[(y + 1) * 64 + x], white ? 0xFF8A7F86 : 0xFF2A1A1E, 0.55F);
                }
                // nothing of the hat in front of the eyes
                px[y * 64 + x + 32] = 0;
            }
        }
        if (Tell.SORRISO.in(marks)) {
            int y = Math.min(15, eyes(px) + 2);
            int red = 0xFFB01822;
            for (int x = 9; x <= 14; x++) {
                px[y * 64 + x] = red;
            }
            px[(y - 1) * 64 + 8] = red;
            px[(y - 1) * 64 + 15] = red;
            px[y * 64 + 11] = 0xFFE8E2D0;
            px[y * 64 + 12] = 0xFFE8E2D0;
        }
        if (Tell.SANGUE.in(marks)) {
            // stains on the clothes, more on one side
            java.util.Random r = new java.util.Random(px[20 * 64 + 22] * 31L + tone);
            int[][] spots = {{20, 20, 8, 12}, {20, 20, 8, 12}, {44, 20, 4, 12}, {36, 52, 4, 12}, {4, 20, 4, 12}, {20, 52, 4, 12}, {32, 20, 8, 12}};
            for (int[] s : spots) {
                int n = 2 + r.nextInt(3);
                for (int i = 0; i < n; i++) {
                    int cx = s[0] + r.nextInt(s[2]);
                    int cy = s[1] + r.nextInt(s[3]);
                    int size = 1 + r.nextInt(6);
                    for (int j = 0; j < size; j++) {
                        int x = cx + r.nextInt(3) - 1;
                        int y = cy + r.nextInt(4) - 1;
                        if (x >= s[0] && x < s[0] + s[2] && y >= s[1] && y < s[1] + s[3]) {
                            stain(px, x, y, r.nextInt(3));
                        }
                    }
                }
            }
        }
    }

    private static final int[] BLOOD = {0xFF6E0D10, 0xFF8C1214, 0xFF4E080C};

    private static void stain(int[] px, int x, int y, int k) {
        px[y * 64 + x] = mix(px[y * 64 + x], BLOOD[k], 0.82F);
        // the outer layer too, if there is cloth there
        int ox = x;
        int oy = y;
        if (y >= 16 && y < 32) {
            oy = y + 16;
        } else if (y >= 48 && x >= 32) {
            ox = x + 16;
        } else if (y >= 48) {
            ox = x - 16;
        }
        int i = oy * 64 + ox;
        if (i >= 0 && i < px.length && px[i] >>> 24 > 128) {
            px[i] = mix(px[i], BLOOD[k], 0.82F);
        }
    }

    // ------------------------------------------------------------------ pictures

    private static int mix(int a, int b, float k) {
        int r = (int) ((a >> 16 & 255) + ((b >> 16 & 255) - (a >> 16 & 255)) * k);
        int g = (int) ((a >> 8 & 255) + ((b >> 8 & 255) - (a >> 8 & 255)) * k);
        int l = (int) ((a & 255) + ((b & 255) - (a & 255)) * k);
        return a & 0xFF000000 | r << 16 | g << 8 | l;
    }

    /** b over a. */
    private static int over(int a, int b) {
        int ab = b >>> 24;
        if (ab == 0) {
            return a;
        }
        if (ab == 255) {
            return b;
        }
        int aa = a >>> 24;
        float k = ab / 255.0F;
        int alpha = Math.max(aa, ab);
        if (aa == 0) {
            return alpha << 24 | b & 0xFFFFFF;
        }
        return mix(a, b, k) & 0xFFFFFF | alpha << 24;
    }

    private static int @Nullable [] picture(String path, int size) {
        if (!exists(path)) {
            return null;
        }
        try (NativeImage im = read(Ascensore.id(path))) {
            if (im == null || im.getWidth() != size || im.getHeight() != size) {
                Ascensore.LOG.warn("{} is not {}x{}", path, size, size);
                return null;
            }
            int[] out = new int[size * size];
            for (int y = 0; y < size; y++) {
                for (int x = 0; x < size; x++) {
                    out[y * size + x] = im.getPixel(x, y);
                }
            }
            return out;
        } catch (IOException e) {
            return null;
        }
    }

    private static NativeImage image(int[] argb, int size) {
        NativeImage im = new NativeImage(size, size, true);
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                im.setPixel(x, y, argb[y * size + x]);
            }
        }
        return im;
    }

    private interface Maker {
        NativeImage make();
    }

    private static Identifier made(String key, Maker maker) {
        Made m = MADE.get(key);
        if (m != null) {
            return m.id;
        }
        Identifier id = Ascensore.id("fatta/" + counter++ + "/" + key.split("/")[1].toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9._-]", "_"));
        DynamicTexture t = new DynamicTexture(id::toString, maker.make());
        Minecraft.getInstance().getTextureManager().register(id, t);
        MADE.put(key, new Made(id, t));
        if (MADE.size() > KEEP) {
            Map.Entry<String, Made> oldest = MADE.entrySet().iterator().next();
            MADE.remove(oldest.getKey());
            Minecraft.getInstance().getTextureManager().release(oldest.getValue().id);
        }
        return id;
    }
}
