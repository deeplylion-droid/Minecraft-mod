package com.dolci.npc;

import java.util.List;
import java.util.Locale;
import javax.annotation.Nullable;

/** The pieces a customer can wear over the villager clothes (one bit each). */
public enum Look {
    GLASSES("occhiali"),
    MOUSTACHE("baffi"),
    HAT("cappello"),
    SCARF("sciarpa"),
    BOW("fiocco"),
    BEARD("barba"),
    FEDORA(null),
    COAT(null),
    MASK(null),
    BEANIE(null),
    STRIPES(null),
    TOP_HAT(null),
    MONOCLE(null),
    TUXEDO(null),
    GOLD_CHAIN(null),
    BOATER(null),
    APRON(null),
    THERMOMETER(null);

    /** The name in the customers file, for the ones the players can choose. */
    @Nullable
    public final String fileName;

    Look(@Nullable String fileName) {
        this.fileName = fileName;
    }

    public int bit() {
        return 1 << ordinal();
    }

    /** The geometry piece of this look in {@code geometry/looks.json}. */
    public String piece() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static int mask(List<String> names) {
        int mask = 0;
        for (String n : names) {
            for (Look l : values()) {
                if (n.equals(l.fileName) || n.equals(l.piece())) {
                    mask |= l.bit();
                }
            }
        }
        return mask;
    }

    public static int mask(Look... looks) {
        int mask = 0;
        for (Look l : looks) {
            mask |= l.bit();
        }
        return mask;
    }
}
