package com.canta.voice;

import java.util.Arrays;
import java.util.Locale;
import org.jspecify.annotations.Nullable;

/**
 * From 20 ms of sound at a time to "she sings": how loud she is, whether it is a song or talk, and the two delays of the
 * light. Only numbers in here, so it can be tried on recordings.
 *
 * <p>A song is told from talk (laughs, shouts, coughs...) in two ways, put together: what the network makes of the last
 * second ({@link Ear}, {@link Taste}), and how much of it is notes that stay where they are ({@link Pitch}). Each look is
 * a little evidence for or against, and the evidence adds up and slowly fades.
 */
public class Singing {
    /** 20 ms at 16 kHz. */
    public static final int FRAME = 320;
    /** What is heard: nothing, a voice that talks (or laughs, or shouts), a song. */
    public static final int SILENCE = 0;
    public static final int TALK = 1;
    public static final int SONG = 2;

    // ------------------------------------------------------------------ settings, from the file
    public volatile float threshold = 40.0F;
    public volatile boolean onlySinging = true;
    public volatile float greenAfter = 0.3F;
    public volatile float redAfter = 0.7F;
    /** She holds the key: as good as singing. */
    public volatile boolean key;

    // ------------------------------------------------------------------ what the evidence is worth (found on recordings)
    /** How much one look counts, and how fast the evidence is forgotten (the chance that she starts or stops singing between two looks). */
    static float WEIGHT = 0.4F;
    static float CHANGE = 0.02F;
    /** Evidence for the green, and evidence against that ends it. */
    static float YES = 0.8F;
    static float NO = -1.5F;
    /** What held notes are worth. */
    static float HELD = 1.5F;
    static float HELD_FROM = 0.4F;
    static float MOST = 5.0F;
    /** Seconds of talk in a row that end the green. */
    static float TALK_AFTER = 0.8F;

    /** Frames between two looks. */
    private static final int EVERY = 5;
    private static final int COLUMNS = 96;
    private static final int LEAST = 30;
    /** The frames of the last second, for the held notes. */
    private static final int NOTES = 40;
    private static final float DT = FRAME / (float) Mel.RATE;

    private final @Nullable Ear ear;
    private final @Nullable Taste taste;
    private final Mel mel = new Mel();
    private final Pitch pitch = new Pitch();

    /** The last samples, the newest at the end. */
    private final float[] sound = new float[1024];
    /** The last {@link #COLUMNS} columns and how strong each was, the newest at the end. */
    private final float[] energy = new float[COLUMNS * Mel.BANDS];
    private final float[] power = new float[COLUMNS];
    private final float[] picture = new float[COLUMNS * Mel.BANDS];
    private final float[] note = new float[NOTES];
    private final float[] clean = new float[NOTES];

    private float loudness;
    /** Seconds: of voice in this phrase, since the last voice, of green so far without evidence. */
    private float loud;
    private float quiet = 100.0F;
    private float talk;
    /** Columns since the phrase began. */
    private int since;
    private int look;
    private float evidence;
    private float held;
    private float last;

    private volatile boolean on;
    private volatile int hears;
    private volatile float level;

    public Singing(@Nullable Ear ear, @Nullable Taste taste) {
        this.ear = ear;
        this.taste = taste;
    }

    /** Somebody else sings now. */
    public void forget() {
        Arrays.fill(this.sound, 0.0F);
        Arrays.fill(this.energy, 0.0F);
        Arrays.fill(this.power, 0.0F);
        Arrays.fill(this.clean, 0.0F);
        this.loudness = this.loud = this.talk = this.evidence = this.held = this.last = 0.0F;
        this.quiet = 100.0F;
        this.since = this.look = 0;
        this.on = false;
        this.hears = SILENCE;
        this.level = 0.0F;
    }

    /** The next 20 ms (null = nothing came). */
    public void frame(float @Nullable [] samples) {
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
        // up at once, down gently: a consonant is not a silence
        this.loudness = Math.max(now, this.loudness - 4.0F);
        this.level = Math.min(100.0F, this.loudness);
        boolean voice = this.loudness >= this.threshold - (this.quiet < 0.3F ? 4.0F : 0.0F);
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
        System.arraycopy(this.note, 1, this.note, 0, NOTES - 1);
        System.arraycopy(this.clean, 1, this.clean, 0, NOTES - 1);
        if (voice && now > 0.0F) {
            this.pitch.look(this.sound, this.sound.length - Pitch.SAMPLES);
            this.note[NOTES - 1] = this.pitch.note;
            this.clean[NOTES - 1] = this.pitch.clean;
        } else {
            this.clean[NOTES - 1] = 0.0F;
        }

        if (voice) {
            if (this.quiet > 0.5F) {
                this.since = 0;
            }
            if (this.quiet > 0.25F) {
                this.loud = 0.0F;
                this.look = 0;
            }
            this.quiet = 0.0F;
            this.loud += DT;
        } else {
            this.quiet += DT;
        }
        this.since = Math.min(COLUMNS, this.since + columns);
        this.fade(voice ? CHANGE / EVERY : CHANGE / EVERY / 2.0F);
        if (voice && this.since >= LEAST && --this.look <= 0) {
            this.look = EVERY;
            this.listen();
        }
        this.decide(voice);
    }

    /** She may have changed her mind since the last look. */
    private void fade(float chance) {
        double p = 1.0 / (1.0 + Math.exp(-this.evidence));
        p = p * (1.0 - chance) + (1.0 - p) * chance;
        this.evidence = (float) Math.log(p / (1.0 - p));
    }

    private void listen() {
        this.held = this.heldNotes();
        this.last = this.judge(this.since) + HELD * (this.held - HELD_FROM);
        this.evidence = Math.max(-MOST, Math.min(MOST, this.evidence + WEIGHT * this.last));
    }

    /** What the network makes of the last {@code length} columns: how much more likely a song than not. */
    protected float judge(int length) {
        if (this.ear == null || this.taste == null) {
            // no network: any voice is a song
            return 2.0F * MOST / WEIGHT;
        }
        double sum = 0.0;
        for (int c = COLUMNS - length; c < COLUMNS; c++) {
            sum += this.power[c];
        }
        Mel.picture(this.energy, COLUMNS, length, gain(sum / length), this.picture);
        this.ear.listen(this.picture);
        return this.taste.song(this.ear.meaning(), length);
    }

    /** Every voice as loud as the others: the network does not have to know how far the microphone is. */
    public static float gain(double power) {
        return (float) Math.min(30.0, 0.1 / Math.sqrt(power + 1.0E-9));
    }

    /** How much of the voice of the last moments is on a note that stays where it is for a fifth of a second (0 to 1). */
    private float heldNotes() {
        int n = Math.min(NOTES, this.since / 2);
        int voiced = 0;
        int still = 0;
        int run = 0;
        for (int i = NOTES - n; i < NOTES; i++) {
            if (this.clean[i] < 0.75F) {
                run = 0;
                continue;
            }
            voiced++;
            // the slow swing of a singer's voice is still the same note
            run = run > 0 && Math.abs(this.note[i] - this.note[i - 1]) < 0.55F ? run + 1 : 1;
            if (run >= 10 && Math.abs(this.note[i] - this.note[i - 9]) < 1.3F) {
                still += run == 10 ? 10 : 1;
            }
        }
        return voiced < 6 ? 0.0F : Math.min(1.0F, still / (float) voiced);
    }

    private void decide(boolean voice) {
        boolean song = this.on ? this.evidence > NO : this.evidence > YES;
        this.hears = this.quiet > 0.2F ? SILENCE : song || !this.onlySinging ? SONG : TALK;
        boolean good = song || !this.onlySinging;
        this.talk = voice && !good ? this.talk + DT : good ? 0.0F : this.talk;
        if (this.key) {
            // the key is a voice that always sings
            this.keyFor += DT;
            this.keyQuiet = 0.0F;
        } else {
            this.keyFor = 0.0F;
            this.keyQuiet += DT;
        }
        if (!this.on) {
            this.on = this.keyFor >= this.greenAfter || voice && good && this.loud >= this.greenAfter;
        } else if (this.keyQuiet >= this.redAfter && (this.quiet >= this.redAfter || this.talk >= TALK_AFTER)) {
            this.on = false;
        }
    }

    private float keyFor;
    private float keyQuiet = 100.0F;

    // ------------------------------------------------------------------ for the game (any thread)

    /** The light. */
    public boolean on() {
        return this.on;
    }

    public int hears() {
        return this.hears;
    }

    /** From 0 (-60 dB) to 100. */
    public float level() {
        return this.level;
    }

    public String describe() {
        return String.format(Locale.ROOT, "level %.0f, evidence %.1f (last %.1f, held %.2f), voice %.2f s, quiet %.2f s", this.level, this.evidence, this.last, this.held, this.loud, Math.min(99.0F, this.quiet));
    }
}
