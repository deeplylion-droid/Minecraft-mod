package com.ascensore.client.people;

import com.ascensore.people.Persona;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

/** Everything needed to draw one of them in this frame. */
public class PersonaState extends HumanoidRenderState {
    /** Drawn as the monster it is. */
    public @Nullable Monster monster;
    public Looks.@Nullable Skin skin;
    public @Nullable Identifier body;
    public @Nullable Identifier bodyGlow;
    public @Nullable Identifier own;
    public @Nullable Identifier ownGlow;

    public int act;
    /** Ticks since it began doing it. */
    public float actAge;
    /** Blocks walked since it is there. */
    public float stride;
    public int tells;
    public int seed;
    /** Towards the eyes of who is looking: degrees from the body. */
    public float toCameraYaw;
    public float toCameraPitch;
    /** 0..1, how fast it is going compared to a run. */
    public float pace;

    public boolean is(int what) {
        return this.act == what;
    }

    public boolean revealed() {
        return this.act >= Persona.STARE;
    }
}
