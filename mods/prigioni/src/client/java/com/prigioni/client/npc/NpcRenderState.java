package com.prigioni.client.npc;

import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.resources.Identifier;

/** A person of the prisons in this frame: the skin, what it does, what it wears. */
public class NpcRenderState extends HumanoidRenderState {
    public static final int PRISONER = 0;
    public static final int GUARD = 1;
    public static final int WORKER = 2;
    public static final int BANDIT = 3;

    public Identifier texture;
    public boolean slim;
    public int kind;
    /** 0 poor, 1 rich. */
    public int side;
    public int action;
    /** Ticks (with the partial tick) since the action started. */
    public float actionAge;
    public boolean stunned;
    public boolean armed;
    /** Prisoners: 0 normal, 1 boss, 2 super criminal. */
    public int prisonerKind;
    /** Workers: the job (0 seller, 1 driver, 2 pilot, 3 firefighter). */
    public int job;
    public boolean cuffed;
    public boolean flying;
    public boolean riding;
    /** Lying down (asleep, knocked out, on the bench, doing push-ups) and how: 0 on the back, 1 face down. */
    public boolean lying;
    public boolean faceDown;
    /** A per-entity number for small differences (stun wobble phase...). */
    public int seed;
}
