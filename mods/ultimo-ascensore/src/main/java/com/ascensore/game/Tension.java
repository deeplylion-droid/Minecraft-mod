package com.ascensore.game;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.List;

/**
 * How much time they are given to pull the lever. More people means more hands on the lever and more eyes on the corridor: so the more they are, the less time there is.
 * And it learns: every time they shut a monster out it counts how long they needed, and from then on it gives them only a little more than that. Whoever is quick does not
 * get bored, whoever is slow has a chance; who does not pay attention loses in any case. No classes of Minecraft here: it is tried by itself with thousands of descents.
 */
public final class Tension {
    /** Each hand more makes the time shorter. */
    private static final double HAND = 0.16;
    /** How many of their last reactions count, and how many are needed to trust them completely. */
    private static final int KEPT = 9;
    private static final double TRUST = 7.0;
    /** Shutting the doors on a monster that still looks human: somebody has noticed something. */
    private static final double GUESSED = 0.6;
    /** Every defeat gives them a little more time: it must be hard, not endless. */
    private static final double[] MERCY = {1.0, 1.18, 1.42, 1.70, 2.0};

    private final Difficulty difficulty;
    private final Deque<Double> last = new ArrayDeque<>();
    private int players = 1;
    private int lost;

    public Tension(Difficulty difficulty) {
        this.difficulty = difficulty;
    }

    public Difficulty difficulty() {
        return this.difficulty;
    }

    public void players(int n) {
        this.players = Math.max(1, Math.min(8, n));
    }

    /** 0 = one alone, 1 = six or more. */
    public double crowd() {
        return Math.min(1.0, (this.players - 1) / 5.0);
    }

    /** Seconds between the moment a monster shows itself and the last moment to pull the lever. */
    public double margin(double p) {
        double mercy = MERCY[Math.min(MERCY.length - 1, this.lost)];
        double alone = this.difficulty.alone(p) * mercy;
        double out = alone / (1.0 + HAND * (this.players - 1));
        double usual = this.usual();
        if (usual > 0.0) {
            double wanted = Math.min(alone, usual * this.difficulty.reactions(p) * mercy);
            out += (wanted - out) * Math.min(1.0, this.last.size() / TRUST);
        }
        return Math.max(this.difficulty.least, out);
    }

    /** Their usual reaction in seconds: the one in the middle of the last few (0 = not known yet). */
    public double usual() {
        if (this.last.size() < 3) {
            return 0.0;
        }
        List<Double> sorted = new ArrayList<>(this.last);
        Collections.sort(sorted);
        int n = sorted.size();
        return n % 2 == 1 ? sorted.get(n / 2) : (sorted.get(n / 2 - 1) + sorted.get(n / 2)) / 2.0;
    }

    private void add(double seconds) {
        this.last.addLast(Math.max(0.35, Math.min(3.5, seconds)));
        while (this.last.size() > KEPT) {
            this.last.removeFirst();
        }
    }

    /** They pulled the lever so long after it showed itself. */
    public void reacted(double seconds) {
        this.add(seconds);
    }

    /** They pulled it before it showed itself. */
    public void guessed() {
        this.add(GUESSED);
    }

    /** They were too slow. */
    public void beaten(double margin) {
        this.add(margin + 0.3);
        this.lost++;
    }

    /** How many floors the lift goes up when they shut the doors in the face of a person: with many hands on the lever, pulling it at the first doubt must cost something. */
    public int penalty() {
        return this.players >= 4 ? 2 : 1;
    }
}
