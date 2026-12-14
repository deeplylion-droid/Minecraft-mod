package com.tsunami.game;

import net.minecraft.util.Mth;

/**
 * The geometry of a tsunami, the same on the server (who gets hit, what breaks) and on the clients (what
 * is drawn). Pure numbers: no world access.
 *
 * <p>Frame: {@code s} = distance along the wave's direction from where it starts (in front of the titan),
 * {@code l} = distance across it (to the right of the direction). The front is a nearly straight line
 * across, a little bowed back at the ends. The wave's profile is given in units of its height H, as
 * offsets {@code u} from the front line (u > 0 ahead): the face leans back as it rises, the crest curls
 * forward over it, the back slope comes down to the flood level and the flood stands flat behind.
 */
public final class WaveMath {
    private WaveMath() {
    }

    /** The flood covers a circle this wide around the bunker (rendering and effects). */
    public static final float ZONE = 240.0F;
    /** Half the width of the wave across its direction. */
    public static final float HALF_WIDTH = 320.0F;
    /** Over the last blocks at each end the wave gets lower. */
    public static final float TAPER = 70.0F;
    /** The ends of the front lag behind by BOW * l^2. */
    public static final float BOW = 0.00012F;
    /** How far from the bunker the titan stands. */
    public static final float TITAN_DISTANCE = 150.0F;
    /** Ticks a breach takes to fill the dome. */
    public static final int BREACH_FILL = 120;
    /** The back slope reaches the flood level this far behind the front (times H). */
    public static final float BACK = 1.2F;

    /** The face and the curl, bottom to lip, as (u, y) in units of H: the client builds the mesh from it. */
    public static final float[][] FACE = {
            {0.04F, -1.2F}, {0.02F, -0.05F}, {0.0F, 0.03F}, {-0.08F, 0.22F}, {-0.17F, 0.45F}, {-0.22F, 0.65F},
            {-0.22F, 0.81F}, {-0.17F, 0.93F}, {-0.08F, 1.0F}, {0.03F, 0.985F}, {0.12F, 0.92F}, {0.165F, 0.82F},
            {0.14F, 0.76F}, {0.08F, 0.74F}
    };
    /** Index in {@link #FACE} of the crest's top (the back slope starts there). */
    public static final int CREST = 8;
    /** The back slope from the crest to the flood (u, y); the last y is replaced by the flood level. */
    public static final float[][] BACK_SLOPE = {
            {-0.08F, 1.0F}, {-0.3F, 0.93F}, {-0.6F, 0.78F}, {-0.9F, -1.0F}, {-1.2F, -1.0F}
    };

    // ------------------------------------------------------------------ frame

    public static double along(WaveState s, double x, double z) {
        return (x - s.ox()) * s.dx() + (z - s.oz()) * s.dz();
    }

    public static double across(WaveState s, double x, double z) {
        return -(x - s.ox()) * s.dz() + (z - s.oz()) * s.dx();
    }

    /** Where the middle of the front is at time t (ticks), as distance from the start; -inf before. */
    public static float front(WaveState s, float t) {
        if (s.waveStart() == 0L || t < s.waveStart()) {
            return Float.NEGATIVE_INFINITY;
        }
        return (t - s.waveStart()) * s.speed();
    }

    /** The front at lateral position l (the ends lag). */
    public static float frontAt(WaveState s, float l, float t) {
        return front(s, t) - BOW * l * l;
    }

    /** 0..1: how tall the wave is at lateral position l (it gets lower at the ends). */
    public static float envelope(float l) {
        float a = Math.abs(l);
        if (a >= HALF_WIDTH) {
            return 0.0F;
        }
        float k = Mth.clamp((HALF_WIDTH - a) / TAPER, 0.0F, 1.0F);
        return k * k * (3.0F - 2.0F * k);
    }

    /** Crest height above the base at lateral position l, time t: uneven and moving. */
    public static float crest(WaveState s, float l, float t) {
        float wobble = 1.0F + 0.06F * Mth.sin(l / 23.0F + t * 0.05F) + 0.04F * Mth.sin(l / 9.7F - t * 0.08F);
        return s.height() * envelope(l) * wobble;
    }

    // ------------------------------------------------------------------ the flood

    /** Absolute y of the flood surface at time t; NaN if there is no flood. */
    public static float level(WaveState s, float t) {
        if (s.waveStart() == 0L || t < s.waveStart()) {
            return Float.NaN;
        }
        if (s.recedeStart() != 0L && t >= s.recedeStart()) {
            float k = Mth.clamp((t - s.recedeStart()) / Math.max(1.0F, s.recedeTicks()), 0.0F, 1.0F);
            if (k >= 1.0F) {
                return Float.NaN;
            }
            float e = k * k * (3.0F - 2.0F * k);
            return Mth.lerp(e, s.floodTop(), s.base() - 4.0F);
        }
        return s.floodTop();
    }

    /** Horizontal distance from the bunker's centre. */
    public static double fromBunker(WaveState s, double x, double z) {
        double ddx = x - (s.cx() + 0.5);
        double ddz = z - (s.cz() + 0.5);
        return Math.sqrt(ddx * ddx + ddz * ddz);
    }

    public static boolean inZone(WaveState s, double x, double z) {
        return s.hasBunker() && fromBunker(s, x, z) <= ZONE;
    }

    /** Height of the wave body's top at offset u (units of H) behind the front, as a fraction of H; NaN ahead of it. */
    public static float topProfile(float u, float floodFraction) {
        if (u > 0.0F) {
            return Float.NaN;
        }
        if (u >= -0.08F) {
            return 1.0F;
        }
        if (u <= -BACK) {
            return floodFraction;
        }
        float[][] p = BACK_SLOPE;
        for (int i = 0; i + 1 < p.length; i++) {
            if (u <= p[i][0] && u >= p[i + 1][0]) {
                float y0 = p[i][1] < 0.0F ? floodFraction : p[i][1];
                float y1 = p[i + 1][1] < 0.0F ? floodFraction : p[i + 1][1];
                float k = (u - p[i][0]) / (p[i + 1][0] - p[i][0]);
                return Mth.lerp(k, y0, y1);
            }
        }
        return floodFraction;
    }

    /**
     * Absolute y of the element's surface over the column (x, z) at time t, or NaN if the column is dry
     * (ahead of the wave, outside the zone or after the flood went away).
     */
    public static float surfaceAt(WaveState s, double x, double z, float t) {
        float lv = level(s, t);
        if (Float.isNaN(lv) || !inZone(s, x, z)) {
            return Float.NaN;
        }
        float l = (float) across(s, x, z);
        if (Math.abs(l) >= HALF_WIDTH) {
            return Float.NaN;
        }
        float h = crest(s, l, t);
        if (h < 1.0F) {
            return Float.NaN;
        }
        float u = (float) ((along(s, x, z) - frontAt(s, l, t)) / h);
        if (u > 0.0F) {
            return Float.NaN;
        }
        if (s.recedeStart() != 0L && t >= s.recedeStart()) {
            return lv;
        }
        float flood = (s.floodTop() - s.base()) / h;
        float top = topProfile(u, flood);
        return Math.max(s.base() + top * h, u <= -BACK ? lv : Float.NEGATIVE_INFINITY);
    }

    /** -1..0: how deep inside the front band (the part that hits and sweeps) the column is; NaN outside it. */
    public static float frontBand(WaveState s, double x, double z, float t) {
        if (s.waveStart() == 0L || t < s.waveStart() || !inZone(s, x, z)) {
            return Float.NaN;
        }
        float l = (float) across(s, x, z);
        float h = crest(s, l, t);
        if (h < 1.0F) {
            return Float.NaN;
        }
        float u = (float) ((along(s, x, z) - frontAt(s, l, t)) / h);
        return u <= 0.05F && u >= -0.35F ? u : Float.NaN;
    }

    // ------------------------------------------------------------------ the bunker

    public static boolean insideDome(WaveState s, double x, double y, double z) {
        if (!s.hasBunker() || y < s.base() - 0.2) {
            return false;
        }
        double ddx = x - (s.cx() + 0.5);
        double ddy = y - s.base();
        double ddz = z - (s.cz() + 0.5);
        double r = s.domeR() - 0.55;
        return ddx * ddx + ddy * ddy + ddz * ddz < r * r;
    }

    /** Under the platform, in the floors of the bunker: always dry. */
    public static boolean underBunker(WaveState s, double x, double y, double z) {
        return s.hasBunker() && y < s.base() - 0.5 && fromBunker(s, x, z) < s.domeR() + 6.0;
    }

    /** Absolute y the element reached inside a broken dome at time t (NaN if the dome is whole). */
    public static float innerLevel(WaveState s, float t) {
        if (s.breachStart() == 0L || t < s.breachStart()) {
            return Float.NaN;
        }
        float lv = level(s, t);
        if (Float.isNaN(lv)) {
            return Float.NaN;
        }
        float k = Mth.clamp((t - s.breachStart()) / BREACH_FILL, 0.0F, 1.0F);
        float fill = s.base() - 0.5F + k * (s.domeR() + 1.5F);
        return Math.min(fill, lv);
    }

    /**
     * Is the point under the element? {@code ground} is the column's surface height (the flood does not reach
     * deep caves: under more than 6 blocks of ground it is dry).
     */
    public static boolean submerged(WaveState s, double x, double y, double z, float t, double ground) {
        if (underBunker(s, x, y, z)) {
            return false;
        }
        if (insideDome(s, x, y, z)) {
            float in = innerLevel(s, t);
            return !Float.isNaN(in) && y < in;
        }
        float top = surfaceAt(s, x, z, t);
        return !Float.isNaN(top) && y < top && y > ground - 6.0;
    }
}
