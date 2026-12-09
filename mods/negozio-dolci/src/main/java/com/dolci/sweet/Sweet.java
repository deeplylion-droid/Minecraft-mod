package com.dolci.sweet;

import java.util.Locale;
import javax.annotation.Nullable;

/**
 * The eight sweets and what they do for ten seconds to whoever eats them, player or villager. The names
 * in Italian are used in the customers' lines; the keys are the ones of the customers file.
 */
public enum Sweet {
    /** Jumps very high. */
    JUMP("jumping_jelly", "gelatina", "Gelatina Saltellante", 3, 0x6BE04A),
    /** Runs like crazy. */
    RUN("turbo_candy", "caramella", "Caramella Turbo", 4, 0xFF4040),
    /** Inflates and flies like a balloon, then lets the air out and zips around. */
    BALLOON("cotton_candy", "zucchero_filato", "Zucchero Filato", 5, 0xFF9AD5),
    /** Breathes fire (harmless: it is a show). */
    FIRE("candied_chili", "peperoncino", "Peperoncino Candito", 6, 0xFF5A1E),
    /** Becomes tiny. */
    TINY("mini_mushroom", "fungo", "Fungo Mini", 7, 0xE03A3A),
    /** Dances and cannot stop. */
    DANCE("disco_lollipop", "lecca_lecca", "Lecca-lecca Disco", 5, 0xB45CFF),
    /** Gone off: green face and nausea. */
    EXPIRED("expired_puff", "bigne", "Bignè Scaduto", 1, 0x8DB33A),
    /** Falls in love with whoever gave it. */
    LOVE("chocolate_heart", "cuore", "Cuore di Cioccolato", 10, 0xFF4F8B);

    /** Ten seconds, for every sweet. */
    public static final int DURATION = 200;
    /** How small the tiny ones get. */
    public static final float TINY_SCALE = 0.3F;

    /** The item id. */
    public final String itemId;
    /** The key in the customers file. */
    public final String fileKey;
    /** The Italian name, for the customers' lines. */
    public final String nameIt;
    /** The price if the file says nothing. */
    public final int defaultPrice;
    public final int color;

    Sweet(String itemId, String fileKey, String nameIt, int defaultPrice, int color) {
        this.itemId = itemId;
        this.fileKey = fileKey;
        this.nameIt = nameIt;
        this.defaultPrice = defaultPrice;
        this.color = color;
    }

    public static @Nullable Sweet byOrdinal(int ordinal) {
        Sweet[] all = values();
        return ordinal >= 0 && ordinal < all.length ? all[ordinal] : null;
    }

    /** By the key of the file (or by the item id, or the enum name), or null. */
    public static @Nullable Sweet byKey(@Nullable String key) {
        if (key == null) {
            return null;
        }
        String k = key.trim().toLowerCase(Locale.ROOT).replace(' ', '_').replace('-', '_');
        for (Sweet s : values()) {
            if (s.fileKey.equals(k) || s.itemId.equals(k) || s.name().toLowerCase(Locale.ROOT).equals(k)) {
                return s;
            }
        }
        return null;
    }

    /** The fire comes out in four puffs: ticks 10-39, 60-89, 110-139, 160-189. */
    public static boolean fireBurst(int age) {
        int k = age - 10;
        return k >= 0 && age < 190 && k % 50 < 30;
    }

    /** The expired puff comes back up twice. */
    public static boolean puking(int age) {
        return (age >= 60 && age < 74) || (age >= 140 && age < 154);
    }

    /** The balloon: inflating on the ground until 20, flying until 170, then the air goes out. */
    public static final int BALLOON_UP = 20;
    public static final int BALLOON_ZIP = 170;
}
