package com.chiride.voice;

import org.jspecify.annotations.Nullable;

/** How much of a laugh it takes. */
public enum Severity {
    GENTLE("facile", 2.5F, 3, 0.01F),
    NORMAL("normale", 1.0F, 2, 0.01F),
    STRICT("severo", -0.5F, 2, 0.003F);

    public final String id;
    /** How sure the network has to be, and for how many tenths of a second. */
    public final float sure;
    public final int looks;
    /** What the big network itself must think of it at least (it knows 521 sounds, five of them are laughs): the second opinion. */
    public final float opinion;

    Severity(String id, float sure, int looks, float opinion) {
        this.id = id;
        this.sure = sure;
        this.looks = looks;
        this.opinion = opinion;
    }

    public static @Nullable Severity byName(String s) {
        for (Severity v : values()) {
            if (v.id.equalsIgnoreCase(s)) {
                return v;
            }
        }
        return null;
    }

    public static Severity byId(int i) {
        return i >= 0 && i < values().length ? values()[i] : NORMAL;
    }
}
