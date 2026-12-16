package com.disabilities.condition;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Disabilità Mescolate: every few minutes the conditions in play change hands. Only masks, no game
 * classes, so it can be tried outside the game.
 *
 * <p>Everyone gets a whole new hand: none of the cards they hold now and, when it can be done, none of
 * the ones they held the round before (two players alone would otherwise just swap back and forth).
 * The cards come first from the other players' hands, as the user asked ("si scambiano tra le varie
 * persone"); new ones from the deck only when those are not enough (one player alone, or cards that do
 * not go together). With the "unique" rule two players never hold the same card, and nobody gets the
 * cards of the players who are offline (they keep theirs).
 *
 * <p>When the rules cannot all be kept, they are dropped one at a time: first "not the ones of the round
 * before", then "a completely new hand", then "nobody else has it".
 */
public final class Shuffle {
    private Shuffle() {
    }

    /** One player: what they hold now, what they held the round before, how many cards they get. */
    public record Hand(int current, int previous, int size) {
    }

    /** Tries per level: the best one (most cards from the others) is kept. */
    private static final int TRIES = 300;
    private static final int ENOUGH = 60;

    /**
     * The new hands, in the same order as {@code hands}. A player who cannot be served at all keeps
     * their hand (never happens with 27 conditions and up to 6 cards).
     *
     * @param reserved cards nobody may get (held by offline players): only with {@code unique}
     */
    public static int[] deal(Hand[] hands, int reserved, boolean unique, Random random) {
        int inPlay = 0;
        for (Hand h : hands) {
            inPlay |= h.current();
        }
        // 0: new hand, nothing from last round, nobody shares a card
        // 1: new hand, nobody shares a card
        // 2: as new as possible, nobody shares a card
        // 3-5: the same, but cards may be shared (more players than cards: as few as possible)
        for (int level = 0; level <= 5; level++) {
            int[] best = null;
            int bestScore = Integer.MIN_VALUE;
            int found = 0;
            for (int attempt = 0; attempt < TRIES && found < ENOUGH; attempt++) {
                int[] out = attempt(hands, unique ? reserved : 0, level, inPlay, random);
                if (out == null) {
                    continue;
                }
                found++;
                int score = score(hands, out, inPlay);
                if (score > bestScore) {
                    best = out;
                    bestScore = score;
                }
            }
            if (best != null) {
                return best;
            }
        }
        int[] same = new int[hands.length];
        for (int i = 0; i < hands.length; i++) {
            same[i] = hands[i].current();
        }
        return same;
    }

    private static int[] attempt(Hand[] hands, int reserved, int level, int inPlay, Random random) {
        int n = hands.length;
        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            order.add(i);
        }
        Collections.shuffle(order, random);
        boolean distinct = level <= 2;
        int rule = level % 3;
        int used = reserved;
        int[] out = new int[n];
        for (int i : order) {
            Hand h = hands[i];
            int avoid = distinct ? used : reserved;
            if (rule != 2) {
                avoid |= h.current();
            }
            if (rule == 0) {
                avoid |= h.previous();
            }
            int allowed = Condition.allMask() & ~avoid;
            int others = allowed & inPlay & ~h.current();
            int deck = allowed & ~inPlay;
            // the other players' cards first, then the deck, then (only when allowed) their own;
            // when cards may be shared, the ones nobody got yet this round come first
            int hand = fill(0, others & ~used, h.size(), random);
            hand = fill(hand, deck & ~used, h.size(), random);
            hand = fill(hand, others, h.size(), random);
            hand = fill(hand, deck, h.size(), random);
            hand = fill(hand, allowed & h.current(), h.size(), random);
            if (Integer.bitCount(hand) < h.size()) {
                return null;
            }
            out[i] = hand;
            used |= hand;
        }
        return out;
    }

    /** Adds random cards from {@code pool} that go with the hand, up to {@code size}. */
    private static int fill(int hand, int pool, int size, Random random) {
        if (Integer.bitCount(hand) >= size || pool == 0) {
            return hand;
        }
        List<Integer> bits = new ArrayList<>();
        for (int b = pool; b != 0; b &= b - 1) {
            bits.add(Integer.lowestOneBit(b));
        }
        Collections.shuffle(bits, random);
        for (int bit : bits) {
            if (Integer.bitCount(hand) >= size) {
                break;
            }
            if (Condition.compatible(hand | bit)) {
                hand |= bit;
            }
        }
        return hand;
    }

    /** More is better: cards taken from the other players, few kept, few shared, few back from last round. */
    static int score(Hand[] hands, int[] out, int inPlay) {
        int score = 0;
        int seen = 0;
        int shared = 0;
        for (int i = 0; i < hands.length; i++) {
            Hand h = hands[i];
            score += 10 * Integer.bitCount(out[i] & inPlay & ~h.current());
            score -= 100 * Integer.bitCount(out[i] & h.current());
            score -= 20 * Integer.bitCount(out[i] & h.previous());
            shared |= seen & out[i];
            seen |= out[i];
        }
        return score - 50 * Integer.bitCount(shared);
    }

    /** True if no new hand keeps a card of the old one. */
    public static boolean allChanged(Hand[] hands, int[] out) {
        for (int i = 0; i < hands.length; i++) {
            if ((out[i] & hands[i].current()) != 0) {
                return false;
            }
        }
        return true;
    }
}
