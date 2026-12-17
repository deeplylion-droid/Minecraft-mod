package com.prigioni;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.sounds.SoundEvent;

/** The sounds of the mod (the files and their credits: sounds.json and SOUNDS.md). */
public final class ModSounds {
    private ModSounds() {
    }

    public static final SoundEvent ALARM = reg("alarm");
    public static final SoundEvent RAID_ALARM = reg("raid_alarm");
    public static final SoundEvent RIOT = reg("riot");
    public static final SoundEvent RIOT_END = reg("riot_end");
    public static final SoundEvent BUS_ENGINE = reg("bus_engine");
    public static final SoundEvent BUS_HORN = reg("bus_horn");
    public static final SoundEvent BUS_DOOR = reg("bus_door");
    public static final SoundEvent VAN_ENGINE = reg("van_engine");
    public static final SoundEvent VAN_DOOR = reg("van_door");
    public static final SoundEvent PLANE_ENGINE = reg("plane_engine");
    public static final SoundEvent PLANE_TOUCHDOWN = reg("plane_touchdown");
    public static final SoundEvent FIRE_SIREN = reg("fire_siren");
    public static final SoundEvent WATER_SPRAY = reg("water_spray");
    public static final SoundEvent EXTINGUISHER = reg("extinguisher");
    public static final SoundEvent CASH = reg("cash");
    public static final SoundEvent CASH_BIG = reg("cash_big");
    public static final SoundEvent BUILD = reg("build");
    public static final SoundEvent UPGRADE_DONE = reg("upgrade_done");
    public static final SoundEvent PHONE_RING = reg("phone_ring");
    public static final SoundEvent PHONE_TAP = reg("phone_tap");
    public static final SoundEvent PHONE_PICKUP = reg("phone_pickup");
    public static final SoundEvent PHONE_HANGUP = reg("phone_hangup");
    public static final SoundEvent SHUTTER = reg("shutter");
    public static final SoundEvent TURRET_SHOT = reg("turret_shot");
    public static final SoundEvent TURRET_TURN = reg("turret_turn");
    public static final SoundEvent RIFLE_SHOT = reg("rifle_shot");
    public static final SoundEvent LASER_HUM = reg("laser_hum");
    public static final SoundEvent LASER_ZAP = reg("laser_zap");
    public static final SoundEvent ELECTRIC = reg("electric");
    public static final SoundEvent CELL_DOOR_OPEN = reg("cell_door_open");
    public static final SoundEvent CELL_DOOR_CLOSE = reg("cell_door_close");
    public static final SoundEvent DOOR_BREAK = reg("door_break");
    public static final SoundEvent CUFFS = reg("cuffs");
    public static final SoundEvent BATON = reg("baton");
    public static final SoundEvent WHISTLE = reg("whistle");
    public static final SoundEvent SPOON_DIG = reg("spoon_dig");
    public static final SoundEvent NUKE_WHISTLE = reg("nuke_whistle");
    public static final SoundEvent NUKE_BOOM = reg("nuke_boom");
    public static final SoundEvent JETPACK = reg("jetpack");
    public static final SoundEvent CROWD_CHEER = reg("crowd_cheer");
    public static final SoundEvent BELL = reg("bell");
    public static final SoundEvent SEARCH = reg("search");
    public static final SoundEvent TYPING = reg("typing");
    public static final SoundEvent UI_ERROR = reg("ui_error");

    private static SoundEvent reg(String name) {
        return Registry.register(BuiltInRegistries.SOUND_EVENT, Prigioni.id(name), SoundEvent.createVariableRangeEvent(Prigioni.id(name)));
    }

    public static void init() {
    }
}
