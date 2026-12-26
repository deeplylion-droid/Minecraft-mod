package com.soldi.config;

import java.util.Locale;

/**
 * One button of the director's remote, from the file.
 *
 * @param amount  euros (tax, payday), the lottery's ticket, or the whole rain
 * @param percent part of the wallet (tax, Robin Hood)
 * @param prize   the lottery's prize on top of the tickets
 * @param sale    what the counter pays, multiplied (prices)
 * @param cost    what everything costs, multiplied (prices)
 * @param ticks   how long it lasts (prices, rain)
 */
public record EventSpec(String id, Kind kind, String name, int amount, double percent, int prize, double sale, double cost, int ticks) {
    public enum Kind {
        TASSA, PREZZI, LOTTERIA, PAGA, PIOGGIA, ROBIN;

        public final String id = name().toLowerCase(Locale.ROOT);

        public static Kind byId(String s) {
            for (Kind k : values()) {
                if (k.id.equalsIgnoreCase(s)) {
                    return k;
                }
            }
            return null;
        }
    }

    /** The icon of the button and of the banner ({@code textures/gui/hud/icone/<icon>.png}). */
    public String icon() {
        return switch (this.kind) {
            case TASSA -> "tassa";
            case LOTTERIA -> "lotteria";
            case PAGA -> "paga";
            case PIOGGIA -> "pioggia";
            case ROBIN -> "robin";
            case PREZZI -> this.sale < 1.0 && this.cost >= 1.0 ? "prezzi_giu" : this.cost > 1.0 ? "prezzi_su" : "saldi";
        };
    }
}
