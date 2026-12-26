package com.troll;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

/** The mod's sounds (files and credits in assets/troll/sounds.json and SOUNDS.md). */
public final class ModSounds {
    private ModSounds() {
    }

    public static final SoundEvent GLITCH = register("glitch");
    public static final SoundEvent SWAP = register("scambio");
    public static final SoundEvent LAG = register("lag");
    public static final SoundEvent INVERT = register("invertiti");
    public static final SoundEvent GHOST = register("fantasma");
    public static final SoundEvent SHUFFLE = register("rimescola");
    public static final SoundEvent DECOY = register("copia");
    public static final SoundEvent DECOY_VANISH = register("copia_sparisce");
    public static final SoundEvent INVIS_ON = register("invisibile_on");
    public static final SoundEvent INVIS_OFF = register("invisibile_off");
    public static final SoundEvent FLOAT = register("fluttua");
    public static final SoundEvent INSTALL = register("antivirus_installa");
    public static final SoundEvent BLOCK = register("antivirus_blocca");
    public static final SoundEvent CLEANED = register("ripulito");
    public static final SoundEvent WHEEL_OPEN = register("ruota_apri");
    public static final SoundEvent WHEEL_PICK = register("ruota_scegli");
    public static final SoundEvent FORM_ON = register("forma_on");
    public static final SoundEvent FORM_OFF = register("forma_off");

    // the creature
    public static final SoundEvent CREATURE_BITE = register("creatura_morso");
    public static final SoundEvent CREATURE_EAT = register("creatura_mangia");
    public static final SoundEvent CREATURE_CRUNCH = register("creatura_rompe");
    public static final SoundEvent CREATURE_DASH = register("creatura_scatto");
    public static final SoundEvent CREATURE_WAVE = register("creatura_onda");
    public static final SoundEvent CREATURE_CALL = register("creatura_richiamo");
    public static final SoundEvent CREATURE_CUB = register("creatura_cucciolo");
    public static final SoundEvent CREATURE_ROAR = register("creatura_ruggito");
    public static final SoundEvent CREATURE_GROW = register("creatura_cresce");
    public static final SoundEvent CREATURE_DRY = register("creatura_fuori");
    public static final SoundEvent CREATURE_POWER = register("creatura_potere");
    // the one-chunk arena
    public static final SoundEvent ARENA_CLOSE = register("arena_chiude");
    public static final SoundEvent ARENA_OPEN = register("arena_apre");
    public static final SoundEvent ARENA_WATER = register("arena_acqua");
    public static final SoundEvent ARENA_HUM = register("arena_ronzio");
    public static final SoundEvent STEP_DONE = register("tappa");

    private static SoundEvent register(String name) {
        Identifier id = Troll.id(name);
        return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
    }

    public static void init() {
    }
}
