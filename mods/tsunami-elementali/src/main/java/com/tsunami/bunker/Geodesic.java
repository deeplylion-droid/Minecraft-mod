package com.tsunami.bunker;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The lines of a geodesic dome: an icosahedron with every face cut into four triangles (frequency 2),
 * blown up onto the sphere, with one vertex at the top. Pure numbers.
 */
public final class Geodesic {
    private Geodesic() {
    }

    private static final List<double[]> EDGES = build();

    /** Is the direction (a unit vector) within {@code tolerance} radians of one of the dome's lines? */
    public static boolean nearEdge(double x, double y, double z, double tolerance) {
        for (double[] e : EDGES) {
            if (distance(x, y, z, e) < tolerance) {
                return true;
            }
        }
        return false;
    }

    private static double distance(double px, double py, double pz, double[] e) {
        // e = a (0..2), b (3..5), n = a x b normalised (6..8)
        double side = px * e[6] + py * e[7] + pz * e[8];
        // between a and b: p is on the inner side of the planes through n and a, and through n and b
        double[] na = cross(e[6], e[7], e[8], e[0], e[1], e[2]);
        double[] bn = cross(e[3], e[4], e[5], e[6], e[7], e[8]);
        double s1 = px * na[0] + py * na[1] + pz * na[2];
        double s2 = px * bn[0] + py * bn[1] + pz * bn[2];
        if (s1 >= 0 && s2 >= 0) {
            return Math.asin(Math.min(1.0, Math.abs(side)));
        }
        double da = Math.acos(clamp(px * e[0] + py * e[1] + pz * e[2]));
        double db = Math.acos(clamp(px * e[3] + py * e[4] + pz * e[5]));
        return Math.min(da, db);
    }

    private static double clamp(double v) {
        return Math.max(-1.0, Math.min(1.0, v));
    }

    private static double[] cross(double ax, double ay, double az, double bx, double by, double bz) {
        return new double[] {ay * bz - az * by, az * bx - ax * bz, ax * by - ay * bx};
    }

    private static double[] norm(double[] v) {
        double l = Math.sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2]);
        return new double[] {v[0] / l, v[1] / l, v[2] / l};
    }

    private static List<double[]> build() {
        double p = (1.0 + Math.sqrt(5.0)) / 2.0;
        double[][] v = {
                {-1, p, 0}, {1, p, 0}, {-1, -p, 0}, {1, -p, 0}, {0, -1, p}, {0, 1, p}, {0, -1, -p}, {0, 1, -p},
                {p, 0, -1}, {p, 0, 1}, {-p, 0, -1}, {-p, 0, 1}
        };
        int[][] faces = {
                {0, 11, 5}, {0, 5, 1}, {0, 1, 7}, {0, 7, 10}, {0, 10, 11}, {1, 5, 9}, {5, 11, 4}, {11, 10, 2}, {10, 7, 6}, {7, 1, 8},
                {3, 9, 4}, {3, 4, 2}, {3, 2, 6}, {3, 6, 8}, {3, 8, 9}, {4, 9, 5}, {2, 4, 11}, {6, 2, 10}, {8, 6, 7}, {9, 8, 1}
        };
        // turn vertex 5 to the top
        double[] top = norm(v[5]);
        double[][] rot = rotationTo(top, new double[] {0, 1, 0});
        double[][] w = new double[v.length][];
        for (int i = 0; i < v.length; i++) {
            w[i] = mul(rot, norm(v[i]));
        }
        int n = 2;
        Set<String> seen = new HashSet<>();
        List<double[]> edges = new ArrayList<>();
        for (int[] f : faces) {
            double[] a = w[f[0]];
            double[] b = w[f[1]];
            double[] c = w[f[2]];
            double[][][] grid = new double[n + 1][][];
            for (int i = 0; i <= n; i++) {
                grid[i] = new double[n + 1 - i][];
                for (int j = 0; j <= n - i; j++) {
                    int k = n - i - j;
                    double[] q = {(a[0] * i + b[0] * j + c[0] * k) / n, (a[1] * i + b[1] * j + c[1] * k) / n, (a[2] * i + b[2] * j + c[2] * k) / n};
                    grid[i][j] = norm(q);
                }
            }
            for (int i = 0; i <= n; i++) {
                for (int j = 0; j <= n - i; j++) {
                    if (i + 1 <= n && j <= n - i - 1) {
                        add(edges, seen, grid[i][j], grid[i + 1][j]);
                    }
                    if (j + 1 <= n - i) {
                        add(edges, seen, grid[i][j], grid[i][j + 1]);
                    }
                    if (i + 1 <= n && j - 1 >= 0) {
                        add(edges, seen, grid[i][j], grid[i + 1][j - 1]);
                    }
                }
            }
        }
        return edges;
    }

    private static void add(List<double[]> edges, Set<String> seen, double[] a, double[] b) {
        String ka = key(a);
        String kb = key(b);
        String k = ka.compareTo(kb) < 0 ? ka + "|" + kb : kb + "|" + ka;
        if (!seen.add(k)) {
            return;
        }
        double[] nn = norm(cross(a[0], a[1], a[2], b[0], b[1], b[2]));
        edges.add(new double[] {a[0], a[1], a[2], b[0], b[1], b[2], nn[0], nn[1], nn[2]});
    }

    private static String key(double[] a) {
        return Math.round(a[0] * 1000) + "," + Math.round(a[1] * 1000) + "," + Math.round(a[2] * 1000);
    }

    private static double[] mul(double[][] m, double[] v) {
        return new double[] {m[0][0] * v[0] + m[0][1] * v[1] + m[0][2] * v[2], m[1][0] * v[0] + m[1][1] * v[1] + m[1][2] * v[2],
                m[2][0] * v[0] + m[2][1] * v[1] + m[2][2] * v[2]};
    }

    /** The rotation matrix that turns the unit vector a onto the unit vector b (Rodrigues). */
    private static double[][] rotationTo(double[] a, double[] b) {
        double[] k = cross(a[0], a[1], a[2], b[0], b[1], b[2]);
        double s = Math.sqrt(k[0] * k[0] + k[1] * k[1] + k[2] * k[2]);
        double c = a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
        if (s < 1e-9) {
            return new double[][] {{1, 0, 0}, {0, 1, 0}, {0, 0, 1}};
        }
        k = new double[] {k[0] / s, k[1] / s, k[2] / s};
        double t = 1 - c;
        return new double[][] {
                {c + k[0] * k[0] * t, k[0] * k[1] * t - k[2] * s, k[0] * k[2] * t + k[1] * s},
                {k[1] * k[0] * t + k[2] * s, c + k[1] * k[1] * t, k[1] * k[2] * t - k[0] * s},
                {k[2] * k[0] * t - k[1] * s, k[2] * k[1] * t + k[0] * s, c + k[2] * k[2] * t}
        };
    }
}
