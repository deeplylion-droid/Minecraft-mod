package com.vincoli;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

/** Every sound of the mod (where they come from: SOUNDS.md). */
public final class ModSounds {
    private ModSounds() {
    }

    public static final SoundEvent CANNOT = sound("non_puoi");
    public static final SoundEvent CHANGE = sound("cambio");
    public static final SoundEvent TICK = sound("conto_tic");
    public static final SoundEvent TOCK = sound("conto_toc");
    public static final SoundEvent HAT = sound("cappello");
    public static final SoundEvent START = sound("partenza");
    public static final SoundEvent END = sound("fine");
    public static final SoundEvent ROPE = sound("corda");
    public static final SoundEvent CONCRETE = sound("cemento");
    public static final SoundEvent SNAIL = sound("lumaca");
    public static final SoundEvent UNDIES = sound("mutande");
    public static final SoundEvent INVERTED = sound("invertito");
    public static final SoundEvent STAGE = sound("tappa");
    public static final SoundEvent VICTORY = sound("vittoria");

    private static SoundEvent sound(String name) {
        Identifier id = Vincoli.id(name);
        return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
    }

    public static void init() {
    }
}
