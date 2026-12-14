package com.tsunami.entity;

/** A creature whose actions are synced so every client plays the same animation from the same tick. */
public interface Animated {
    /** The action in course (0 = none; each creature numbers its own). */
    int action();

    /** Ticks since the action started, as this side saw it start. */
    float actionTime(float partial);
}
