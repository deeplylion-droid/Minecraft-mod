package com.disabilities.condition;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * Episodes in progress, as the game time they end at (0 = none), so the value only changes (and is
 * only synced) when an episode starts or stops. Everybody receives it: the others see you asleep,
 * frozen, out of breath, confused, covering your ears, stuck with your back, rubbing your head, or
 * your alien hand doing something ({@code handAction}, see {@code AlienHand}).
 */
public record Status(long sleepUntil, long bleedUntil, long freezeUntil, long windedUntil, long confusedUntil,
                     long painUntil, long spasmUntil, long bonkUntil, long handUntil, int handAction) {
    public static final Status NONE = new Status(0, 0, 0, 0, 0, 0, 0, 0, 0, -1);

    public static final StreamCodec<ByteBuf, Status> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_LONG, Status::sleepUntil,
            ByteBufCodecs.VAR_LONG, Status::bleedUntil,
            ByteBufCodecs.VAR_LONG, Status::freezeUntil,
            ByteBufCodecs.VAR_LONG, Status::windedUntil,
            ByteBufCodecs.VAR_LONG, Status::confusedUntil,
            ByteBufCodecs.VAR_LONG, Status::painUntil,
            ByteBufCodecs.VAR_LONG, Status::spasmUntil,
            ByteBufCodecs.VAR_LONG, Status::bonkUntil,
            ByteBufCodecs.VAR_LONG, Status::handUntil,
            ByteBufCodecs.VAR_INT, Status::handAction,
            Status::new);

    public boolean asleep(long now) {
        return now < this.sleepUntil;
    }

    public boolean bleeding(long now) {
        return now < this.bleedUntil;
    }

    public boolean frozen(long now) {
        return now < this.freezeUntil;
    }

    public boolean winded(long now) {
        return now < this.windedUntil;
    }

    public boolean confused(long now) {
        return now < this.confusedUntil;
    }

    /** Hyperacusis: a noise hurt, hands on the ears. */
    public boolean inPain(long now) {
        return now < this.painUntil;
    }

    /** Kyphosis: the back is stuck. */
    public boolean spasm(long now) {
        return now < this.spasmUntil;
    }

    /** Gigantism: just hit the head on the ceiling. */
    public boolean bonked(long now) {
        return now < this.bonkUntil;
    }

    /** Alien hand: the action in progress, or -1. */
    public int hand(long now) {
        return now < this.handUntil ? this.handAction : -1;
    }

    public Status withSleep(long until) {
        return new Status(until, this.bleedUntil, this.freezeUntil, this.windedUntil, this.confusedUntil, this.painUntil, this.spasmUntil,
                this.bonkUntil, this.handUntil, this.handAction);
    }

    public Status withBleed(long until) {
        return new Status(this.sleepUntil, until, this.freezeUntil, this.windedUntil, this.confusedUntil, this.painUntil, this.spasmUntil,
                this.bonkUntil, this.handUntil, this.handAction);
    }

    public Status withFreeze(long until) {
        return new Status(this.sleepUntil, this.bleedUntil, until, this.windedUntil, this.confusedUntil, this.painUntil, this.spasmUntil,
                this.bonkUntil, this.handUntil, this.handAction);
    }

    public Status withWinded(long until) {
        return new Status(this.sleepUntil, this.bleedUntil, this.freezeUntil, until, this.confusedUntil, this.painUntil, this.spasmUntil,
                this.bonkUntil, this.handUntil, this.handAction);
    }

    public Status withConfused(long until) {
        return new Status(this.sleepUntil, this.bleedUntil, this.freezeUntil, this.windedUntil, until, this.painUntil, this.spasmUntil,
                this.bonkUntil, this.handUntil, this.handAction);
    }

    public Status withPain(long until) {
        return new Status(this.sleepUntil, this.bleedUntil, this.freezeUntil, this.windedUntil, this.confusedUntil, until, this.spasmUntil,
                this.bonkUntil, this.handUntil, this.handAction);
    }

    public Status withSpasm(long until) {
        return new Status(this.sleepUntil, this.bleedUntil, this.freezeUntil, this.windedUntil, this.confusedUntil, this.painUntil, until,
                this.bonkUntil, this.handUntil, this.handAction);
    }

    public Status withBonk(long until) {
        return new Status(this.sleepUntil, this.bleedUntil, this.freezeUntil, this.windedUntil, this.confusedUntil, this.painUntil, this.spasmUntil,
                until, this.handUntil, this.handAction);
    }

    public Status withHand(long until, int action) {
        return new Status(this.sleepUntil, this.bleedUntil, this.freezeUntil, this.windedUntil, this.confusedUntil, this.painUntil, this.spasmUntil,
                this.bonkUntil, until, action);
    }
}
