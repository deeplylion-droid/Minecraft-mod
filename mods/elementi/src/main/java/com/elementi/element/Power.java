package com.elementi.element;

import org.jspecify.annotations.Nullable;

/** The two powers of each element: Z and Shift+Z. */
public enum Power {
    FIREBALL(Element.FUOCO, "palla_di_fuoco", 2.5),
    SMELT(Element.FUOCO, "cuoce", 3.0),
    WAVE(Element.ACQUA, "onda", 5.0),
    SPRING(Element.ACQUA, "sorgente", 3.0),
    WALL(Element.TERRA, "muro", 7.0),
    PILLAR(Element.TERRA, "pilastro", 5.0),
    GUST(Element.ARIA, "raffica", 3.5),
    BURST(Element.ARIA, "scoppio", 6.0),
    BOLT(Element.FULMINE, "saetta", 3.5),
    DASH(Element.FULMINE, "scatto", 4.0),
    ROCKET(Element.PUZZA, "razzo", 5.0),
    SILENT(Element.PUZZA, "loffa", 8.0);

    public final Element element;
    /** Its name in the file and in the texts. */
    public final String id;
    /** Seconds of recharge if the file does not say. */
    public final double cooldown;

    Power(Element element, String id, double cooldown) {
        this.element = element;
        this.id = id;
        this.cooldown = cooldown;
    }

    public boolean second() {
        return this.ordinal() % 2 == 1;
    }

    public static Power of(Element element, boolean second) {
        return values()[element.ordinal() * 2 + (second ? 1 : 0)];
    }

    public static @Nullable Power byId(String id) {
        for (Power p : values()) {
            if (p.id.equalsIgnoreCase(id)) {
                return p;
            }
        }
        return null;
    }
}
