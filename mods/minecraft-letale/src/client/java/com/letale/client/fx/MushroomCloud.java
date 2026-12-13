package com.letale.client.fx;

import com.letale.client.particle.LetaleParticle;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * One mushroom cloud. The puffs of the fireball, the cap and the stem belong to the cloud, which moves
 * them itself every tick: the cap climbs and spreads as one body and rolls over itself like a smoke
 * ring (up the middle, out over the top, down the outside), glowing orange underneath while it is hot;
 * the stem streams up from the ground into it. (Puffs left where they were made drew the path of the
 * cap instead of the cap: a cone of smoke, in the first version.)
 * Sizes in blocks for a blast of radius 7; everything scales with the radius.
 */
final class MushroomCloud {
    /** Height of the cap: RISE blocks, reached with the time constant RISE_TIME (ticks), then a slow creep. */
    static final double RISE = 30.0, RISE_TIME = 36.0, RISE_CREEP = 0.01;
    /** Size of the cap: from CAP_START to CAP_START + CAP_GROW, time constant CAP_TIME, then a slow creep. */
    static final double CAP_START = 3.6, CAP_GROW = 8.0, CAP_TIME = 50.0, CAP_CREEP = 0.005;
    /** The cap is a ring of smoke: radius MAJOR × size, thickness MINOR × size, flattened to SQUASH once it has cooled. */
    static final double MAJOR = 0.6, MINOR = 0.4, SQUASH = 0.62;
    static final int CAP_PUFFS = 200, DOME_PUFFS = 50, STEM_PER_TICK = 2;
    /** Ticks: the stem is fed from STEM_FROM to STEM_TO and fades from STEM_FADE; the cap fades from FADE and is gone at END. */
    static final int STEM_FROM = 4, STEM_TO = 260, STEM_FADE = 420, FADE = 440, END = 560;

    private static final class Puff {
        LetaleParticle p;
        boolean dome;
        double u, v, rho, size, phase, r, k, speed, b;
    }

    private final Vec3 at;
    private final float radius;
    /** Scale: 1 for a blast of radius 7. */
    private final double s;
    private final long start;
    private final RandomSource random;
    private final double windX, windZ;
    private final List<Puff> cap = new ArrayList<>();
    private final List<Puff> stem = new ArrayList<>();

    MushroomCloud(Vec3 at, float radius, long start, RandomSource random) {
        this.at = at;
        this.radius = radius;
        this.s = radius / 7.0;
        this.start = start;
        this.random = random;
        double a = random.nextDouble() * Mth.TWO_PI;
        this.windX = Math.cos(a);
        this.windZ = Math.sin(a);
    }

    private double height(double t) {
        return this.s * (RISE * (1.0 - Math.exp(-t / RISE_TIME)) + RISE_CREEP * t);
    }

    private double size(double t) {
        return this.s * (CAP_START + CAP_GROW * (1.0 - Math.exp(-t / CAP_TIME)) + CAP_CREEP * t);
    }

    /** The fireball is round; the cap flattens as it cools. */
    private static double squash(double t) {
        return SQUASH + (1.0 - SQUASH) * Math.exp(-t / 30.0);
    }

    /** How far the smoke ring has rolled (radians): fast at first, slowing down. */
    private static double roll(double t) {
        return 0.03 * 250.0 * (1.0 - Math.exp(-t / 250.0));
    }

    /** How incandescent the cloud still is (1 at the blast). */
    private static double heat(double t) {
        return Math.exp(-t / 70.0);
    }

    /** How far the wind has pushed the cap. */
    private double drift(double t) {
        return t < 200 ? 0.0 : 0.015 * (t - 200) * this.s;
    }

    private static @Nullable LetaleParticle puff(ClientLevel level, Vec3 at, double xd, double yd, double zd) {
        SpriteSet sprites = Nukes.mushroom;
        if (sprites == null) {
            return null;
        }
        LetaleParticle p = new LetaleParticle(LetaleParticle.Kind.MUSHROOM, level, at.x, at.y, at.z, xd, yd, zd, sprites);
        Minecraft.getInstance().particleEngine.add(p);
        return p;
    }

    private void makeCap(ClientLevel level) {
        RandomSource r = this.random;
        for (int i = 0; i < CAP_PUFFS + DOME_PUFFS; i++) {
            LetaleParticle p = puff(level, this.at, 0, 0, 0);
            if (p == null) {
                return;
            }
            Puff f = new Puff();
            f.p = p.managed();
            f.dome = i >= CAP_PUFFS;
            f.u = r.nextDouble() * Mth.TWO_PI;
            f.v = r.nextDouble() * Mth.TWO_PI;
            f.rho = 0.45 + 0.55 * Math.sqrt(r.nextDouble());
            f.r = Math.sqrt(r.nextDouble());
            f.size = f.dome ? 0.2 + r.nextDouble() * 0.1 : 0.2 + r.nextDouble() * 0.12;
            f.phase = r.nextDouble() * Mth.TWO_PI;
            this.cap.add(f);
        }
    }

    private void feedStem(ClientLevel level) {
        RandomSource r = this.random;
        for (int i = 0; i < STEM_PER_TICK; i++) {
            LetaleParticle p = puff(level, this.at, 0, 0, 0);
            if (p == null) {
                return;
            }
            Puff f = new Puff();
            f.p = p.managed();
            f.u = r.nextDouble() * Mth.TWO_PI;
            f.b = r.nextDouble();
            f.speed = 0.8 + 0.4 * r.nextDouble();
            f.size = 0.8 + 0.4 * r.nextDouble();
            this.stem.add(f);
        }
    }

    /** One tick; false once the cloud is gone. */
    boolean tick(ClientLevel level, long now) {
        double t = now - this.start;
        if (t < 0 || t > END) {
            this.remove();
            return false;
        }
        if (this.cap.isEmpty()) {
            this.makeCap(level);
        }
        double h = this.height(t);
        double w = this.size(t);
        double sq = squash(t);
        double rolled = roll(t);
        double heat = heat(t);
        double drift = this.drift(t);
        float fade = t < FADE ? 1.0F : 1.0F - (float) ((t - FADE) / (END - FADE));
        float fadeIn = (float) Math.min(1.0, t / 6.0);
        float hotColour = (float) Math.min(1.0, t / 25.0);
        // glowing: white-yellow at first, then orange
        float glowR = 1.0F, glowG = Mth.lerp(hotColour, 0.93F, 0.5F), glowB = Mth.lerp(hotColour, 0.72F, 0.15F);

        // the cap: a smoke ring with a dome on top
        for (Puff f : this.cap) {
            double rr;
            double y;
            double sv;
            if (f.dome) {
                rr = f.r * MAJOR * w;
                y = h + MINOR * w * sq * (0.55 + 0.55 * (1.0 - f.r * f.r));
                sv = 1.0;
            } else {
                double v = f.v - rolled;
                rr = MAJOR * w + f.rho * MINOR * w * Math.cos(v);
                y = h + f.rho * MINOR * w * sq * Math.sin(v);
                sv = Math.sin(v);
            }
            rr += 0.06 * w * Math.sin(t * 0.05 + f.phase);
            double x = this.at.x + rr * Math.cos(f.u) + drift * this.windX;
            double z = this.at.z + rr * Math.sin(f.u) + drift * this.windZ;
            float under = (float) Math.max(0.0, -sv);
            float top = (float) (0.5 + 0.5 * sv);
            float r = Mth.lerp(top, 0.5F, 0.84F);
            float g = Mth.lerp(top, 0.44F, 0.8F);
            float b = Mth.lerp(top, 0.4F, 0.76F);
            float glow = (float) Mth.clamp(heat * 1.3 * (0.4 + 0.6 * under) + 0.5 * under * Math.exp(-t / 160.0), 0.0, 1.0);
            float grow = t < FADE ? 1.0F : 1.0F + 0.5F * (float) ((t - FADE) / (END - FADE));
            f.p.place(x, this.at.y + y, z, (float) (w * f.size) * grow, fadeIn * fade * 0.92F,
                    Mth.lerp(glow, r, glowR), Mth.lerp(glow, g, glowG), Mth.lerp(glow, b, glowB), glow > 0.3F);
        }

        // the stem: dust sucked up from the ground into the cap, wider at the foot
        if (t >= STEM_FROM && t <= STEM_TO) {
            this.feedStem(level);
        }
        double top = h - MINOR * w * sq * 0.35;
        double climb = 0.012 + 0.03 * Math.exp(-t / 40.0);
        float stemFade = t < STEM_FADE ? 1.0F : Math.max(0.0F, 1.0F - (float) ((t - STEM_FADE) / 100.0));
        for (Iterator<Puff> it = this.stem.iterator(); it.hasNext(); ) {
            Puff f = it.next();
            f.k += f.speed * climb;
            if (f.k >= 1.0 || !f.p.isAlive()) {
                f.p.remove();
                it.remove();
                continue;
            }
            double y = 0.4 + f.k * (top - 0.4);
            double rs = w * 0.15 * (0.35 + 0.65 * f.b) + w * 0.25 * f.b * Math.exp(-y / (2.5 * this.s));
            double lean = drift * Math.min(1.0, y / Math.max(1.0, h));
            double x = this.at.x + rs * Math.cos(f.u) + lean * this.windX;
            double z = this.at.z + rs * Math.sin(f.u) + lean * this.windZ;
            float k = (float) Math.min(1.0, y / Math.max(1.0, h));
            float glow = (float) (heat * 0.8 * k);
            float alpha = (float) Math.min(1.0, (1.0 - f.k) * 8.0) * (float) Math.min(1.0, f.k * 25.0) * stemFade * 0.9F;
            f.p.place(x, this.at.y + y, z, (float) (w * 0.14 * f.size), alpha,
                    Mth.lerp(glow, Mth.lerp(k, 0.62F, 0.74F), 1.0F), Mth.lerp(glow, Mth.lerp(k, 0.56F, 0.7F), 0.6F),
                    Mth.lerp(glow, Mth.lerp(k, 0.5F, 0.66F), 0.25F), glow > 0.35F);
        }

        // the white ring of condensation round the stem, for a moment
        RandomSource rnd = this.random;
        if (t > 12 && t < 40) {
            double ring = w * (0.5 + (t - 12) * 0.035);
            double y = h * 0.5;
            for (int i = 0; i < 10; i++) {
                double a = rnd.nextDouble() * Mth.TWO_PI;
                Vec3 p = this.at.add(Math.cos(a) * ring, y + rnd.nextGaussian() * 0.3, Math.sin(a) * ring);
                LetaleParticle puff = near(p, w * 0.08) ? null : puff(level, p, Math.cos(a) * 0.05, 0.0, Math.sin(a) * 0.05);
                if (puff != null) {
                    puff.shape((float) (w * (0.07 + rnd.nextDouble() * 0.04)), 1.006F, 40 + rnd.nextInt(30)).hot(0, 0.95F, 0.95F, 0.97F);
                    puff.toR = 0.92F;
                    puff.toG = 0.92F;
                    puff.toB = 0.94F;
                }
            }
        }
        // the surge of dust that runs out along the ground
        if (t < 6) {
            for (int i = 0; i < 25; i++) {
                double a = rnd.nextDouble() * Mth.TWO_PI;
                double ring = this.radius * (0.3 + 0.3 * rnd.nextDouble());
                Vec3 p = this.at.add(Math.cos(a) * ring, 0.3 + rnd.nextDouble() * 1.2, Math.sin(a) * ring);
                double speed = 0.55 + 0.3 * rnd.nextDouble();
                float size = this.radius * (0.14F + rnd.nextFloat() * 0.06F);
                LetaleParticle puff = near(p, size) ? null : puff(level, p, Math.cos(a) * speed, 0.01, Math.sin(a) * speed);
                if (puff != null) {
                    puff.shape(size, 1.006F, 70 + rnd.nextInt(50)).hot(0, 0.74F, 0.68F, 0.6F);
                    puff.toR = 0.62F;
                    puff.toG = 0.57F;
                    puff.toB = 0.5F;
                }
            }
        }
        return true;
    }

    /** A puff made right on the camera would be a wall of colour. */
    private static boolean near(Vec3 at, double size) {
        return Minecraft.getInstance().gameRenderer.mainCamera().position().distanceToSqr(at) < size * size * 1.6;
    }

    void remove() {
        for (Puff f : this.cap) {
            f.p.remove();
        }
        for (Puff f : this.stem) {
            f.p.remove();
        }
        this.cap.clear();
        this.stem.clear();
    }
}
