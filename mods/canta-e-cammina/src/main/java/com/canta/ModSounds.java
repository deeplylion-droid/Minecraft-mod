package com.canta;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

/** Every sound is a real recording: see SOUNDS.md. */
public final class ModSounds {
    private ModSounds() {
    }

    /** She sings: go. */
    public static final SoundEvent GREEN = add("verde");
    /** She stopped: stand still. */
    public static final SoundEvent RED = add("rosso");
    /** The bolt on who moved. */
    public static final SoundEvent FINE = add("multa");
    public static final SoundEvent HEART = add("cuore_perso");
    /** Taps on the microphone and a whistle of the loudspeakers. */
    public static final SoundEvent MICROPHONE = add("microfono");
    public static final SoundEvent CLAP = add("applauso");
    /** The audience is bored; at tick 22 a tomato lands. */
    public static final SoundEvent BOO = add("fischi");
    /** Drum roll, and at tick 24 the curtain goes up. */
    public static final SoundEvent START = add("partenza");
    public static final SoundEvent END = add("fine");
    public static final SoundEvent TICK = add("conto_tic");
    public static final SoundEvent TOCK = add("conto_toc");
    /** The last step of the guide. */
    public static final SoundEvent VICTORY = END;

    private static SoundEvent add(String name) {
        Identifier id = Canta.id(name);
        return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
    }

    public static void init() {
    }
}
