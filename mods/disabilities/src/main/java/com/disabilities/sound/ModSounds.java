package com.disabilities.sound;

import com.disabilities.Disabilities;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

/** The mod's sounds (assets/disabilities/sounds.json). */
public final class ModSounds {
    private ModSounds() {
    }

    public static final SoundEvent CANE_TAP = register("cane_tap");
    public static final SoundEvent SONAR = register("sonar");
    public static final SoundEvent SNEEZE = register("sneeze");
    public static final SoundEvent SNORE = register("snore");
    public static final SoundEvent YAWN = register("yawn");
    public static final SoundEvent GASP = register("gasp");
    public static final SoundEvent WHEEZE = register("wheeze");
    public static final SoundEvent INHALER = register("inhaler");
    public static final SoundEvent PANT = register("pant");
    public static final SoundEvent TIC_HM = register("tic_hm");
    public static final SoundEvent TIC_WHISTLE = register("tic_whistle");
    public static final SoundEvent TIC_HEY = register("tic_hey");
    public static final SoundEvent TIC_CLICK = register("tic_click");
    public static final SoundEvent TIC_SNIFF = register("tic_sniff");
    public static final SoundEvent TIC_GRUNT = register("tic_grunt");

    public static final SoundEvent GIANT_STEP = register("giant_step");
    public static final SoundEvent GIANT_LAND = register("giant_land");
    public static final SoundEvent BONK = register("bonk");
    public static final SoundEvent TINNITUS = register("tinnitus");
    public static final SoundEvent BACK_CRACK = register("back_crack");
    public static final SoundEvent SLAP = register("slap");
    public static final SoundEvent WHOOSH = register("whoosh");

    // 1.2.0 (Minecraft's own sounds, see sounds.json and SOUNDS.md)
    public static final SoundEvent BONE_CRACK = register("bone_crack");
    public static final SoundEvent BONE_GLASS = register("bone_glass");
    public static final SoundEvent CAST_OFF = register("cast_off");
    public static final SoundEvent AURA = register("aura");
    public static final SoundEvent HEARTBEAT = register("heartbeat");
    public static final SoundEvent VOMIT_RETCH = register("vomit_retch");
    public static final SoundEvent VOMIT_SPLASH = register("vomit_splash");
    public static final SoundEvent MUMBLE = register("mumble");
    public static final SoundEvent INSULIN = register("insulin");
    /** The new conditions dealt every 10 minutes: cards (free recordings, see SOUNDS.md). */
    public static final SoundEvent CARD = register("card");
    public static final SoundEvent SHUFFLE = register("shuffle");
    public static final SoundEvent SHUFFLE_SHORT = register("shuffle_short");

    /** The dragon is dead, with every disability (1.3.0). */
    public static final SoundEvent VICTORY = register("victory");

    public static final SoundEvent[] VOCAL_TICS = {TIC_HM, TIC_WHISTLE, TIC_HEY, TIC_CLICK, TIC_SNIFF, TIC_GRUNT};

    private static SoundEvent register(String name) {
        Identifier id = Disabilities.id(name);
        return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
    }

    public static void init() {
    }
}
