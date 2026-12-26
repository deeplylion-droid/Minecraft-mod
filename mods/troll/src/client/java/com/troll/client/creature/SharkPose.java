package com.troll.client.creature;

/** How to draw one shark now: which of the four bodies, what it is doing, how it swims. Travels with the drawing. */
public final class SharkPose {
    /** Which model: 0 the cub ... 3 the giant. */
    public int body;
    /** The skin of the arena's enemies. */
    public boolean hostile;
    /** Blocks from nose to tail. */
    public float length = 1.0F;
    /** Ticks of life, with the partial tick. */
    public float age;
    /** Turns of the tail so far (it beats faster when it goes faster), and how much it is swimming (0-1). */
    public float swim;
    public float going;
    /** The body curving in a turn, degrees. */
    public float bend;
    public float yaw;
    public float pitch;
    /** What it does (CreatureAct) and since how many ticks. */
    public int act;
    public float actAge;
    /** Ticks since it began to swell into this stage, or -1; the stage before. */
    public float grown = -1.0F;
    public int fromBody;
    public float fromLength;
    /** 0 in the water ... 1 lying on land. */
    public float out;
    /** 0 alive ... 1 belly up. */
    public float dead;
    /** Hitbox height: the body turns around its middle. */
    public float height;
    public float red;
}
