package com.vincoli.vincolo;

import com.vincoli.Vincoli;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.MutableComponent;
import org.jspecify.annotations.Nullable;

/** Every constraint: the six jobs first (one thing only), then the others. The order is that of the symbols in the font. */
public enum Vincolo {
    ROMPERE("solo_rompere", 0xE8A93A, 0xFFC766),
    PIAZZARE("solo_piazzare", 0xD8613C, 0xFF9470),
    COMBATTERE("solo_combattere", 0xDD3B3B, 0xFF7A70),
    FABBRICARE("solo_fabbricare", 0x3F86DC, 0x86BEFF),
    USARE("solo_usare", 0x9A5BE0, 0xC89CFF),
    APRIRE("solo_aprire", 0x37A860, 0x7FE0A0),
    MANI_LEGATE("mani_legate", 0xC29455, 0xEBC88F),
    NIENTE_SALTO("niente_salto", 0x9AA2AC, 0xD2D8E0),
    LUMACA("lumaca", 0x97BE3A, 0xC8E67A),
    IN_MUTANDE("in_mutande", 0xF0708F, 0xFFA8BC),
    CONTROLLI_INVERTITI("controlli_invertiti", 0x3CC4D4, 0x90ECF4),
    GIGANTE("gigante", 0xF0B030, 0xFFD67A),
    MINUSCOLO("minuscolo", 0x7FAAF5, 0xB4D0FF),
    CIECO("cieco", 0x8A8A9C, 0xC4C4D6),
    VITA_CONDIVISA("vita_condivisa", 0xF04A68, 0xFF8FA2),
    LEGATI("legati", 0xC58A4A, 0xF0BE84);

    /** Bits of the six jobs. */
    public static final int JOBS = 0x3F;
    private static final FontDescription ICONS = new FontDescription.Resource(Vincoli.id("simboli"));

    public final String id;
    public final int colour;
    /** For words: it must be read on the sky and on the dark. */
    public final int text;

    Vincolo(String id, int colour, int text) {
        this.id = id;
        this.colour = colour;
        this.text = text;
    }

    public int bit() {
        return 1 << this.ordinal();
    }

    public boolean in(int mask) {
        return (mask & this.bit()) != 0;
    }

    public boolean isJob() {
        return this.ordinal() < Action.values().length;
    }

    /** What a job lets you do (null for the others). */
    public @Nullable Action action() {
        return this.isJob() ? Action.values()[this.ordinal()] : null;
    }

    /** It needs more than one player to mean something: everybody gets it. */
    public boolean shared() {
        return this == VITA_CONDIVISA || this == LEGATI;
    }

    /** What cannot be together with this one. */
    public int against() {
        return switch (this) {
            case GIGANTE -> MINUSCOLO.bit();
            case MINUSCOLO -> GIGANTE.bit();
            default -> 0;
        };
    }

    public static @Nullable Vincolo byOrdinal(int i) {
        return i >= 0 && i < values().length ? values()[i] : null;
    }

    public static @Nullable Vincolo byId(String id) {
        for (Vincolo v : values()) {
            if (v.id.equalsIgnoreCase(id)) {
                return v;
            }
        }
        return null;
    }

    /** All those in a mask, in order. */
    public static List<Vincolo> list(int mask) {
        List<Vincolo> out = new ArrayList<>(2);
        for (Vincolo v : values()) {
            if (v.in(mask)) {
                out.add(v);
            }
        }
        return out;
    }

    public static String ids(int mask) {
        return mask == 0 ? "niente" : String.join(", ", list(mask).stream().map(v -> v.id).toList());
    }

    /** "SPACCATUTTO", in its colour. */
    public MutableComponent title() {
        return Component.translatable("vincoli.nome." + this.id).withColor(this.text);
    }

    /** Its symbol, as text. */
    public MutableComponent glyph() {
        return Component.literal(String.valueOf((char) ('\uE000' + this.ordinal()))).withStyle(s -> s.withFont(ICONS).withColor(0xFFFFFF));
    }

    /** The symbols of all those in a mask. */
    public static MutableComponent glyphs(int mask) {
        MutableComponent c = Component.empty();
        for (Vincolo v : list(mask)) {
            c.append(v.glyph());
        }
        return c;
    }
}
