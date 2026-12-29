package com.elementi.element;

import com.elementi.Elementi;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.MutableComponent;
import org.jspecify.annotations.Nullable;

/** The six elements: four for four players, thunder for the fifth, and the one nobody wants for the sixth. */
public enum Element {
    FUOCO("fuoco", 0xFF6A1F, 0xFFC36B, 0xFF8A3A),
    ACQUA("acqua", 0x2F8CFF, 0x9FD2FF, 0x6BB8FF),
    TERRA("terra", 0xA9803F, 0x7FC04A, 0xDDB676),
    ARIA("aria", 0xD8F4FF, 0x9FC9DC, 0xDDF6FF),
    FULMINE("fulmine", 0xFFE23A, 0x9A6CFF, 0xFFE23A),
    PUZZA("puzza", 0xA5D044, 0x6E8C2A, 0xBFE05A);

    /** The four that must always be there: without a player, their action goes to a relic. */
    public static final int BASE = 4;

    private static final FontDescription ICONS = new FontDescription.Resource(Elementi.id("simboli"));
    public static final String LOCK = "\uE006";
    public static final String RELIC = "\uE007";
    public static final String SWAP = "\uE008";

    public final String id;
    public final int colour;
    public final int accent;
    /** For words: it must be read on the sky and on the dark. */
    public final int text;

    Element(String id, int colour, int accent, int text) {
        this.id = id;
        this.colour = colour;
        this.accent = accent;
        this.text = text;
    }

    public static @Nullable Element byOrdinal(int i) {
        return i >= 0 && i < values().length ? values()[i] : null;
    }

    public static @Nullable Element byId(String id) {
        for (Element e : values()) {
            if (e.id.equalsIgnoreCase(id) || e == PUZZA && id.equalsIgnoreCase("gas")) {
                return e;
            }
        }
        return null;
    }

    public boolean base() {
        return this.ordinal() < BASE;
    }

    /** "FUOCO", in its colour. */
    public MutableComponent title() {
        return Component.translatable("elementi.elemento." + this.id).withColor(this.text);
    }

    /** Its symbol, as text. */
    public MutableComponent glyph() {
        return icon(String.valueOf((char) ('\uE000' + this.ordinal())));
    }

    public static MutableComponent icon(String glyph) {
        return Component.literal(glyph).withStyle(s -> s.withFont(ICONS).withColor(0xFFFFFF));
    }

    public static MutableComponent icon(String glyph, int rgb) {
        return Component.literal(glyph).withStyle(s -> s.withFont(ICONS).withColor(rgb));
    }
}
