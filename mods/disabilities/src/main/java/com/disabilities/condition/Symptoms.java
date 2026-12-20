package com.disabilities.condition;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.VarInt;
import net.minecraft.network.VarLong;

/**
 * What the conditions added in 1.2.0 are doing to a player, known by every client (they draw it):
 * the plaster casts of the glass bones (game time each comes off, 0 = not broken), fainted from low
 * blood sugar, the blood sugar itself (mg/dL), sleepwalking, the migraine aura and headache, panic
 * (0-100) and a panic attack, how sick the motion makes you (0-100) and a vomit in progress. Not
 * saved: a new session starts healthy. The levels only change in steps, so this is not sent every
 * tick.
 */
public record Symptoms(long armR, long armL, long legR, long legL, long faintUntil, int sugar, long walkUntil, long auraUntil,
                       long headacheUntil, int panic, long panicUntil, int queasy, long vomitUntil) {
    /** Blood sugar of somebody healthy, in mg/dL. */
    public static final int NORMAL_SUGAR = 110;
    public static final Symptoms NONE = new Symptoms(0, 0, 0, 0, 0, NORMAL_SUGAR, 0, 0, 0, 0, 0, 0, 0);

    /** Limbs, in the order of the cast fields. */
    public static final int ARM_R = 0;
    public static final int ARM_L = 1;
    public static final int LEG_R = 2;
    public static final int LEG_L = 3;

    public static final StreamCodec<ByteBuf, Symptoms> STREAM_CODEC = StreamCodec.of(Symptoms::write, Symptoms::read);

    private static void write(ByteBuf buf, Symptoms s) {
        VarLong.write(buf, s.armR);
        VarLong.write(buf, s.armL);
        VarLong.write(buf, s.legR);
        VarLong.write(buf, s.legL);
        VarLong.write(buf, s.faintUntil);
        VarInt.write(buf, s.sugar);
        VarLong.write(buf, s.walkUntil);
        VarLong.write(buf, s.auraUntil);
        VarLong.write(buf, s.headacheUntil);
        VarInt.write(buf, s.panic);
        VarLong.write(buf, s.panicUntil);
        VarInt.write(buf, s.queasy);
        VarLong.write(buf, s.vomitUntil);
    }

    private static Symptoms read(ByteBuf buf) {
        return new Symptoms(VarLong.read(buf), VarLong.read(buf), VarLong.read(buf), VarLong.read(buf), VarLong.read(buf), VarInt.read(buf),
                VarLong.read(buf), VarLong.read(buf), VarLong.read(buf), VarInt.read(buf), VarLong.read(buf), VarInt.read(buf), VarLong.read(buf));
    }

    /** When the cast of this limb comes off (0 = not broken). */
    public long cast(int limb) {
        return switch (limb) {
            case ARM_R -> this.armR;
            case ARM_L -> this.armL;
            case LEG_R -> this.legR;
            default -> this.legL;
        };
    }

    public boolean broken(int limb, long now) {
        return now < this.cast(limb);
    }

    /** How many legs are in plaster. */
    public int brokenLegs(long now) {
        return (this.broken(LEG_R, now) ? 1 : 0) + (this.broken(LEG_L, now) ? 1 : 0);
    }

    public int brokenArms(long now) {
        return (this.broken(ARM_R, now) ? 1 : 0) + (this.broken(ARM_L, now) ? 1 : 0);
    }

    public boolean fainted(long now) {
        return now < this.faintUntil;
    }

    public boolean sleepwalking(long now) {
        return now < this.walkUntil;
    }

    public boolean aura(long now) {
        return now < this.auraUntil;
    }

    public boolean headache(long now) {
        return now < this.headacheUntil;
    }

    public boolean panicAttack(long now) {
        return now < this.panicUntil;
    }

    public boolean vomiting(long now) {
        return now < this.vomitUntil;
    }

    public Symptoms withCast(int limb, long until) {
        return new Symptoms(limb == ARM_R ? until : this.armR, limb == ARM_L ? until : this.armL, limb == LEG_R ? until : this.legR,
                limb == LEG_L ? until : this.legL, this.faintUntil, this.sugar, this.walkUntil, this.auraUntil, this.headacheUntil, this.panic,
                this.panicUntil, this.queasy, this.vomitUntil);
    }

    public Symptoms withFaint(long until) {
        return new Symptoms(this.armR, this.armL, this.legR, this.legL, until, this.sugar, this.walkUntil, this.auraUntil, this.headacheUntil,
                this.panic, this.panicUntil, this.queasy, this.vomitUntil);
    }

    public Symptoms withSugar(int sugar) {
        return new Symptoms(this.armR, this.armL, this.legR, this.legL, this.faintUntil, sugar, this.walkUntil, this.auraUntil, this.headacheUntil,
                this.panic, this.panicUntil, this.queasy, this.vomitUntil);
    }

    public Symptoms withWalk(long until) {
        return new Symptoms(this.armR, this.armL, this.legR, this.legL, this.faintUntil, this.sugar, until, this.auraUntil, this.headacheUntil,
                this.panic, this.panicUntil, this.queasy, this.vomitUntil);
    }

    public Symptoms withAura(long until) {
        return new Symptoms(this.armR, this.armL, this.legR, this.legL, this.faintUntil, this.sugar, this.walkUntil, until, this.headacheUntil,
                this.panic, this.panicUntil, this.queasy, this.vomitUntil);
    }

    public Symptoms withHeadache(long until) {
        return new Symptoms(this.armR, this.armL, this.legR, this.legL, this.faintUntil, this.sugar, this.walkUntil, this.auraUntil, until,
                this.panic, this.panicUntil, this.queasy, this.vomitUntil);
    }

    public Symptoms withPanic(int panic, long until) {
        return new Symptoms(this.armR, this.armL, this.legR, this.legL, this.faintUntil, this.sugar, this.walkUntil, this.auraUntil,
                this.headacheUntil, panic, until, this.queasy, this.vomitUntil);
    }

    public Symptoms withQueasy(int queasy) {
        return new Symptoms(this.armR, this.armL, this.legR, this.legL, this.faintUntil, this.sugar, this.walkUntil, this.auraUntil,
                this.headacheUntil, this.panic, this.panicUntil, queasy, this.vomitUntil);
    }

    public Symptoms withVomit(long until) {
        return new Symptoms(this.armR, this.armL, this.legR, this.legL, this.faintUntil, this.sugar, this.walkUntil, this.auraUntil,
                this.headacheUntil, this.panic, this.panicUntil, this.queasy, until);
    }
}
