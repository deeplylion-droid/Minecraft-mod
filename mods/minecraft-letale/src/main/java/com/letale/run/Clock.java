package com.letale.run;

/** Times as the players read them. */
public final class Clock {
    private Clock() {
    }

    /** 1:02:03 or 12:34. */
    public static String format(long ticks) {
        long s = Math.max(0, ticks) / 20;
        long h = s / 3600;
        long m = s / 60 % 60;
        long sec = s % 60;
        return h > 0 ? String.format("%d:%02d:%02d", h, m, sec) : String.format("%d:%02d", m, sec);
    }
}
