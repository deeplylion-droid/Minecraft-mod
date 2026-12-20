package com.claudetto.brain;

import com.claudetto.config.Config;

import java.time.LocalDate;

/**
 * What he knows about the group (scheda.md, written by the players) and what he remembers from the games before
 * (memoria.md: notes he wrote with "ricorda" and a short summary at the end of every game). Both files are in
 * config/claudetto and can be edited by hand.
 */
final class Memory {
    /** Only the end of a very long memory goes in the prompt (the newest things). */
    private static final int MAX_MEMORY_CHARS = 12000;
    private static final int MAX_SHEET_CHARS = 16000;

    private Memory() {}

    static String sheet() {
        String s = Config.read("scheda.md").strip();
        return s.length() > MAX_SHEET_CHARS ? s.substring(0, MAX_SHEET_CHARS) : s;
    }

    static String memory() {
        String s = Config.read("memoria.md").strip();
        if (s.length() <= MAX_MEMORY_CHARS) return s;
        String tail = s.substring(s.length() - MAX_MEMORY_CHARS);
        int nl = tail.indexOf('\n');
        return "(...)\n" + (nl >= 0 ? tail.substring(nl + 1) : tail);
    }

    /** A note he wants to keep (the "ricorda" tool): written at once, so it survives a crash. */
    static synchronized void note(String text) {
        append("- " + LocalDate.now() + ": " + text.strip());
    }

    /** The summary he writes when he leaves. */
    static synchronized void summary(String text) {
        String t = text.strip();
        if (t.isEmpty()) return;
        append("\n## Partita del " + LocalDate.now() + "\n" + t);
    }

    static synchronized void clear() {
        Config.write("memoria.md", "");
    }

    private static void append(String line) {
        String old = Config.read("memoria.md");
        String sep = old.isEmpty() || old.endsWith("\n") ? "" : "\n";
        Config.write("memoria.md", old + sep + line + "\n");
    }
}
