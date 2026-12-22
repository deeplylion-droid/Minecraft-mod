package com.troll.client.render;

/** The visual effects' cheap random numbers (same on every client for the same tick). */
public final class TrollVisualHash {
    private TrollVisualHash() {
    }

    public static float of(long a, int b) {
        return TrollVisual.hash(a, b);
    }
}
