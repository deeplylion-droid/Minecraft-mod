package com.naufraghi.quest;

/**
 * Tobia's stories round the fire: one an evening, in order. Each is a handful of lines (a bubble
 * each, with a gesture and a time on screen worked out from the length of the Italian text) and a
 * parting gift. The told ones stay in the journal.
 */
public final class Stories {
    public static final int COUNT = 8;
    public static final int LINES = 7;
    public static final String[] IDS = {"widow", "ship", "snake", "hat", "golden", "ghost", "storm", "stay"};
    /** Ticks each line stays up. */
    private static final int[][] TICKS = {
            {102, 116, 110, 94, 116, 113, 90},   // widow
            {101, 107, 115, 123, 112, 91, 103},   // ship
            {89, 100, 116, 108, 120, 113, 104},   // snake
            {104, 109, 109, 106, 122, 97, 72},   // hat
            {106, 100, 106, 119, 115, 96, 97},   // golden
            {91, 106, 94, 111, 116, 104, 99},   // ghost
            {104, 116, 124, 120, 120, 97, 107},   // storm
            {94, 105, 116, 94, 106, 109, 94},   // stay
    };
    /** Tobia's gesture on each line (his overlays: 1 talk, 2 wave, 3 point, 5 angry, 6 nod, 7 sad). */
    private static final int[][] GESTURES = {
            {1, 3, 1, 7, 5, 1, 6},   // widow
            {3, 1, 1, 7, 1, 6, 5},   // ship
            {1, 1, 3, 7, 5, 1, 6},   // snake
            {1, 3, 5, 1, 1, 7, 6},   // hat
            {1, 7, 1, 7, 3, 1, 6},   // golden
            {1, 3, 1, 7, 1, 1, 2},   // ghost
            {1, 1, 3, 5, 1, 6, 1},   // storm
            {1, 1, 3, 1, 7, 1, 6},   // stay
    };

    private Stories() {
    }

    public static String title(int story) {
        return "naufraghi.story." + IDS[story] + ".title";
    }

    public static String line(int story, int line) {
        return "naufraghi.story." + IDS[story] + "." + (line + 1);
    }

    public static String gift(int story) {
        return "naufraghi.story." + IDS[story] + ".gift";
    }

    public static int ticks(int story, int line) {
        return TICKS[story][line];
    }

    public static int gesture(int story, int line) {
        return GESTURES[story][line];
    }
}
