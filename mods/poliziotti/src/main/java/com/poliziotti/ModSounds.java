package com.poliziotti;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

/** The mod's sounds (assets/poliziotti/sounds.json: recordings from free libraries and vanilla sounds, credits in SOUNDS.md). */
public final class ModSounds {
    private ModSounds() {
    }

    public static final SoundEvent WHISTLE = register("whistle");
    public static final SoundEvent MEGAPHONE = register("megaphone");
    public static final SoundEvent SIREN = register("siren");
    public static final SoundEvent TASER_FIRE = register("taser_fire");
    public static final SoundEvent TASER_BUZZ = register("taser_buzz");
    public static final SoundEvent BATON_ZAP = register("baton_zap");
    public static final SoundEvent NEWSPAPER_HIT = register("newspaper_hit");
    public static final SoundEvent WATER_SQUIRT = register("water_squirt");
    public static final SoundEvent WATER_EMPTY = register("water_empty");
    public static final SoundEvent CUFF_CLICK = register("cuff_click");
    public static final SoundEvent STRING_TIE = register("string_tie");
    public static final SoundEvent STRING_SNAP = register("string_snap");
    public static final SoundEvent BADGE_SHINE = register("badge_shine");
    public static final SoundEvent CARDBOARD = register("cardboard");
    public static final SoundEvent CARDBOARD_RIP = register("cardboard_rip");
    public static final SoundEvent LASER_ON = register("laser_on");
    public static final SoundEvent LASER_HUM = register("laser_hum");
    public static final SoundEvent RADIO_STATIC = register("radio_static");
    public static final SoundEvent RADIO_BEEP = register("radio_beep");
    public static final SoundEvent SCANNER_PULSE = register("scanner_pulse");
    public static final SoundEvent CAMERA_FLASH = register("camera_flash");
    public static final SoundEvent SPRAY = register("spray");
    public static final SoundEvent SMOKE_BOMB = register("smoke_bomb");
    public static final SoundEvent PUNCH = register("punch");
    public static final SoundEvent BAT_HIT = register("bat_hit");
    public static final SoundEvent DIZZY = register("dizzy");
    public static final SoundEvent DONUT_CRUNCH = register("donut_crunch");
    public static final SoundEvent RUMMAGE = register("rummage");
    public static final SoundEvent ALARM = register("alarm");
    public static final SoundEvent GLASS_SMASH = register("glass_smash");
    public static final SoundEvent LAUGH = register("laugh");
    public static final SoundEvent VILLAGER_SCARED = register("villager_scared");
    public static final SoundEvent CHICKEN_ATTACK = register("chicken_attack");
    public static final SoundEvent DOG_BARK = register("dog_bark");
    public static final SoundEvent ARREST_POOR = register("arrest_poor");
    public static final SoundEvent ARREST_RICH = register("arrest_rich");

    private static SoundEvent register(String name) {
        Identifier id = Poliziotti.id(name);
        return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
    }

    public static void init() {
    }
}
