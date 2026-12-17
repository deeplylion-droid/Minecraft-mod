package com.prigioni.client.render;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.phys.Vec3;

/** What a model drawn from Blockbench (vehicles, turret, bomb) needs to be drawn. */
public class AnimState extends LivingEntityRenderState {
    /** The action in course and how many ticks ago it started. */
    public int action;
    public float actionTicks;
    /** Ticks since it died (-1 = alive). */
    public float dying = -1.0F;
    /** An animation forced by the renderer, and its time in seconds (null = none). */
    public String forced;
    public float forcedTime;
    public float height = 2.0F;
    /** A beam or flash (relative to the entity) and its second point. */
    public Vec3 beamFrom;
    public Vec3 beamTo;
    /** Vehicles: how far the wheels have turned (radians), how open the door is (0..1), extra values. */
    public float wheel;
    public float door;
    public float spin;
    public float tilt;
    public int variant;
}
