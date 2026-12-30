package com.chiride.voice;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;

/**
 * The weights of a small network over time: from what {@link Ear} makes of each tenth of a second (1024 numbers) of the last
 * two seconds to "he is laughing". They were found on free recordings of thousands of people (chiride/CREDITI.txt). A few
 * of these networks are asked and the middle is taken. What one voice needs between two looks is in {@link Memory}.
 */
public final class Smile {
    /** Steps of the past that the first and the second layer look at (the second at every other one). */
    private static final int REACH = 5;

    private record Net(float[] w1, float[] b1, float[] k1, float[] c1, float[] k2, float[] c2, float[] o, float[] o2, float b) {
    }

    private final int in;
    private final int hidden;
    private final int planes;
    private final Net[] nets;

    public Smile(InputStream file) throws IOException {
        DataInputStream d = new DataInputStream(file);
        if (d.readInt() != 0x52495331) {
            throw new IOException("not the weights of this mod");
        }
        this.nets = new Net[d.readInt()];
        this.in = d.readInt();
        this.hidden = d.readInt();
        this.planes = d.readInt();
        for (int i = 0; i < this.nets.length; i++) {
            this.nets[i] = new Net(floats(d, this.in * this.hidden), floats(d, this.hidden), floats(d, REACH * (this.hidden + 2) * this.planes), floats(d, this.planes),
                    floats(d, REACH * this.planes * this.planes), floats(d, this.planes), floats(d, this.planes), floats(d, this.hidden), d.readFloat());
        }
    }

    private static float[] floats(DataInputStream d, int n) throws IOException {
        byte[] b = d.readNBytes(n * 4);
        if (b.length != n * 4) {
            throw new IOException("the weights are cut");
        }
        float[] out = new float[n];
        java.nio.ByteBuffer.wrap(b).asFloatBuffer().get(out);
        return out;
    }

    public Memory memory() {
        return new Memory();
    }

    /** The last steps of one voice. Not for two threads at once. */
    public final class Memory {
        private static final int RING = 16;
        /** For each network: the hidden numbers (and "there was a voice", and how much of it) and the first layer of the last steps. */
        private final float[][][] first = new float[Smile.this.nets.length][RING][Smile.this.hidden + 2];
        private final float[][][] second = new float[Smile.this.nets.length][RING][Smile.this.planes];
        private final float[] votes = new float[Smile.this.nets.length];
        private int step;

        /** Nothing was said before. */
        public void forget() {
            for (int n = 0; n < this.first.length; n++) {
                for (int i = 0; i < RING; i++) {
                    java.util.Arrays.fill(this.first[n][i], 0.0F);
                    java.util.Arrays.fill(this.second[n][i], 0.0F);
                }
            }
        }

        /** A tenth of a second without a voice. */
        public void silence() {
            this.next(null, 0.0F);
        }

        /**
         * A tenth of a second with a voice.
         *
         * @param meaning what the network made of the last second
         * @param length how much of that second was sound (0 to 1)
         * @return how much more likely a laugh than not (the logarithm of how many times)
         */
        public float voice(float[] meaning, float length) {
            this.next(meaning, length);
            java.util.Arrays.sort(this.votes);
            int n = this.votes.length;
            return n % 2 == 1 ? this.votes[n / 2] : (this.votes[n / 2 - 1] + this.votes[n / 2]) / 2.0F;
        }

        private void next(float @org.jspecify.annotations.Nullable [] meaning, float length) {
            int h = Smile.this.hidden;
            int c = Smile.this.planes;
            this.step = (this.step + 1) % RING;
            for (int n = 0; n < Smile.this.nets.length; n++) {
                Net w = Smile.this.nets[n];
                float[] a = this.first[n][this.step];
                java.util.Arrays.fill(a, 0.0F);
                if (meaning != null) {
                    System.arraycopy(w.b1, 0, a, 0, h);
                    for (int i = 0; i < meaning.length; i++) {
                        float x = Math.min(4.25F, meaning[i]);
                        if (x != 0.0F) {
                            int at = i * h;
                            for (int k = 0; k < h; k++) {
                                a[k] += x * w.w1[at + k];
                            }
                        }
                    }
                    for (int k = 0; k < h; k++) {
                        a[k] = Math.max(0.0F, a[k]);
                    }
                    a[h] = 1.0F;
                    a[h + 1] = length;
                }
                float[] b = this.second[n][this.step];
                layer(this.first[n], this.step, 1, w.k1, w.c1, h + 2, c, b);
                if (meaning != null) {
                    float[] out = new float[c];
                    layer(this.second[n], this.step, 2, w.k2, w.c2, c, c, out);
                    float s = w.b;
                    for (int k = 0; k < c; k++) {
                        s += out[k] * w.o[k];
                    }
                    for (int k = 0; k < h; k++) {
                        s += a[k] * w.o2[k];
                    }
                    this.votes[n] = s;
                }
            }
        }

        /** out = max(0, bias + the last steps, every {@code gap}, each with its weights). */
        private static void layer(float[][] ring, int now, int gap, float[] w, float[] bias, int from, int to, float[] out) {
            System.arraycopy(bias, 0, out, 0, to);
            for (int j = 0; j < REACH; j++) {
                float[] x = ring[Math.floorMod(now - j * gap, RING)];
                int block = j * from * to;
                for (int i = 0; i < from; i++) {
                    if (x[i] != 0.0F) {
                        int at = block + i * to;
                        for (int k = 0; k < to; k++) {
                            out[k] += x[i] * w[at + k];
                        }
                    }
                }
            }
            for (int k = 0; k < to; k++) {
                out[k] = Math.max(0.0F, out[k]);
            }
        }
    }
}
