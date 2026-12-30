package com.canta.voice;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;

/**
 * What the network heard, weighed: a song, or anything else (talk, laughs, shouts, coughs, keyboards). The weights were
 * found on free recordings (their authors are in canta/CREDITI.txt), once for each length of the sound.
 */
public final class Taste {
    private final int[] columns;
    private final float[][] weights;
    private final float[] bias;

    public Taste(InputStream in) throws IOException {
        DataInputStream d = new DataInputStream(in);
        int n = d.readInt();
        int size = d.readInt();
        this.columns = new int[n];
        this.weights = new float[n][size];
        this.bias = new float[n];
        for (int i = 0; i < n; i++) {
            this.columns[i] = d.readInt();
            this.bias[i] = d.readFloat();
            for (int k = 0; k < size; k++) {
                this.weights[i][k] = d.readFloat();
            }
        }
    }

    /** How much more likely a song than not (the logarithm of how many times), for a sound of so many columns. */
    public float song(float[] meaning, int length) {
        int i = 0;
        while (i + 1 < this.columns.length && this.columns[i + 1] <= length) {
            i++;
        }
        float a = this.with(i, meaning);
        if (i + 1 >= this.columns.length || length <= this.columns[i]) {
            return a;
        }
        float k = (length - this.columns[i]) / (float) (this.columns[i + 1] - this.columns[i]);
        return a + (this.with(i + 1, meaning) - a) * k;
    }

    private float with(int i, float[] meaning) {
        float s = this.bias[i];
        float[] w = this.weights[i];
        for (int k = 0; k < w.length; k++) {
            s += w[k] * meaning[k];
        }
        return s;
    }
}
