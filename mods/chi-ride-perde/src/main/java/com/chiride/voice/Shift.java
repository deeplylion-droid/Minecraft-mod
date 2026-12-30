package com.chiride.voice;

/**
 * Helium and ogres: a voice made higher or lower as it goes by. Two hands read the last moments of the voice at another
 * speed, one half a turn behind the other, and each is faded out when it has to jump.
 */
public final class Shift {
    private static final int SIZE = 4096;

    private final float[] ring = new float[SIZE];
    private final float window;
    private final float speed;
    private int at;
    private float phase;

    /** @param speed 1.6 = helium, 0.7 = an ogre */
    public Shift(float speed) {
        this.speed = speed;
        // about 34 ms for the high voices, 48 for the low ones (they need longer waves)
        this.window = speed > 1.0F ? 1632.0F : 2304.0F;
    }

    public short[] change(short[] in) {
        short[] out = new short[in.length];
        for (int i = 0; i < in.length; i++) {
            this.ring[this.at] = in[i];
            this.phase += (1.0F - this.speed) / this.window;
            this.phase -= (float) Math.floor(this.phase);
            float other = this.phase < 0.5F ? this.phase + 0.5F : this.phase - 0.5F;
            float a = (float) Math.sin(Math.PI * this.phase);
            float b = (float) Math.sin(Math.PI * other);
            float v = this.read(this.phase * this.window) * a * a + this.read(other * this.window) * b * b;
            out[i] = (short) Math.max(-32767.0F, Math.min(32767.0F, v));
            this.at = (this.at + 1) % SIZE;
        }
        return out;
    }

    private float read(float back) {
        int i = (int) back;
        float f = back - i;
        float x = this.ring[Math.floorMod(this.at - i, SIZE)];
        float y = this.ring[Math.floorMod(this.at - i - 1, SIZE)];
        return x + (y - x) * f;
    }

    /** A whole recording at once, with its length changed too (as when a tape runs faster): for the parrot. */
    public static short[] tape(short[] in, float speed) {
        short[] out = new short[(int) (in.length / speed)];
        for (int i = 0; i < out.length; i++) {
            float p = i * speed;
            int k = (int) p;
            float f = p - k;
            out[i] = (short) (in[Math.min(in.length - 1, k)] * (1.0F - f) + in[Math.min(in.length - 1, k + 1)] * f);
        }
        return out;
    }
}
