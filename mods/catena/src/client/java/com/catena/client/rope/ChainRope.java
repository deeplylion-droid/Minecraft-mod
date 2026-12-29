package com.catena.client.rope;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * One chain between two wrists: a string of points with weight that falls, swings, lies on the ground and drapes over
 * the edges, in world space, at 60 steps a second whatever the frame rate. The two ends are always exactly where the
 * wrists are drawn in this frame.
 */
public final class ChainRope {
    private static final double STEP = 1.0 / 3.0;
    private static final double DT = 1.0 / 60.0;
    private static final double GRAVITY = 24.0;
    private static final double DAMPING = 0.985;
    private static final int ITERATIONS = 16;
    private static final int MAX_STEPS = 6;
    /** Blocks of loose chain between two players close together (the rest is gathered in the hand). */
    private static final double SLACK = 2.3;

    public final int nodes;
    /** Length of this chain when it is not stretched. */
    public final double length;
    final double[] x, y, z, px, py, pz, floor;
    /** This frame, with the ends in place (world). */
    public final double[] rx, ry, rz;
    private double[] cum;

    private double ax, ay, az, bx, by, bz;
    private double rest;
    /** 0 = hangs as it likes, 1 = pulled straight. */
    private double taut;
    private double time;
    private long floorTick = Long.MIN_VALUE;
    private boolean ready;
    public long lastSeen;
    /** How fast the part on the ground is sliding (for the sound), and how much of it lies there. */
    public double sliding;
    public double lying;
    private final BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();

    public ChainRope(double length) {
        this.length = length;
        this.nodes = Math.max(9, Math.min(64, (int) Math.round(length / 0.24) + 1));
        int n = this.nodes;
        this.x = new double[n];
        this.y = new double[n];
        this.z = new double[n];
        this.px = new double[n];
        this.py = new double[n];
        this.pz = new double[n];
        this.floor = new double[n];
        this.rx = new double[n];
        this.ry = new double[n];
        this.rz = new double[n];
        this.cum = new double[n];
        this.rest = length;
    }

    private static double sq(double v) {
        return v * v;
    }

    /** Moves the chain to this frame: {@code now} in ticks, the ends in the world. */
    public void update(BlockGetter level, double now, long gameTime, double ax, double ay, double az, double bx, double by, double bz) {
        this.lastSeen = gameTime;
        double dist = Math.sqrt(sq(bx - ax) + sq(by - ay) + sq(bz - az));
        double jumpA = this.ready ? sq(ax - this.ax) + sq(ay - this.ay) + sq(az - this.az) : 0.0;
        double jumpB = this.ready ? sq(bx - this.bx) + sq(by - this.by) + sq(bz - this.bz) : 0.0;
        if (!this.ready || now < this.time || now - this.time > 40.0 || jumpA > 9.0 || jumpB > 9.0) {
            this.lay(level, now, gameTime, ax, ay, az, bx, by, bz, dist);
        } else {
            if (gameTime != this.floorTick) {
                this.floorTick = gameTime;
                this.floors(level);
            }
            int steps = (int) Math.floor((now - this.time) / STEP);
            if (steps > MAX_STEPS) {
                this.time = now - MAX_STEPS * STEP;
                steps = MAX_STEPS;
            }
            if (steps > 0) {
                double fax = this.ax, fay = this.ay, faz = this.az, fbx = this.bx, fby = this.by, fbz = this.bz;
                for (int k = 1; k <= steps; k++) {
                    double t = (double) k / steps;
                    this.ends(fax + (ax - fax) * t, fay + (ay - fay) * t, faz + (az - faz) * t, fbx + (bx - fbx) * t, fby + (by - fby) * t, fbz + (bz - fbz) * t);
                    double target = Math.max(Math.min(this.length, dist + SLACK), dist * 1.002);
                    // gathered slowly, let out at once
                    this.rest = target > this.rest ? target : this.rest + (target - this.rest) * 0.06;
                    this.step();
                }
                this.time += steps * STEP;
                this.ax = ax;
                this.ay = ay;
                this.az = az;
                this.bx = bx;
                this.by = by;
                this.bz = bz;
            }
        }
        // between two steps, and with the ends exactly on the wrists
        double f = Math.max(0.0, Math.min(1.0, (now - this.time) / STEP));
        int last = this.nodes - 1;
        for (int i = 0; i <= last; i++) {
            this.rx[i] = this.px[i] + (this.x[i] - this.px[i]) * f;
            this.ry[i] = this.py[i] + (this.y[i] - this.py[i]) * f;
            this.rz[i] = this.pz[i] + (this.z[i] - this.pz[i]) * f;
        }
        double oax = ax - this.rx[0], oay = ay - this.ry[0], oaz = az - this.rz[0];
        double obx = bx - this.rx[last], oby = by - this.ry[last], obz = bz - this.rz[last];
        for (int i = 0; i <= last; i++) {
            double t = (double) i / last;
            double wa = sq(1.0 - t);
            double wb = sq(t);
            this.rx[i] += oax * wa + obx * wb;
            this.ry[i] += oay * wa + oby * wb;
            this.rz[i] += oaz * wa + obz * wb;
        }
    }

    private void ends(double ax, double ay, double az, double bx, double by, double bz) {
        int last = this.nodes - 1;
        this.x[0] = ax;
        this.y[0] = ay;
        this.z[0] = az;
        this.x[last] = bx;
        this.y[last] = by;
        this.z[last] = bz;
    }

    /** A fresh chain: a curve between the two ends, then a moment to settle. */
    private void lay(BlockGetter level, double now, long gameTime, double ax, double ay, double az, double bx, double by, double bz, double dist) {
        int last = this.nodes - 1;
        this.rest = Math.max(Math.min(this.length, dist + SLACK), dist * 1.002);
        double sag = Math.sqrt(Math.max(0.0, sq(this.rest) - sq(dist))) * 0.42;
        for (int i = 0; i <= last; i++) {
            double t = (double) i / last;
            this.x[i] = this.px[i] = ax + (bx - ax) * t;
            this.y[i] = this.py[i] = ay + (by - ay) * t - sag * 4.0 * t * (1.0 - t);
            this.z[i] = this.pz[i] = az + (bz - az) * t;
        }
        this.floors(level);
        this.floorTick = gameTime;
        this.ax = ax;
        this.ay = ay;
        this.az = az;
        this.bx = bx;
        this.by = by;
        this.bz = bz;
        for (int k = 0; k < 24; k++) {
            this.step();
        }
        this.time = now;
        this.ready = true;
    }

    private void floors(BlockGetter level) {
        for (int i = 1; i < this.nodes - 1; i++) {
            this.floor[i] = this.floorAt(level, this.x[i], this.y[i], this.z[i]);
        }
    }

    private void step() {
        int last = this.nodes - 1;
        double seg = this.rest / last;
        double g = GRAVITY * DT * DT;
        double slide = 0.0;
        int down = 0;
        for (int i = 1; i < last; i++) {
            double nx = this.x[i] + (this.x[i] - this.px[i]) * DAMPING;
            double ny = this.y[i] + (this.y[i] - this.py[i]) * DAMPING - g;
            double nz = this.z[i] + (this.z[i] - this.pz[i]) * DAMPING;
            this.px[i] = this.x[i];
            this.py[i] = this.y[i];
            this.pz[i] = this.z[i];
            this.x[i] = nx;
            this.y[i] = ny;
            this.z[i] = nz;
        }
        this.px[0] = this.x[0];
        this.py[0] = this.y[0];
        this.pz[0] = this.z[0];
        this.px[last] = this.x[last];
        this.py[last] = this.y[last];
        this.pz[last] = this.z[last];
        for (int it = 0; it < ITERATIONS; it++) {
            boolean forward = (it & 1) == 0;
            for (int k = 0; k < last; k++) {
                int i = forward ? k : last - 1 - k;
                this.keep(i, i + 1, seg, last);
            }
            for (int i = 1; i < last; i++) {
                double f = this.floor[i];
                if (this.y[i] < f) {
                    this.y[i] = f;
                }
            }
        }
        for (int i = 1; i < last; i++) {
            if (this.y[i] <= this.floor[i] + 0.004) {
                // on the ground: friction
                double vx = this.x[i] - this.px[i];
                double vz = this.z[i] - this.pz[i];
                slide += Math.sqrt(vx * vx + vz * vz);
                down++;
                this.px[i] = this.x[i] - vx * 0.55;
                this.pz[i] = this.z[i] - vz * 0.55;
                this.py[i] = this.y[i];
            }
        }
        this.straighten(last, down > 0);
        this.lying = (double) down / Math.max(1, last - 1);
        double speed = down == 0 ? 0.0 : slide / down * 60.0;
        this.sliding += (speed - this.sliding) * 0.15;
    }

    /** Pulled tight between two free ends it is almost a straight line (the solver alone leaves it too long). */
    private void straighten(int last, boolean lies) {
        double dx = this.x[last] - this.x[0];
        double dy = this.y[last] - this.y[0];
        double dz = this.z[last] - this.z[0];
        double d = Math.sqrt(dx * dx + dy * dy + dz * dz);
        double want = lies ? 0.0 : Math.max(0.0, Math.min(1.0, (d / this.length - 0.9) / 0.1));
        this.taut += (want - this.taut) * (want < this.taut ? 0.3 : 0.12);
        if (this.taut < 0.01) {
            return;
        }
        double sag = 0.035 * d * (1.6 - this.taut);
        double k = 0.45 * this.taut * this.taut;
        for (int i = 1; i < last; i++) {
            double t = (double) i / last;
            double tx = this.x[0] + dx * t;
            double ty = this.y[0] + dy * t - sag * 4.0 * t * (1.0 - t);
            double tz = this.z[0] + dz * t;
            if (ty < this.floor[i]) {
                continue;
            }
            this.x[i] += (tx - this.x[i]) * k;
            this.y[i] += (ty - this.y[i]) * k;
            this.z[i] += (tz - this.z[i]) * k;
        }
    }

    private void keep(int i, int j, double seg, int last) {
        double dx = this.x[j] - this.x[i];
        double dy = this.y[j] - this.y[i];
        double dz = this.z[j] - this.z[i];
        double d = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (d < 1.0E-6 || d <= seg) {
            // a chain does not push
            return;
        }
        double k = (d - seg) / d;
        double wi = i == 0 ? 0.0 : j == last ? 1.0 : 0.5;
        double wj = j == last ? 0.0 : i == 0 ? 1.0 : 0.5;
        this.x[i] += dx * k * wi;
        this.y[i] += dy * k * wi;
        this.z[i] += dz * k * wi;
        this.x[j] -= dx * k * wj;
        this.y[j] -= dy * k * wj;
        this.z[j] -= dz * k * wj;
    }

    /** A blow on the chain (a yank): a wave that starts from one end. */
    public void kick(boolean fromA, double vx, double vy, double vz) {
        int last = this.nodes - 1;
        for (int i = 1; i < last; i++) {
            double t = (double) (fromA ? i : last - i) / last;
            double w = Math.exp(-sq((t - 0.18) / 0.16));
            this.px[i] -= vx * w * DT;
            this.py[i] -= vy * w * DT;
            this.pz[i] -= vz * w * DT;
        }
    }

    /** The height the chain lies at in this column: the top of the ground just under it, or of what it is inside of. */
    private double floorAt(BlockGetter level, double x, double y, double z) {
        int bx = (int) Math.floor(x);
        int bz = (int) Math.floor(z);
        int top = (int) Math.floor(y + 0.35);
        double fx = x - bx;
        double fz = z - bz;
        for (int by = top; by >= top - 3; by--) {
            this.cursor.set(bx, by, bz);
            BlockState state = level.getBlockState(this.cursor);
            if (state.isAir()) {
                continue;
            }
            VoxelShape shape = state.getCollisionShape(level, this.cursor);
            if (shape.isEmpty()) {
                continue;
            }
            double h = shape.max(Direction.Axis.Y, fx, fz);
            if (h <= 0.0 || Double.isInfinite(h)) {
                continue;
            }
            double at = by + h;
            if (by == top && at > y + 0.6) {
                // inside a wall: up only if its top is near (the edge of a step), else let it be
                BlockState above = level.getBlockState(this.cursor.set(bx, by + 1, bz));
                if (!above.isAir() && !above.getCollisionShape(level, this.cursor).isEmpty()) {
                    return -1.0E9;
                }
            }
            return at + 0.05;
        }
        return -1.0E9;
    }

    /** Total length of the curve of this frame; {@link #at} reads it. */
    public double measure() {
        this.cum[0] = 0.0;
        for (int i = 1; i < this.nodes; i++) {
            this.cum[i] = this.cum[i - 1] + Math.sqrt(sq(this.rx[i] - this.rx[i - 1]) + sq(this.ry[i] - this.ry[i - 1]) + sq(this.rz[i] - this.rz[i - 1]));
        }
        return this.cum[this.nodes - 1];
    }

    /** The point {@code s} blocks along the curve, into {@code out} (x, y, z). */
    public void at(double s, double[] out) {
        int last = this.nodes - 1;
        int i = 1;
        while (i < last && this.cum[i] < s) {
            i++;
        }
        double from = this.cum[i - 1];
        double len = this.cum[i] - from;
        double t = len < 1.0E-9 ? 0.0 : Math.max(0.0, Math.min(1.0, (s - from) / len));
        // smooth between the points (Catmull-Rom), so the links do not turn all at once
        int i0 = Math.max(0, i - 2);
        int i3 = Math.min(last, i + 1);
        out[0] = spline(this.rx[i0], this.rx[i - 1], this.rx[i], this.rx[i3], t);
        out[1] = spline(this.ry[i0], this.ry[i - 1], this.ry[i], this.ry[i3], t);
        out[2] = spline(this.rz[i0], this.rz[i - 1], this.rz[i], this.rz[i3], t);
    }

    private static double spline(double a, double b, double c, double d, double t) {
        return b + 0.5 * t * (c - a + t * (2.0 * a - 5.0 * b + 4.0 * c - d + t * (3.0 * (b - c) + d - a)));
    }
}
