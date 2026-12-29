package com.elementi.element;

import org.jspecify.annotations.Nullable;

/** The heart of the mod: things only one element can do. Without him (or his relic) the game does not go on. */
public enum Exclusive {
    PORTAL(Element.FUOCO, "portale_del_nether"),
    WATER(Element.ACQUA, "secchi_d_acqua"),
    DEEP(Element.TERRA, "ossidiana_e_minerali_profondi"),
    CRYSTAL(Element.ARIA, "cristalli_dell_end"),
    EYES(Element.FULMINE, "occhi_nel_portale"),
    DRAGON(Element.PUZZA, "atterraggio_del_drago");

    public final Element element;
    public final String id;

    Exclusive(Element element, String id) {
        this.element = element;
        this.id = id;
    }

    public int bit() {
        return 1 << this.ordinal();
    }

    public static Exclusive of(Element e) {
        return values()[e.ordinal()];
    }

    public static @Nullable Exclusive byOrdinal(int i) {
        return i >= 0 && i < values().length ? values()[i] : null;
    }
}
