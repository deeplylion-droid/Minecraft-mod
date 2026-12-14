package com.tsunami.client.render;

import com.tsunami.element.Element;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.phys.Vec3;

/** What a creature of the tsunamis needs to be drawn. */
public class AnimState extends LivingEntityRenderState {
    public Element element = Element.ACQUA;
    /** The action in course (see the entity's constants) and how many ticks ago it started. */
    public int action;
    public float actionTicks;
    /** Ticks since it died (-1 = alive). */
    public float dying = -1.0F;
    /** An animation forced by the renderer, and its time in seconds (null = none). */
    public String forced;
    public float forcedTime;
    /** Slimes: their size and how squashed they are. */
    public int size = 1;
    public float squish;
    /** Bosses: how far out of the ground (1 = all the way up). */
    public float arrive = 1.0F;
    public float height = 2.0F;
    /** The Void God's beam (from its eyes, relative to the entity) while it fires. */
    public Vec3 beamFrom;
    public Vec3 beamTo;
}
