package com.catena.game;

import java.util.List;
import java.util.Locale;

/** The silly name of a couple: the first half of one name and the second half of the other (Mario + Luigi = Marigi). */
public final class Names {
    private Names() {
    }

    public static String of(List<String> names) {
        if (names.isEmpty()) {
            return "?";
        }
        String out = clean(names.get(0));
        for (int i = 1; i < names.size(); i++) {
            out = fuse(out, clean(names.get(i)));
        }
        return out.substring(0, 1).toUpperCase(Locale.ROOT) + out.substring(1);
    }

    /** Without the tag of the group, the numbers and the underscores: SpinaWGF is Spina, Alex_24 is Alex. */
    static String clean(String name) {
        String n = name.replaceAll("(?i)wgf|xx|official|_yt|yt_", "").replaceAll("[^\\p{L}]", "");
        return n.length() < 2 ? name : n;
    }

    private static boolean vowel(char c) {
        return "aeiouyàèéìòù".indexOf(Character.toLowerCase(c)) >= 0;
    }

    /** Cuts both names about in the middle, where a vowel meets a consonant (so it can be said aloud). */
    static String fuse(String a, String b) {
        double best = Double.MAX_VALUE;
        String out = a + b;
        for (int i = Math.min(2, a.length()); i <= Math.max(2, a.length() - 1) && i <= a.length(); i++) {
            for (int j = 1; j <= Math.max(1, b.length() - 2) && j < b.length(); j++) {
                double score = Math.abs(i - a.length() / 2.0) + Math.abs(j - b.length() / 2.0);
                if (vowel(a.charAt(i - 1)) == vowel(b.charAt(j))) {
                    score += 2.0;
                }
                String made = a.substring(0, i) + b.substring(j).toLowerCase(Locale.ROOT);
                score -= Math.min(made.length(), 9) * 0.01;
                if (made.length() > 12) {
                    score += made.length() - 12;
                }
                if (made.equalsIgnoreCase(a) || made.equalsIgnoreCase(b)) {
                    score += 3.0;
                }
                if (score < best) {
                    best = score;
                    out = made;
                }
            }
        }
        return out;
    }
}
