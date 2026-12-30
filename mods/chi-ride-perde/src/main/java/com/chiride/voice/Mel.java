package com.chiride.voice;

/** Sound at 16 kHz into the picture the network looks at: 64 bands of the voice, one column every 10 ms. */
public final class Mel {
    public static final int RATE = 16000;
    public static final int HOP = 160;
    public static final int WINDOW = 400;
    public static final int BANDS = 64;
    private static final int FFT = 512;
    private static final int BINS = FFT / 2 + 1;
    private static final float[] HANN = new float[WINDOW];
    private static final float[] COS = new float[FFT / 2];
    private static final float[] SIN = new float[FFT / 2];
    /** For each band its first bin, and the weights from there on. */
    private static final int[] FROM = new int[BANDS];
    private static final float[][] WEIGHTS = new float[BANDS][];

    static {
        for (int i = 0; i < WINDOW; i++) {
            HANN[i] = (float) (0.5 - 0.5 * Math.cos(2.0 * Math.PI * i / WINDOW));
        }
        for (int i = 0; i < FFT / 2; i++) {
            COS[i] = (float) Math.cos(2.0 * Math.PI * i / FFT);
            SIN[i] = (float) Math.sin(2.0 * Math.PI * i / FFT);
        }
        double low = mel(125.0);
        double high = mel(7500.0);
        for (int b = 0; b < BANDS; b++) {
            double left = low + (high - low) * b / (BANDS + 1);
            double mid = low + (high - low) * (b + 1) / (BANDS + 1);
            double right = low + (high - low) * (b + 2) / (BANDS + 1);
            int first = -1;
            float[] all = new float[BINS];
            int last = 0;
            for (int k = 1; k < BINS; k++) {
                double m = mel(k * (double) RATE / FFT);
                double w = Math.max(0.0, Math.min((m - left) / (mid - left), (right - m) / (right - mid)));
                if (w > 0.0) {
                    first = first < 0 ? k : first;
                    last = k;
                    all[k] = (float) w;
                }
            }
            FROM[b] = Math.max(first, 0);
            WEIGHTS[b] = first < 0 ? new float[0] : java.util.Arrays.copyOfRange(all, first, last + 1);
        }
    }

    private final float[] re = new float[FFT];
    private final float[] im = new float[FFT];
    private final float[] magnitude = new float[BINS];

    private static double mel(double hz) {
        return 1127.0 * Math.log(1.0 + hz / 700.0);
    }

    private static final float SILENCE = (float) Math.log(0.001);

    /** The last {@code columns} columns of {@code energy} that end before {@code end}, made {@code gain} times as loud, as the network wants them: at the end of the picture, silence before. */
    public static void picture(float[] energy, int end, int columns, float gain, float[] picture) {
        int empty = picture.length - columns * BANDS;
        java.util.Arrays.fill(picture, 0, empty, SILENCE);
        int from = end * BANDS - columns * BANDS;
        for (int i = 0; i < columns * BANDS; i++) {
            picture[empty + i] = (float) Math.log(energy[from + i] * gain + 0.001F);
        }
    }

    /** The column of the {@link #WINDOW} samples from {@code at} on, into {@code out} from {@code to} on. */
    public void column(float[] sound, int at, float[] out, int to) {
        for (int i = 0; i < FFT; i++) {
            int j = Integer.reverse(i) >>> 23;
            this.re[j] = i < WINDOW ? sound[at + i] * HANN[i] : 0.0F;
            this.im[j] = 0.0F;
        }
        for (int size = 2; size <= FFT; size <<= 1) {
            int half = size >> 1;
            int step = FFT / size;
            for (int start = 0; start < FFT; start += size) {
                for (int k = 0; k < half; k++) {
                    float c = COS[k * step];
                    float s = SIN[k * step];
                    int a = start + k;
                    int b = a + half;
                    float r = this.re[b] * c + this.im[b] * s;
                    float q = this.im[b] * c - this.re[b] * s;
                    this.re[b] = this.re[a] - r;
                    this.im[b] = this.im[a] - q;
                    this.re[a] += r;
                    this.im[a] += q;
                }
            }
        }
        for (int k = 0; k < BINS; k++) {
            this.magnitude[k] = (float) Math.sqrt(this.re[k] * this.re[k] + this.im[k] * this.im[k]);
        }
        for (int b = 0; b < BANDS; b++) {
            float sum = 0.0F;
            float[] w = WEIGHTS[b];
            for (int i = 0; i < w.length; i++) {
                sum += w[i] * this.magnitude[FROM[b] + i];
            }
            out[to + b] = sum;
        }
    }
}
