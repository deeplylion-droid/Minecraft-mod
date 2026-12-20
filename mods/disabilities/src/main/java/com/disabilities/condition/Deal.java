package com.disabilities.condition;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * The new conditions dealt every few minutes (1.2.0): everybody gets a whole new random hand, in
 * place of the old one. Plain numbers, no Minecraft classes: it can be tried on its own.
 *
 * <p>Rules, from the strictest: no card in two hands (when {@code unique}), no card the player has
 * now, no card of a player who is offline ({@code reserved}); then the player may keep some of their
 * own; then two players may share a card; then anything. Every hand only has cards that go
 * together ({@link Condition#compatible}).
 */
public final class Deal {
    private Deal() {
    }

    private static final int TRIES = 200;

    /**
     * @param current  every player's cards now
     * @param sizes    how many cards each player gets
     * @param reserved cards nobody may get (players offline keep them)
     * @return the new hands, in the same order; a hand that cannot be dealt stays as it is
     */
    public static long[] deal(long[] current, int[] sizes, long reserved, boolean unique, Random random) {
        int n = current.length;
        long all = Condition.allMask();
        for (int level = 0; level < 4; level++) {
            boolean distinct = unique && level <= 1;
            boolean avoidOwn = level == 0 || level == 2;
            long blocked = level <= 2 ? reserved : 0L;
            for (int attempt = 0; attempt < TRIES; attempt++) {
                long[] out = tryOnce(current, sizes, all & ~blocked, distinct, avoidOwn, random);
                if (out != null) {
                    return out;
                }
            }
        }
        return current.clone();
    }

    private static long[] tryOnce(long[] current, int[] sizes, long pool, boolean distinct, boolean avoidOwn, Random random) {
        int n = current.length;
        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            order.add(i);
        }
        Collections.shuffle(order, random);
        long[] out = new long[n];
        long used = 0L;
        for (int i : order) {
            long allowed = pool;
            if (distinct) {
                allowed &= ~used;
            }
            if (avoidOwn) {
                allowed &= ~current[i];
            }
            long hand = Condition.randomSet(allowed, sizes[i], random);
            if (hand == -1L || Long.bitCount(hand) != sizes[i]) {
                return null;
            }
            out[i] = hand;
            used |= hand;
        }
        return out;
    }
}
