package com.chiride.game;

/** Which pieces of the clown are on: the more hearts are lost, the more of them. Only numbers in here (both sides use it). */
public enum Costume {
    NOSE("naso"),
    BOW("papillon"),
    SHOES("scarpe"),
    PAINT("trucco"),
    GLOVES("guanti"),
    WIG("parrucca"),
    TROUSERS("pantaloni"),
    RUFF("gorgiera"),
    JACKET("giacca"),
    HAT("cappellino");

    public final String id;

    Costume(String id) {
        this.id = id;
    }

    /** How many pieces who has {@code left} hearts of {@code all} wears. */
    public static int pieces(int left, int all) {
        int lost = Math.max(0, all - left);
        return lost == 0 ? 0 : left <= 0 ? values().length : Math.max(1, Math.min(values().length, Math.round(lost * values().length / (float) Math.max(1, all))));
    }
}
