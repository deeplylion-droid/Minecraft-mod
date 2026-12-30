package com.chiride.voice;

import org.jspecify.annotations.Nullable;

/** How much of a laugh it takes. */
public enum Severity {
    GENTLE("facile", 0.75F, 3),
    NORMAL("normale", -0.75F, 2),
    STRICT("severo", -2.0F, 2);

    public final String id;
    /** How sure the network has to be, and for how many tenths of a second. */
    public final float sure;
    public final int looks;

    Severity(String id, float sure, int looks) {
        this.id = id;
        this.sure = sure;
        this.looks = looks;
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
