package com.chiride.voice;

import java.util.Arrays;
import org.jspecify.annotations.Nullable;

/**
 * One player's voice, 20 ms at a time, and whether he is laughing. Every tenth of a second with a voice in it the last second
 * goes through the network ({@link Ear}) and what comes out goes to {@link Smile}, which knows the last two seconds. A laugh
 * is said when it has been one for a few looks in a row. Only numbers in here, so it can be tried on recordings.
 */
public class Laugher {
    /** 20 ms at 16 kHz. */
    public static final int FRAME = 320;
    /** Frames between two looks. */
    private static final int EVERY = 5;
    private static final int COLUMNS = Ear.COLUMNS;
    /** Silent tenths of a second inside a laugh that do not count (ha... ha... ha). */
    private static final int HOLES = 2;
    private static final int RECENT = 8;
    /** Laughter, snicker and chuckle among the 521 sounds of the big network. */
    private static final int[] LAUGHS = {13, 16, 18};
    /**
     * The big network has its own idea of a laugh ("the second opinion", 0-1, the best of the last {@link #RECENT} tenths of a
     * second). When it is under {@link #AGREES} the small ones have to be surer: {@link #WEIGHT} more for every ten times less.
     */
    private static final float AGREES = 0.316F;
    private static final float WEIGHT = 2.0F;
    /** Under this it is no laugh, whatever the small ones say. */
    private static final float NONSENSE = 0.003F;
    /** The network wants at least this many columns (10 ms each) of a phrase. */
    private static final int LEAST = 30;

    // ------------------------------------------------------------------ settings
    /** How loud is a voice (0 = -60 dB, 100 = as loud as it can be). */
    public volatile float threshold = 25.0F;
    /** How sure it has to be, and for how many looks in a row. */
    public volatile float sure = 1.0F;
    public volatile int looks = 2;
    /** Seconds after a laugh in which the same laugh goes on. */
    public volatile float pause = 8.0F;

    private final Smile.@Nullable Memory memory;
    private final Habits habits;
    private final Mel mel = new Mel();
    /** The last samples, the newest at the end. */
    private final float[] sound = new float[1024];
    private final float[] energy = new float[COLUMNS * Mel.BANDS];
    private final float[] power = new float[COLUMNS];
    private final float[] picture = new float[COLUMNS * Mel.BANDS];

    private float loudness;
    private float quiet = 100.0F;
    private int since;
    private int look;
    /** 20 ms steps since the beginning, and the tenth of a second of the last look. */
    private volatile long frame;
    private long tenth = -1;
    private int inARow;
    private int missed;
    /** The second opinions of the last tenths of a second. */
    private final float[] opinions = new float[RECENT];
    /** How much it sounds like a laugh, both opinions together. */
    private volatile float score = -10.0F;
    /** What the score has to be now, for this player. */
    private volatile float needed;
    private float silent = 100.0F;

    /** The scores of the last looks and when they were (tenths of a second), for {@link #peak}. */
    private final float[] scores = new float[128];
    private final long[] times = new long[128];
    private int written;

    private volatile float level;
    private volatile float meter;
    private volatile boolean voice;

    public Laugher(@Nullable Smile smile, Habits habits) {
        this.memory = smile == null ? null : smile.memory();
        this.habits = habits;
    }

    /** Another player, or he was away. */
    public void forget() {
        Arrays.fill(this.sound, 0.0F);
        Arrays.fill(this.energy, 0.0F);
        Arrays.fill(this.power, 0.0F);
        if (this.memory != null) {
            this.memory.forget();
        }
        this.loudness = 0.0F;
        this.quiet = this.silent = 100.0F;
        this.since = this.look = this.inARow = this.missed = 0;
        Arrays.fill(this.opinions, 0.0F);
        this.tenth = -1;
        this.frame = 0;
        synchronized (this.scores) {
            this.written = 0;
        }
        this.score = -10.0F;
        this.level = this.meter = 0.0F;
        this.voice = false;
    }

    /**
     * The next 20 ms.
     *
     * @param samples what came (null = nothing)
     * @param ear the network of this thread (null = too much to do now: this look is skipped)
     * @return a laugh begins here
     */
    public boolean frame(float @Nullable [] samples, @Nullable Ear ear) {
        this.frame++;
        System.arraycopy(this.sound, FRAME, this.sound, 0, this.sound.length - FRAME);
        if (samples == null) {
            Arrays.fill(this.sound, this.sound.length - FRAME, this.sound.length, 0.0F);
        } else {
            System.arraycopy(samples, 0, this.sound, this.sound.length - FRAME, FRAME);
        }
        double e = 0.0;
        for (int i = this.sound.length - FRAME; i < this.sound.length; i++) {
            e += this.sound[i] * this.sound[i];
        }
        float now = (float) Math.max(0.0, (10.0 * Math.log10(e / FRAME + 1.0E-9) + 60.0) / 60.0 * 100.0);
        // up at once, down gently
        this.loudness = Math.max(now, this.loudness - 4.0F);
        this.level = Math.min(100.0F, this.loudness);
        boolean voice = this.loudness >= this.threshold - (this.quiet < 0.3F ? 4.0F : 0.0F);
        this.voice = voice;
        int columns = FRAME / Mel.HOP;
        System.arraycopy(this.energy, columns * Mel.BANDS, this.energy, 0, this.energy.length - columns * Mel.BANDS);
        System.arraycopy(this.power, columns, this.power, 0, COLUMNS - columns);
        for (int c = 0; c < columns; c++) {
            int at = this.sound.length - Mel.WINDOW - (columns - 1 - c) * Mel.HOP;
            this.mel.column(this.sound, at, this.energy, (COLUMNS - columns + c) * Mel.BANDS);
            float p = 0.0F;
            for (int i = 0; i < Mel.WINDOW; i++) {
                p += this.sound[at + i] * this.sound[at + i];
            }
            this.power[COLUMNS - columns + c] = p / Mel.WINDOW;
        }
        if (voice) {
            if (this.quiet > 0.5F) {
                this.since = 0;
            }
            if (this.quiet > 0.25F) {
                this.look = 0;
            }
            this.quiet = 0.0F;
        } else {
            this.quiet += 0.02F;
            this.meter = Math.max(0.0F, this.meter - 0.03F);
        }
        this.silent += 0.02F;
        this.since = Math.min(COLUMNS, this.since + columns);
        if (voice && this.since >= LEAST && --this.look <= 0 && ear != null) {
            this.look = EVERY;
            return this.judge(ear);
        }
        return false;
    }

    /** 20 ms more of a long silence: there is nothing to listen to, but the clock goes on. */
    public void away() {
        this.frame++;
        this.quiet = Math.min(1.0E4F, this.quiet + 0.02F);
        this.silent = Math.min(1.0E4F, this.silent + 0.02F);
        this.level = this.loudness = 0.0F;
        this.meter = Math.max(0.0F, this.meter - 0.03F);
    }

    private boolean judge(Ear ear) {
        if (this.memory == null) {
            return false;
        }
        long now = this.frame / EVERY;
        // the tenths of a second in between were silent (or skipped)
        int empty = (int) Math.min(100, now - this.tenth - 1);
        for (int i = Math.min(15, empty); i > 0; i--) {
            this.memory.silence();
            this.opinions[Math.floorMod(now - i, RECENT)] = 0.0F;
        }
        if (empty > HOLES) {
            this.missed += empty - HOLES;
            if (this.missed > 1) {
                this.inARow = 0;
            }
        }
        this.tenth = now;
        double sum = 0.0;
        for (int c = COLUMNS - this.since; c < COLUMNS; c++) {
            sum += this.power[c];
        }
        Mel.picture(this.energy, COLUMNS, this.since, gain(sum / this.since), this.picture);
        float[] sounds = ear.listen(this.picture);
        float second = 0.0F;
        for (int k : LAUGHS) {
            second = Math.max(second, sounds[k]);
        }
        this.opinions[Math.floorMod(now, RECENT)] = second;
        float small = this.memory.voice(ear.meaning(), this.since / (float) COLUMNS);
        float opinion = this.secondOpinion();
        this.score = small + WEIGHT * (float) Math.log10(Math.min(AGREES, opinion + 1.0E-4F) / AGREES);
        synchronized (this.scores) {
            this.scores[this.written % this.scores.length] = this.score;
            this.times[this.written % this.scores.length] = now;
            this.written++;
        }
        this.habits.add(small, now);
        this.needed = this.habits.threshold(this.sure);
        if (this.score > this.needed) {
            this.inARow++;
            this.missed = 0;
        } else if (++this.missed > 1) {
            // one look may go wrong in the middle of a laugh, not two
            this.inARow = 0;
        }
        float live = 1.0F / (1.0F + (float) Math.exp(-(this.score - this.needed + 0.8F) * 0.9F));
        this.meter = this.meter + (live - this.meter) * (live > this.meter ? 0.55F : 0.3F);
        if (this.inARow >= this.looks && this.silent >= this.pause && opinion >= NONSENSE) {
            this.silent = 0.0F;
            this.habits.laughed(now);
            return true;
        }
        return false;
    }

    private float secondOpinion() {
        float most = 0.0F;
        for (float o : this.opinions) {
            most = Math.max(most, o);
        }
        return most;
    }

    /** Every voice as loud as the others. */
    private static float gain(double power) {
        return (float) Math.min(30.0, 0.1 / Math.sqrt(power + 1.0E-9));
    }

    // ------------------------------------------------------------------ for the game (any thread)

    /** How near he is to laughing, 0-1. */
    public float meter() {
        return this.meter;
    }

    /** How loud, 0 (-60 dB) to 100. */
    public float level() {
        return this.level;
    }

    public boolean voice() {
        return this.voice;
    }

    /**
     * How much like a laugh the most suspicious moment of the last seconds was: a score (-10 = nothing was said). Seconds of
     * voice, whenever he said it: the same that the referee's tape plays.
     */
    public float peak(float seconds) {
        int looks = Math.min(this.scores.length - 1, Math.round(seconds * 9.0F));
        float most = -10.0F;
        synchronized (this.scores) {
            for (int i = Math.max(1, this.written - looks); i < this.written; i++) {
                int a = (i - 1) % this.scores.length;
                int b = i % this.scores.length;
                if (this.times[b] - this.times[a] <= 2) {
                    most = Math.max(most, (this.scores[a] + this.scores[b]) / 2.0F);
                }
            }
        }
        return most;
    }

    /** A score in words that people understand, for him: 1-99 (63 = just enough). */
    public int percent(float score) {
        return (int) Math.max(1.0, Math.min(99.0, 100.0 / (1.0 + Math.exp(-(score - this.needed + 0.6) * 0.9))));
    }

    /** Is this moment still part of a laugh? */
    public boolean laughing() {
        return this.inARow >= this.looks && this.quiet < 0.4F;
    }

    public float score() {
        return this.score;
    }

    public String describe() {
        return String.format(java.util.Locale.ROOT, "score %.1f of %.1f (%s), %d in a row, second opinion %.3f, level %.0f, meter %.2f", this.score, this.needed, this.habits, this.inARow, this.secondOpinion(), this.level, this.meter);
    }
}
