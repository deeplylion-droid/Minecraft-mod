package com.claudetto.brain;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/**
 * What happened since the last time he thought: chat, voice, his tasks, damage... Important lines make him think
 * soon; small ones (an action bar message) wait for the next time. Filled from the server thread and from the
 * voice thread.
 */
final class Events {
    private static final int MAX = 40;

    private final Deque<String> lines = new ArrayDeque<>();
    private boolean important;
    private String lastLine = "";
    private long lastLineAt;

    synchronized void add(String line, boolean makesHimThink) {
        if (line == null || line.isBlank()) return;
        long now = System.currentTimeMillis();
        // The same line twice within a few seconds (an action bar repeated every tick) counts once
        if (line.equals(lastLine) && now - lastLineAt < 8000) return;
        lastLine = line;
        lastLineAt = now;
        lines.add(line);
        while (lines.size() > MAX) lines.poll();
        if (makesHimThink) important = true;
    }

    synchronized boolean hasImportant() {
        return important;
    }

    synchronized boolean isEmpty() {
        return lines.isEmpty();
    }

    synchronized List<String> take() {
        List<String> out = new ArrayList<>(lines);
        lines.clear();
        important = false;
        return out;
    }

    synchronized void clear() {
        lines.clear();
        important = false;
    }
}
