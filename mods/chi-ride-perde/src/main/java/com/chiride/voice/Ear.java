package com.chiride.voice;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;

/**
 * The network that tells one sound from another: YAMNet (Google, Apache 2.0), a small MobileNet that knows 521 kinds of
 * sound, singing, speech and laughter among them. Written here in plain Java, its weights rounded to one byte each.
 * It looks at 96 columns of {@link Mel} (just less than a second). Not for two threads at once.
 */
public final class Ear {
    public static final int COLUMNS = 96;
    public static final int KINDS = 521;

    private static final int CONV = 0;
    private static final int DEPTH = 1;
    private static final int POINT = 2;

    /** One layer; the normalisation is already inside the weights. */
    private record Layer(int type, int stride, int in, int out, float[] w, float[] bias) {
    }

    private final Layer[] layers;
    private final float[][] planes;
    private float[] meaning = new float[0];

    public Ear(InputStream file) throws IOException {
        try (DataInputStream in = new DataInputStream(new BufferedInputStream(file, 1 << 16))) {
            if (in.readInt() != 0x45415231) {
                throw new IOException("not a network of this mod");
            }
            this.layers = new Layer[in.readInt()];
            boolean small = in.readByte() == 1;
            for (int i = 0; i < this.layers.length; i++) {
                int type = in.readByte();
                int stride = in.readByte();
                int[] shape = new int[in.readByte()];
                int total = 1;
                for (int k = 0; k < shape.length; k++) {
                    shape[k] = in.readInt();
                    total *= shape[k];
                }
                int out = shape[shape.length - 1];
                float[] bias = floats(in, out);
                float[] w;
                if (small) {
                    float[] scale = floats(in, out);
                    byte[] b = in.readNBytes(total);
                    w = new float[total];
                    for (int k = 0; k < total; k++) {
                        w[k] = b[k] * scale[k % out];
                    }
                } else {
                    w = floats(in, total);
                }
                this.layers[i] = new Layer(type, stride, type == DEPTH ? out : shape[shape.length - 2], out, w, bias);
            }
        }
        this.planes = new float[this.layers.length + 1][];
    }

    /** Another one with the same weights, for another thread. */
    public Ear(Ear other) {
        this.layers = other.layers;
        this.planes = new float[this.layers.length + 1][];
    }

    private static float[] floats(DataInputStream in, int n) throws IOException {
        float[] out = new float[n];
        ByteBuffer.wrap(in.readNBytes(n * 4)).asFloatBuffer().get(out);
        return out;
    }

    /** {@code picture} = {@link #COLUMNS} columns of {@link Mel#BANDS} bands; out come {@link #KINDS} scores from 0 to 1. */
    public float[] listen(float[] picture) {
        int h = COLUMNS;
        int w = Mel.BANDS;
        float[] in = picture;
        for (int i = 0; i < this.layers.length - 1; i++) {
            Layer l = this.layers[i];
            int oh = (h + l.stride - 1) / l.stride;
            int ow = (w + l.stride - 1) / l.stride;
            float[] out = this.planes[i];
            if (out == null) {
                out = this.planes[i] = new float[oh * ow * l.out];
            }
            switch (l.type) {
                case CONV, DEPTH -> window(l, in, h, w, out, oh, ow);
                default -> point(l, in, h * w, out);
            }
            in = out;
            h = oh;
            w = ow;
        }
        Layer last = this.layers[this.layers.length - 1];
        float[] mean = new float[last.in];
        for (int p = 0; p < h * w; p++) {
            for (int c = 0; c < last.in; c++) {
                mean[c] += in[p * last.in + c];
            }
        }
        float[] out = last.bias.clone();
        for (int c = 0; c < last.in; c++) {
            mean[c] /= h * w;
            if (mean[c] != 0.0F) {
                add(out, 0, last.w, c * last.out, last.out, mean[c]);
            }
        }
        this.meaning = mean;
        for (int k = 0; k < out.length; k++) {
            out[k] = (float) (1.0 / (1.0 + Math.exp(-out[k])));
        }
        return out;
    }

    /** What the network made of the last sound, before giving it a name: 1024 numbers, from which other questions can be answered. */
    public float[] meaning() {
        return this.meaning;
    }

    /** out[at..] += a * w[from..], the only loop that matters. */
    private static void add(float[] out, int at, float[] w, int from, int n, float a) {
        for (int k = 0; k < n; k++) {
            out[at + k] += a * w[from + k];
        }
    }

    private static void positive(float[] out, int at, int n) {
        for (int k = 0; k < n; k++) {
            out[at + k] = Math.max(0.0F, out[at + k]);
        }
    }

    /** 3 x 3: the first layer (one plane in, many out) and those that look at each plane on its own. */
    private static void window(Layer l, float[] in, int h, int w, float[] out, int oh, int ow) {
        int n = l.out;
        int padH = Math.max((oh - 1) * l.stride + 3 - h, 0) / 2;
        int padW = Math.max((ow - 1) * l.stride + 3 - w, 0) / 2;
        for (int y = 0; y < oh; y++) {
            for (int x = 0; x < ow; x++) {
                int at = (y * ow + x) * n;
                System.arraycopy(l.bias, 0, out, at, n);
                for (int ky = 0; ky < 3; ky++) {
                    int sy = y * l.stride + ky - padH;
                    if (sy < 0 || sy >= h) {
                        continue;
                    }
                    for (int kx = 0; kx < 3; kx++) {
                        int sx = x * l.stride + kx - padW;
                        if (sx < 0 || sx >= w) {
                            continue;
                        }
                        int from = (ky * 3 + kx) * n;
                        if (l.type == CONV) {
                            add(out, at, l.w, from, n, in[sy * w + sx]);
                        } else {
                            each(out, at, l.w, from, in, (sy * w + sx) * n, n);
                        }
                    }
                }
                positive(out, at, n);
            }
        }
    }

    private static void each(float[] out, int at, float[] w, int from, float[] in, int src, int n) {
        for (int k = 0; k < n; k++) {
            out[at + k] += w[from + k] * in[src + k];
        }
    }

    /** 1 x 1: mixes the planes of each point (four at a time: the memory is the slow part). */
    private static void point(Layer l, float[] in, int points, float[] out) {
        int n = l.out;
        int[] used = new int[l.in];
        for (int p = 0; p < points; p++) {
            int at = p * n;
            System.arraycopy(l.bias, 0, out, at, n);
            int src = p * l.in;
            int many = 0;
            for (int c = 0; c < l.in; c++) {
                if (in[src + c] != 0.0F) {
                    used[many++] = c;
                }
            }
            int i = 0;
            for (; i + 3 < many; i += 4) {
                four(out, at, l.w, used[i] * n, used[i + 1] * n, used[i + 2] * n, used[i + 3] * n, n,
                        in[src + used[i]], in[src + used[i + 1]], in[src + used[i + 2]], in[src + used[i + 3]]);
            }
            for (; i < many; i++) {
                add(out, at, l.w, used[i] * n, n, in[src + used[i]]);
            }
            positive(out, at, n);
        }
    }

    private static void four(float[] out, int at, float[] w, int f0, int f1, int f2, int f3, int n, float a0, float a1, float a2, float a3) {
        for (int k = 0; k < n; k++) {
            out[at + k] += a0 * w[f0 + k] + a1 * w[f1 + k] + a2 * w[f2 + k] + a3 * w[f3 + k];
        }
    }
}
