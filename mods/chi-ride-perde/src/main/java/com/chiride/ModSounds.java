package com.chiride;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

/** Every sound is a real recording: see SOUNDS.md. */
public final class ModSounds {
    private ModSounds() {
    }

    /** He laughed: buzzer and horn. */
    public static final SoundEvent LAUGHED = add("riso");
    /** A clown's horn: a new piece of the costume, and the nose of the ghosts. */
    public static final SoundEvent HONK = add("trombetta");
    public static final SoundEvent VAR = add("var");
    public static final SoundEvent GUILTY = add("colpevole");
    public static final SoundEvent INNOCENT = add("innocente");
    public static final SoundEvent ACCUSE = add("accusa");
    public static final SoundEvent OUT = add("eliminato");
    /** The audience of an old sitcom. */
    public static final SoundEvent AUDIENCE = add("risate");
    public static final SoundEvent FART = add("scoreggia");
    public static final SoundEvent HEADS = add("testone");
    public static final SoundEvent UPSIDE_DOWN = add("capovolto");
    /** The music for bad dancers (it loops). */
    public static final SoundEvent DANCE = add("ballo");
    public static final SoundEvent HELIUM = add("elio");
    public static final SoundEvent OGRE = add("orco");
    public static final SoundEvent PARROT = add("pappagallo");
    public static final SoundEvent TEMPT = add("tentazione");
    public static final SoundEvent TEMPT_END = add("tentazione_fine");
    /** Three knocks in an empty theatre. */
    public static final SoundEvent START = add("partenza");
    public static final SoundEvent END = add("fine");
    public static final SoundEvent TICK = add("conto_tic");
    public static final SoundEvent TOCK = add("conto_toc");
    public static final SoundEvent STEP = add("tappa");
    /** The last step of the guide, the end of the match. */
    public static final SoundEvent VICTORY = add("vittoria");

    private static SoundEvent add(String name) {
        Identifier id = ChiRide.id(name);
        return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
    }

    public static void init() {
    }
}
