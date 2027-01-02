package com.ascensore.lift;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.Mth;

/**
 * What the lift is doing, the same on the server and on every client (sent at every change). Times are game times: what moves (the doors, the shaft
 * that runs by) is computed from them, so everybody sees and bumps into the same doors.
 *
 * @param phase    {@link Phase}
 * @param since    when this phase started
 * @param length   how long it lasts, if it is known (0 = until something happens)
 * @param floor    the number over the doors
 * @param floors   the floor they started from
 * @param theme    what the corridor looks like ({@link com.ascensore.world.Theme})
 * @param seed     of this corridor: blood, writing on the walls
 * @param doorFrom how open the doors were when they started moving (0..1, straight line)
 * @param doorOpen where they are going
 * @param doorAt   when they started moving
 * @param doorTime ticks for the whole way
 * @param dark     what is wrong with the lights ({@link #LIGHTS_ON}...)
 * @param saved    people in the lift
 * @param left     people left behind
 * @param attempt  1, 2, 3...
 * @param paused   somebody asked for a break: the lift goes on and on between two floors
 * @param held     something has its fingers between the doors and pulls them open
 */
public record LiftState(int phase, long since, int length, int floor, int floors, int theme, long seed, float doorFrom, boolean doorOpen, long doorAt, int doorTime, int dark,
                        int saved, int left, int attempt, boolean paused, boolean held) {
    public static final LiftState OFF = new LiftState(0, 0L, 0, 0, 50, 0, 0L, 0.0F, false, 0L, 34, 0, 0, 0, 1, false, false);

    public static final int LIGHTS_ON = 0;
    /** The lamp of the lift flickers. */
    public static final int FLICKER = 1;
    /** It is off. */
    public static final int OUT = 2;
    /** Everything is off: only the eyes can be seen. */
    public static final int BLACK = 3;

    public static final StreamCodec<ByteBuf, LiftState> CODEC = new StreamCodec<>() {
        @Override
        public LiftState decode(ByteBuf b) {
            return new LiftState(ByteBufCodecs.VAR_INT.decode(b), b.readLong(), ByteBufCodecs.VAR_INT.decode(b), ByteBufCodecs.VAR_INT.decode(b), ByteBufCodecs.VAR_INT.decode(b),
                    ByteBufCodecs.VAR_INT.decode(b), b.readLong(), b.readFloat(), b.readBoolean(), b.readLong(), ByteBufCodecs.VAR_INT.decode(b), ByteBufCodecs.VAR_INT.decode(b),
                    ByteBufCodecs.VAR_INT.decode(b), ByteBufCodecs.VAR_INT.decode(b), ByteBufCodecs.VAR_INT.decode(b), b.readBoolean(), b.readBoolean());
        }

        @Override
        public void encode(ByteBuf b, LiftState s) {
            ByteBufCodecs.VAR_INT.encode(b, s.phase);
            b.writeLong(s.since);
            ByteBufCodecs.VAR_INT.encode(b, s.length);
            ByteBufCodecs.VAR_INT.encode(b, s.floor);
            ByteBufCodecs.VAR_INT.encode(b, s.floors);
            ByteBufCodecs.VAR_INT.encode(b, s.theme);
            b.writeLong(s.seed);
            b.writeFloat(s.doorFrom);
            b.writeBoolean(s.doorOpen);
            b.writeLong(s.doorAt);
            ByteBufCodecs.VAR_INT.encode(b, s.doorTime);
            ByteBufCodecs.VAR_INT.encode(b, s.dark);
            ByteBufCodecs.VAR_INT.encode(b, s.saved);
            ByteBufCodecs.VAR_INT.encode(b, s.left);
            ByteBufCodecs.VAR_INT.encode(b, s.attempt);
            b.writeBoolean(s.paused);
            b.writeBoolean(s.held);
        }
    };

    public Phase what() {
        return Phase.of(this.phase);
    }

    public float age(long now, float partial) {
        return now - this.since + partial;
    }

    /** How open the doors are, as a straight line in time: 0 shut, 1 open. */
    public float line(long now, float partial) {
        float t = (now - this.doorAt + partial) / Math.max(1, this.doorTime);
        return Mth.clamp(this.doorOpen ? this.doorFrom + Math.max(0.0F, t) : this.doorFrom - Math.max(0.0F, t), 0.0F, 1.0F);
    }

    /** From the straight line to what is seen: the doors start and stop gently. */
    public static float ease(float k) {
        return 0.45F * k + 0.55F * k * k * (3.0F - 2.0F * k);
    }

    /** Half of the free space between the two halves of the door, in blocks: 0 = shut. */
    public double gap(long now, float partial) {
        return ease(this.line(now, partial)) * (Layout.PANEL - Layout.EDGE);
    }

    public boolean shut(long now) {
        return !this.doorOpen && this.line(now, 0.0F) <= 0.0F;
    }

    /** Ticks from the lever to doors narrower than {@code width} blocks, starting from wide open. */
    public static double ticksTo(double width, int doorTime) {
        double want = width / 2.0 / (Layout.PANEL - Layout.EDGE);
        double lo = 0.0;
        double hi = 1.0;
        for (int i = 0; i < 24; i++) {
            double m = (lo + hi) / 2.0;
            if (ease((float) m) > want) {
                hi = m;
            } else {
                lo = m;
            }
        }
        return (1.0 - lo) * doorTime;
    }
}
