package com.naufraghi.entity;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * The path the anaconda's head has followed: the body lies along it. Points are kept newest first, at
 * least {@link #STEP} apart, for {@code length} blocks; {@link #at} gives the point that far back along
 * the path. Server and client keep their own (the same moves give the same path).
 */
public final class BodyTrail {
    public static final double STEP = 0.12;
    private final double length;
    private Vec3[] pts = new Vec3[256];
    private int n;

    public BodyTrail(double length) {
        this.length = length;
    }

    public boolean empty() {
        return this.n == 0;
    }

    /** A straight body behind the head (when it appears, or after a teleport). */
    public void reset(Vec3 head, float yaw) {
        Vec3 back = Vec3.directionFromRotation(0.0F, yaw).scale(-1.0);
        this.n = 0;
        for (double s = 0.0; s <= this.length + 1.0; s += 0.25) {
            this.add(head.add(back.scale(s)));
        }
    }

    /**
     * Coiled up (it was lying in wait): a short neck straight behind the head, then the body winds
     * inwards, rising a little towards the middle, the tail in the centre. The head rests outside the
     * coils, where it can be seen (with the head inside, the thick coils hid it).
     */
    public void resetCoiled(Vec3 head, float yaw) {
        this.n = 0;
        Vec3 back = Vec3.directionFromRotation(0.0F, yaw).scale(-1.0);
        double neck = 1.3;
        double r0 = 2.05;
        double r1 = 0.5;
        Vec3 start = head.add(back.scale(neck));
        Vec3 c = start.add(new Vec3(back.z, 0, -back.x).scale(r0));
        double a = Math.atan2(start.z - c.z, start.x - c.x);
        // which way round: the spiral must go on in the neck's direction
        double turn = -Math.sin(a) * back.x + Math.cos(a) * back.z >= 0.0 ? 1.0 : -1.0;
        double coil = this.length + 1.0 - neck;
        for (double s = 0.0; s <= this.length + 1.0; s += 0.25) {
            if (s <= neck) {
                this.add(head.add(back.scale(s)));
                continue;
            }
            double u = (s - neck) / coil;
            double rr = r0 + (r1 - r0) * u;
            a += turn * 0.25 / rr;
            this.add(new Vec3(c.x + Math.cos(a) * rr, head.y + 0.3 * u * u, c.z + Math.sin(a) * rr));
        }
    }

    private void add(Vec3 p) {
        if (this.n == this.pts.length) {
            Vec3[] bigger = new Vec3[this.pts.length * 2];
            System.arraycopy(this.pts, 0, bigger, 0, this.n);
            this.pts = bigger;
        }
        this.pts[this.n++] = p;
    }

    /** The head is now at {@code head}: it becomes the newest point (or moves the newest one if it is still close). */
    public void push(Vec3 head, float yaw) {
        if (this.n == 0) {
            this.reset(head, yaw);
            return;
        }
        if (this.pts[0].distanceToSqr(head) > 16.0) {
            // teleported
            this.reset(head, yaw);
            return;
        }
        if (this.n > 1 && this.pts[1].distanceToSqr(head) < STEP * STEP) {
            this.pts[0] = head;
        } else {
            if (this.n == this.pts.length) {
                Vec3[] bigger = new Vec3[this.pts.length * 2];
                System.arraycopy(this.pts, 0, bigger, 0, this.n);
                this.pts = bigger;
            }
            System.arraycopy(this.pts, 0, this.pts, 1, this.n);
            this.pts[0] = head;
            this.n++;
        }
        // forget what is past the tail
        double s = 0.0;
        for (int i = 1; i < this.n; i++) {
            s += this.pts[i].distanceTo(this.pts[i - 1]);
            if (s > this.length + 1.0) {
                this.n = i + 1;
                break;
            }
        }
    }

    /**
     * The point {@code s} blocks back along the body, starting from {@code head} (where the head is drawn
     * now, between the last two ticks) and then along the stored path from its second point.
     */
    public Vec3 at(Vec3 head, double s) {
        if (this.n == 0) {
            return head;
        }
        Vec3 prev = head;
        int start = this.n > 1 ? 1 : 0;
        double left = s;
        for (int i = start; i < this.n; i++) {
            Vec3 p = this.pts[i];
            double d = p.distanceTo(prev);
            if (d >= left && d > 1.0E-6) {
                return prev.lerp(p, left / d);
            }
            left -= d;
            prev = p;
        }
        // past the end of the stored path: keep going straight
        Vec3 dir = this.n > 1 ? this.pts[this.n - 1].subtract(this.pts[this.n - 2]) : new Vec3(0, 0, 1);
        if (dir.lengthSqr() < 1.0E-8) {
            dir = new Vec3(0, 0, 1);
        }
        return prev.add(dir.normalize().scale(left));
    }

    /** Unit direction of the body at {@code s}, pointing towards the head. */
    public Vec3 dir(Vec3 head, double s) {
        Vec3 a = this.at(head, Math.max(0.0, s - 0.2));
        Vec3 b = this.at(head, s + 0.2);
        Vec3 d = a.subtract(b);
        double l = d.length();
        return l < 1.0E-6 ? new Vec3(0, 0, 1) : d.scale(1.0 / l);
    }

    /**
     * The coils loosen: every point moves a little ({@code k}) towards a gentle S-curve behind the head,
     * on the head's level. Server and client do the same with the same numbers.
     */
    public void relax(Vec3 head, float yaw, double k) {
        if (this.n < 2) {
            return;
        }
        Vec3 back = Vec3.directionFromRotation(0.0F, yaw).scale(-1.0);
        Vec3 side = new Vec3(-back.z, 0, back.x);
        double s = 0.0;
        Vec3 prev = this.pts[0];
        for (int i = 1; i < this.n; i++) {
            s += this.pts[i].distanceTo(prev);
            prev = this.pts[i];
            Vec3 target = head.add(back.scale(s * 0.9)).add(side.scale(0.9 * Math.sin(s * 0.7)));
            Vec3 p = this.pts[i];
            this.pts[i] = new Vec3(p.x + (target.x - p.x) * k, p.y + (head.y - p.y) * k, p.z + (target.z - p.z) * k);
        }
    }

    /** Radius of the body at {@code s} (blocks), thick in the middle, a thin tail. */
    public static double radius(double s, double length) {
        double f = Mth.clamp(s / length, 0.0, 1.0);
        double r;
        if (f < 0.35) {
            r = 5.0 + 2.2 * Math.sin(f / 0.35 * Math.PI / 2.0);
        } else if (f < 0.62) {
            r = 7.2;
        } else {
            double k = (f - 0.62) / 0.38;
            r = 7.2 - 5.8 * k * k * (0.4 + 0.6 * k) - 0.6 * k;
        }
        return Math.max(1.0, r) / 16.0;
    }
}
