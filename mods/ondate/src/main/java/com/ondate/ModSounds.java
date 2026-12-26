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

    // ---- the house that sinks
    /** Loops: going down, the deep all around, water pouring in, the alarm when the air is short. */
    public static final SoundEvent ABYSS_DIVE = register("abisso_discesa");
    public static final SoundEvent ABYSS_DEEP = register("abisso_ambiente");
    public static final SoundEvent ABYSS_LEAK = register("falla");
    public static final SoundEvent ABYSS_ALARM = register("allarme_abisso");
    /** The house stops at a depth, touches the bottom. */
    public static final SoundEvent ABYSS_STOP = register("abisso_fermo");
    public static final SoundEvent ABYSS_LANDED = register("abisso_fondo");
    /** The hull groans; a pane cracks, gives way, is hit. */
    public static final SoundEvent ABYSS_CREAK = register("scricchiolio");
    public static final SoundEvent ABYSS_CRACK = register("vetro_crepa");
    public static final SoundEvent ABYSS_BREAK = register("vetro_cede");
    public static final SoundEvent ABYSS_HIT = register("colpo_vetro");
    public static final SoundEvent ABYSS_SONAR = register("sonar");
    public static final SoundEvent ABYSS_AIR_LOW = register("aria_poca");
    public static final SoundEvent ABYSS_GASP = register("affanno");
    /** Something big, far away in the dark. */
    public static final SoundEvent ABYSS_FAR = register("mostro_lontano");
    public static final SoundEvent ABYSS_LIGHTS_OUT = register("luce_spegne");
    /** The sealant gun. */
    public static final SoundEvent FOAM = register("sigillante");
    public static final SoundEvent SONAR_SHOT = register("colpo_sonar");

    private static SoundEvent register(String name) {
        Identifier id = Ondate.id(name);
        return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
    }

    public static void init() {
    }
}
