package com.chiride.voice;

/** From 48 kHz to 16 kHz: a filter that takes away what is above 7.5 kHz, then one sample in three. */
final class Down {
    private static final int TAPS = 63;
    private static final float[] FILTER = new float[TAPS];

    static {
        double sum = 0.0;
        double cut = 7400.0 / 48000.0;
        for (int i = 0; i < TAPS; i++) {
            double t = i - (TAPS - 1) / 2.0;
            double s = t == 0.0 ? 2.0 * cut : Math.sin(2.0 * Math.PI * cut * t) / (Math.PI * t);
            double w = 0.42 - 0.5 * Math.cos(2.0 * Math.PI * i / (TAPS - 1)) + 0.08 * Math.cos(4.0 * Math.PI * i / (TAPS - 1));
            FILTER[i] = (float) (s * w);
            sum += s * w;
        }
        for (int i = 0; i < TAPS; i++) {
            FILTER[i] /= (float) sum;
        }
    }

    private float[] line = new float[TAPS - 1];

    void forget() {
        this.line = new float[TAPS - 1];
    }

    /** {@code n} samples (a multiple of three) from {@code at} on, as {@code n / 3} numbers from -1 to 1. */
    float[] sample(short[] in, int at, int n) {
        float[] all = new float[TAPS - 1 + n];
        System.arraycopy(this.line, 0, all, 0, TAPS - 1);
        for (int i = 0; i < n; i++) {
            all[TAPS - 1 + i] = in[at + i] / 32768.0F;
        }
        System.arraycopy(all, n, this.line, 0, TAPS - 1);
        float[] out = new float[n / 3];
        for (int i = 0; i < out.length; i++) {
            float s = 0.0F;
            int from = 3 * i + 2;
            for (int k = 0; k < TAPS; k++) {
                s += FILTER[k] * all[from + k];
            }
            out[i] = s;
        }
        return out;
    }
}
