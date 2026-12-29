package com.disabilities.client.render;

import com.disabilities.condition.Condition;
import com.disabilities.gesture.Gesture;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.network.chat.Component;

/** What a player's conditions look like this frame, stored on their render state. */
public final class Visuals {
    public static final RenderStateDataKey<Visuals> KEY = RenderStateDataKey.create(() -> "disabilities:visuals");

    public long mask;
    public boolean asleep;
    public boolean frozen;
    public boolean winded;
    public boolean bleeding;
    public boolean confused;
    public boolean breathless;
    public boolean passenger;
    /** Seconds-ish clock for idle animations. */
    public float time;
    /** Random per player, so tremors do not move in sync. */
    public long seed;
    public Gesture gesture;
    /** Ticks since the gesture started. */
    public float gestureTime;
    public Component bubble;
    /** Every disability at once (1.3.0): rows of icons over the name, the lowest first; null = not in the challenge. */
    public java.util.List<Component> rows;
    /** 0 = left, 1 = right: the arm a one-armed player is missing (the off-hand side), also the alien hand. */
    public boolean missingLeftArm = true;
    /** Hyperacusis: hands on the ears. */
    public boolean pain;
    /** Kyphosis: the back is stuck. */
    public boolean spasm;
    /** Gigantism: just hit the head on the ceiling. */
    public boolean bonked;
    /** Alien hand: what it is doing ({@code HandAction} ordinal, -1 = nothing) and for how many ticks. */
    public int handAction = -1;
    public float handTime;
    /** Health, 0-1 (the analgesic player's wounds). */
    public float health = 1.0F;
    /** Glass bones: the limbs in plaster. */
    public boolean castArmR;
    public boolean castArmL;
    public boolean castLegR;
    public boolean castLegL;
    /** Diabetes: fainted from low sugar; the sugar band (-2 very low ... 2 very high). */
    public boolean fainted;
    public int sugarBand;
    /** Sleepwalking: walking with closed eyes. */
    public boolean sleepwalking;
    /** Claustrophobia: a panic attack. */
    public boolean panicAttack;
    /** Migraine: the aura (seeing things) and the headache after it. */
    public boolean aura;
    public boolean headache;
    /** Motion sickness: how sick (0-1), and a vomit in progress. */
    public float queasy;
    public boolean vomiting;

    public boolean legInCast() {
        return this.castLegR || this.castLegL;
    }

    public boolean has(Condition condition) {
        return (this.mask & condition.bit()) != 0;
    }
}
