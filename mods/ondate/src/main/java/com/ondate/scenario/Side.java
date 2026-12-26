package com.ondate.scenario;

import java.util.Locale;
import org.jspecify.annotations.Nullable;

/**
 * Where a group comes from, seen from the bunker: north is towards -Z, east towards +X (as the compass and
 * F3 say). {@link #CASUALE} = anywhere around, a new side for every mob; {@link #TUTTI} = from the four
 * sides in turn.
 */
public enum Side {
    NORD("nord", 0, -1),
    NORDEST("nordest", 1, -1),
    EST("est", 1, 0),
    SUDEST("sudest", 1, 1),
    SUD("sud", 0, 1),
    SUDOVEST("sudovest", -1, 1),
    OVEST("ovest", -1, 0),
    NORDOVEST("nordovest", -1, -1),
    CASUALE("casuale", 0, 0),
    TUTTI("tutti", 0, 0),
    /** Only in the water of the abyss: from above and from below. */
    SOPRA("sopra", 0, 0),
    SOTTO("sotto", 0, 0);

    public final String id;
    /** The direction from the bunker towards this side (not normalised for the diagonals). */
    public final int dx;
    public final int dz;

    Side(String id, int dx, int dz) {
        this.id = id;
        this.dx = dx;
        this.dz = dz;
    }

    /** True for the eight real sides. */
    public boolean fixed() {
        return this.dx != 0 || this.dz != 0;
    }

    /** Angle of the direction (radians, atan2(z, x)). */
    public double angle() {
        return Math.atan2(this.dz, this.dx);
    }

    /** Bit of this side in the mask sent to the clients (bit 8 = random / all round, 9 = above, 10 = below). */
    public int bit() {
        return this.fixed() ? 1 << this.ordinal() : this == SOPRA ? 1 << 9 : this == SOTTO ? 1 << 10 : 1 << 8;
    }

    public boolean vertical() {
        return this == SOPRA || this == SOTTO;
    }

    public static final Side[] FOUR = {NORD, EST, SUD, OVEST};

    public static @Nullable Side byName(String name) {
        String n = name.toLowerCase(Locale.ROOT).replace("-", "").replace("_", "").replace(" ", "");
        for (Side s : values()) {
            if (s.id.equals(n)) {
                return s;
            }
        }
        return switch (n) {
            case "n", "north" -> NORD;
            case "s", "south" -> SUD;
            case "e", "east" -> EST;
            case "o", "w", "west" -> OVEST;
            case "ne", "northeast" -> NORDEST;
            case "se", "southeast" -> SUDEST;
            case "so", "sw", "southwest" -> SUDOVEST;
            case "no", "nw", "northwest" -> NORDOVEST;
            case "random", "caso", "acaso", "ovunque", "intorno" -> CASUALE;
            case "all", "tutto", "ognilato" -> TUTTI;
            case "alto", "dallalto", "up", "above" -> SOPRA;
            case "basso", "dalbasso", "down", "below" -> SOTTO;
            default -> null;
        };
    }
}
