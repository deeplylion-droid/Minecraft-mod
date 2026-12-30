package com.chiride.voice;

/** The last seconds that somebody said, at 48 kHz, for the referee: only when the microphone was open, silences cut short. */
final class Tape {
    static final int RATE = 48000;
    private static final int SECONDS = 12;

    private final short[] ring = new short[RATE * SECONDS];
    private long written;
    private long last;

    synchronized void add(short[] samples) {
        long now = System.nanoTime();
        if (this.written > 0 && now - this.last > 150_000_000L) {
            // he stopped for a while: a breath of silence
            int gap = (int) Math.min(RATE / 4, (now - this.last) / 1_000_000L * 48L);
            for (int i = 0; i < gap; i++) {
                this.ring[(int) ((this.written + i) % this.ring.length)] = 0;
            }
            this.written += gap;
        }
        this.last = now;
        for (int i = 0; i < samples.length; i++) {
            this.ring[(int) ((this.written + i) % this.ring.length)] = samples[i];
        }
        this.written += samples.length;
    }

    /** The last so many seconds, as loud as they can be without breaking, with soft ends. */
    synchronized short[] last(float seconds) {
        int n = (int) Math.min(Math.min(this.written, this.ring.length), (long) (seconds * RATE));
        short[] out = new short[n];
        int most = 1;
        for (int i = 0; i < n; i++) {
            short v = this.ring[(int) ((this.written - n + i) % this.ring.length)];
            out[i] = v;
            most = Math.max(most, Math.abs(v));
        }
        float gain = Math.min(6.0F, 26000.0F / most);
        int soft = Math.min(n / 4, RATE / 40);
        for (int i = 0; i < n; i++) {
            float k = Math.min(1.0F, Math.min(i, n - 1 - i) / (float) Math.max(1, soft));
            out[i] = (short) Math.round(out[i] * gain * k);
        }
        return out;
    }

    synchronized void clear() {
        this.written = 0;
    }
}
