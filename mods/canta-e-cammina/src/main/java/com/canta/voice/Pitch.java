package com.canta.voice;

/** The note of a voice: how high it is and how clean (McLeod's method: how well the sound matches itself a little later). */
public final class Pitch {
    private static final int WINDOW = 512;
    /** From about 1100 Hz down to 75 Hz. */
    private static final int SHORTEST = 14;
    private static final int LONGEST = 213;
    /** Samples at 16 kHz needed for one look. */
    public static final int SAMPLES = WINDOW + LONGEST + 1;

    private final float[] match = new float[LONGEST + 2];
    /** Semitones above 55 Hz of the last look (it means something only when {@link #clean} is high). */
    public float note;
    /** 0 = noise or silence, 1 = a perfectly steady note. */
    public float clean;

    /** Looks at the {@link #SAMPLES} samples from {@code at} on. */
    public void look(float[] s, int at) {
        float energy = 0.0F;
        for (int i = 0; i < WINDOW; i++) {
            energy += s[at + i] * s[at + i];
        }
        float later = energy;
        float best = 0.0F;
        for (int lag = 1; lag <= LONGEST; lag++) {
            float in = s[at + WINDOW + lag - 1];
            float out = s[at + lag - 1];
            later += in * in - out * out;
            if (lag < SHORTEST - 1) {
                continue;
            }
            float sum = 0.0F;
            for (int i = 0; i < WINDOW; i++) {
                sum += s[at + i] * s[at + i + lag];
            }
            float m = 2.0F * sum / (energy + later + 1.0E-6F);
            this.match[lag] = m;
        }
        // the peaks between one crossing of zero and the next: the first that is nearly as good as the best
        int lag = SHORTEST;
        while (lag < LONGEST && this.match[lag] > 0.0F) {
            lag++;
        }
        int from = lag;
        for (int l = from; l < LONGEST; l++) {
            if (this.match[l] > best && this.match[l] >= this.match[l - 1] && this.match[l] >= this.match[l + 1]) {
                best = this.match[l];
            }
        }
        this.clean = 0.0F;
        if (best <= 0.0F) {
            return;
        }
        for (int l = from; l < LONGEST; l++) {
            float m = this.match[l];
            if (m >= 0.88F * best && m >= this.match[l - 1] && m >= this.match[l + 1]) {
                float a = this.match[l - 1];
                float b = this.match[l + 1];
                float bend = a - 2.0F * m + b;
                float shift = bend == 0.0F ? 0.0F : 0.5F * (a - b) / bend;
                float exact = l + Math.max(-0.5F, Math.min(0.5F, shift));
                this.note = (float) (12.0 * Math.log(Mel.RATE / exact / 55.0) / Math.log(2.0));
                this.clean = Math.min(1.0F, m);
                return;
            }
        }
    }
}
