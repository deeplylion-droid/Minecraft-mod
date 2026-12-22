package com.ondate.scenario;

import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * A wave: its groups, the siren before it (normal or "maximum alert"), the pause after it (seconds, -1 = the
 * scenario's), the time of day it brings ({@code giorno}, {@code tramonto}, {@code notte}, {@code alba} or a
 * number of ticks; null = unchanged) and how long it may last at most (seconds, 0 = until every mob is dead).
 * {@code pauseBefore} is the pause before it (seconds, -1 = not given: the previous wave's pause).
 */
public record Wave(String name, List<Group> groups, Alarm alarm, int pauseAfter, int pauseBefore, @Nullable Long time, int maxSeconds,
                   String description) {

    /** How many creatures in all with {@code extra} players beyond the base number. */
    public int total(int extra) {
        int n = 0;
        for (Group g : this.groups) {
            n += g.count(extra);
        }
        return n;
    }

    /** The sides the wave comes from, as the bit mask of {@link Side#bit()}. */
    public int sides() {
        int mask = 0;
        for (Group g : this.groups) {
            mask |= g.side() == Side.TUTTI ? (Side.NORD.bit() | Side.EST.bit() | Side.SUD.bit() | Side.OVEST.bit()) : g.side().bit();
        }
        return mask;
    }

    public enum Alarm {
        NESSUNO, NORMALE, MASSIMO;

        public static @Nullable Alarm byName(String s) {
            return switch (s.toLowerCase(java.util.Locale.ROOT).replace("_", "").replace(" ", "")) {
                case "nessuno", "nessuna", "no", "niente", "off" -> NESSUNO;
                case "normale", "si", "sì", "on", "normal" -> NORMALE;
                case "massimo", "massima", "allertamassima", "max", "massimaallerta", "rossa" -> MASSIMO;
                default -> null;
            };
        }
    }
}
