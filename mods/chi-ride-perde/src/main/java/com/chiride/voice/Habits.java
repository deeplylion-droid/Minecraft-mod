package com.chiride.voice;

import java.util.Arrays;

/**
 * How somebody talks when he does not laugh: the scores of his last minute and a half of voice. Some people always sound a
 * little as if they were laughing: for them it takes more. The votes of the VAR teach something too ({@link #lesson}).
 */
public final class Habits {
    /** Looks that are remembered, and how many it takes to say something. */
    private static final int MANY = 900;
    private static final int LEAST = 100;
    /** The last looks wait here: if a laugh comes they were its beginning and do not count. */
    private static final int WAIT = 12;
    /** Tenths of a second after a laugh begins that do not count either: a merry player must not make the mod deaf. */
    private static final int LAUGH = 80;
    /** A laugh is this much over what 95 % of his talk looks like. */
    private static final float OVER = 3.5F;
    /** ...but it never takes more than this over what it takes with everybody. */
    private static final float MOST = 2.5F;

    private final float[] scores = new float[MANY];
    private int written;
    private final float[] waiting = new float[WAIT];
    private int queued;
    private long until;
    private float usual = -100.0F;
    private volatile float bias;

    /** A look at his voice, {@code now} in tenths of a second. */
    void add(float score, long now) {
        if (this.until - now > LAUGH) {
            // he left and came back: the clock begins again
            this.until = 0;
        }
        if (now < this.until) {
            return;
        }
        if (this.queued == WAIT) {
            this.scores[this.written++ % MANY] = this.waiting[0];
            System.arraycopy(this.waiting, 1, this.waiting, 0, WAIT - 1);
            this.queued--;
            if (this.written >= LEAST && this.written % 20 == 0) {
                float[] s = Arrays.copyOf(this.scores, Math.min(MANY, this.written));
                Arrays.sort(s);
                this.usual = s[(int) (s.length * 0.95F)];
            }
        }
        this.waiting[this.queued++] = score;
    }

    /** What he said just now was a laugh. */
    void laughed(long now) {
        this.queued = 0;
        this.until = now + LAUGH;
    }

    /** How sure the network has to be with him. */
    float threshold(float sure) {
        return Math.max(sure, Math.min(sure + MOST, this.usual + OVER)) + this.bias;
    }

    /** The others have said that it was not a laugh (+) or that one was missed (-). */
    public void lesson(float much) {
        this.bias = Math.max(-1.5F, Math.min(2.0F, this.bias + much));
    }

    @Override
    public String toString() {
        return String.format(java.util.Locale.ROOT, "usual %.1f, lessons %.1f", this.usual, this.bias);
    }
}
