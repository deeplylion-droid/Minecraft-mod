package com.catena.mishap;

import org.jspecify.annotations.Nullable;

/** The silly things that happen every few minutes. The id is its name in the file, in the command, in the icons and in the texts. */
public enum Mishap {
    /** Two blocks of chain. */
    SHORT("corta", 0xFFB040, false),
    /** You are chained to somebody else's partner. */
    SWAP("scambio", 0xFF6FB0, true),
    /** Everybody in one chain. */
    PILE("ammucchiata", 0xFFD84A, true),
    /** No chain for a while, then back together. */
    DIVORCE("divorzio", 0x9AD0FF, false),
    /** One of each couple drags an iron ball. */
    BALL("palla", 0xE2E6F0, false),
    /** One of each couple needs the toilet, and cannot go while somebody looks. */
    NEED("bisogno", 0xB07A3C, false),
    /** A tight chain gives an electric shock. */
    SHOCK("scossa", 0x7AD8FF, false),
    /** The chain is made of rubber. */
    RUBBER("elastico", 0xFF6A5A, false);

    public final String id;
    public final int color;
    /** Needs at least two couples. */
    public final boolean crowd;

    Mishap(String id, int color, boolean crowd) {
        this.id = id;
        this.color = color;
        this.crowd = crowd;
    }

    public static @Nullable Mishap byId(String id) {
        for (Mishap m : values()) {
            if (m.id.equalsIgnoreCase(id)) {
                return m;
            }
        }
        return null;
    }

    public static @Nullable Mishap byOrdinal(int i) {
        return i >= 0 && i < values().length ? values()[i] : null;
    }
}
