package com.ondate;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

/** The mod's sounds (assets/ondate/sounds.json: recordings from free libraries and Minecraft's own sounds, credits in SOUNDS.md). */
public final class ModSounds {
    private ModSounds() {
    }

    /** The bunker's siren, looping while a wave is about to come. */
    public static final SoundEvent SIREN = register("sirena");
    /** The deeper siren of the last waves and of the boss. */
    public static final SoundEvent RED_ALERT = register("allerta_massima");
    public static final SoundEvent WAVE_START = register("ondata_inizio");
    /** One beep of the last ten seconds, and the last one. */
    public static final SoundEvent COUNT = register("conto");
    public static final SoundEvent COUNT_END = register("conto_fine");
    public static final SoundEvent WAVE_CLEARED = register("ondata_finita");
    public static final SoundEvent BOSS_ARRIVES = register("boss_arriva");
    /** The ground trembling under the giants. */
    public static final SoundEvent GIANT_STEP = register("passo_gigante");
    public static final SoundEvent VICTORY = register("vittoria");
    public static final SoundEvent DEFEAT = register("sconfitta");

    private static SoundEvent register(String name) {
        Identifier id = Ondate.id(name);
        return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
    }

    public static void init() {
    }
}
