package com.letale;

import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

/** The mod's sounds (assets/letale/sounds.json: recordings from free libraries and vanilla sounds, credits in SOUNDS.md). */
public final class ModSounds {
    private ModSounds() {
    }

    // the nuclear creeper
    public static final SoundEvent NUKE_BEEP = register("nuke_beep", 32);
    public static final SoundEvent GEIGER = register("geiger");
    public static final SoundEvent NUKE_EXPLOSION = register("nuke_explosion", 256);
    public static final SoundEvent NUKE_WIND = register("nuke_wind", 160);
    // the sniper skeleton
    public static final SoundEvent SNIPER_CHARGE = register("sniper_charge", 24);
    public static final SoundEvent SNIPER_SHOT = register("sniper_shot", 128);
    public static final SoundEvent BULLET_WHIZ = register("bullet_whiz");
    public static final SoundEvent RIFLE_RELOAD = register("rifle_reload");
    public static final SoundEvent SCOPE_IN = register("scope_in");
    // illnesses and wounds
    public static final SoundEvent COUGH = register("cough");
    public static final SoundEvent SPLINTER = register("splinter");
    public static final SoundEvent BONE_CRACK = register("bone_crack");
    public static final SoundEvent VOMIT = register("vomit");
    public static final SoundEvent HEARTBEAT = register("heartbeat");
    public static final SoundEvent INFECTED_GROAN = register("infected_groan");
    public static final SoundEvent LEECH_ATTACH = register("leech_attach");
    public static final SoundEvent LEECH_BURN = register("leech_burn");
    // the illnesses of 1.1
    public static final SoundEvent SNEEZE = register("sneeze", 24);
    public static final SoundEvent SNEEZE_AH = register("sneeze_ah", 16);
    public static final SoundEvent SNIFF = register("sniff");
    public static final SoundEvent STOMACH = register("stomach", 20);
    public static final SoundEvent FART = register("fart", 24);
    public static final SoundEvent ACCIDENT = register("accident", 40);
    public static final SoundEvent ITCH = register("itch");
    public static final SoundEvent HICCUP = register("hiccup", 20);
    public static final SoundEvent OUCH = register("ouch", 20);
    public static final SoundEvent FLIES = register("flies");
    // leprosy
    public static final SoundEvent PIECE_POP = register("piece_pop", 24);
    public static final SoundEvent PIECE_BONK = register("piece_bonk", 20);
    public static final SoundEvent LEPER_BELL = register("leper_bell", 28);
    public static final SoundEvent REATTACH = register("reattach");
    // the world
    public static final SoundEvent STATIC_CRACKLE = register("static_crackle", 20);
    public static final SoundEvent CAVE_CREAK = register("cave_creak", 24);
    public static final SoundEvent CAVE_RUMBLE = register("cave_rumble", 32);
    public static final SoundEvent GAS_HISS = register("gas_hiss");
    public static final SoundEvent BLOOD_MOON = register("blood_moon");
    // the monsters
    public static final SoundEvent RABID_SNARL = register("rabid_snarl");
    public static final SoundEvent EGG_BURST = register("egg_burst");
    public static final SoundEvent WEB_SHOT = register("web_shot");
    public static final SoundEvent ENDERMAN_TOSS = register("enderman_toss");
    public static final SoundEvent FLASK_BREAK = register("flask_break");
    // the run
    public static final SoundEvent HEART_UNLOCK = register("heart_unlock");
    public static final SoundEvent FLATLINE = register("flatline");
    public static final SoundEvent DEATH_HIT = register("death_hit");
    public static final SoundEvent WAKE_GASP = register("wake_gasp");
    public static final SoundEvent RUN_START = register("run_start");
    public static final SoundEvent VICTORY = register("victory");

    private static SoundEvent register(String name) {
        Identifier id = Letale.id(name);
        return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
    }

    /**
     * A sound heard from far away: the server sends it within {@code range} blocks and the client fades it
     * with the distance written in sounds.json. Play these at volume 1 at most (a volume above 1 would
     * stretch the fade again).
     */
    private static SoundEvent register(String name, float range) {
        Identifier id = Letale.id(name);
        return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createFixedRangeEvent(id, range));
    }

    public static Holder<SoundEvent> holder(SoundEvent sound) {
        return BuiltInRegistries.SOUND_EVENT.wrapAsHolder(sound);
    }

    public static void init() {
    }
}
