package com.naufraghi;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

/** Every sound of the mod (synthesised OGG files in assets/naufraghi/sounds/). */
public final class ModSounds {
    private ModSounds() {
    }

    public static final SoundEvent COCONUT_RUSTLE = register("coconut_rustle");
    public static final SoundEvent COCONUT_THUD = register("coconut_thud");
    public static final SoundEvent COCONUT_CRACK = register("coconut_crack");
    public static final SoundEvent COCONUT_SPLIT = register("coconut_split");
    public static final SoundEvent SALT_SPIT = register("salt_spit");
    public static final SoundEvent DEHYDRATION = register("dehydration");
    public static final SoundEvent PILE_HINT = register("pile_hint");
    public static final SoundEvent PILE_ASSEMBLE = register("pile_assemble");
    public static final SoundEvent PILE_DONE = register("pile_done");
    public static final SoundEvent FILTER_BUBBLE = register("filter_bubble");
    public static final SoundEvent FILTER_DRIP = register("filter_drip");
    public static final SoundEvent FILTER_POUR = register("filter_pour");
    public static final SoundEvent RAIN_DRIP = register("rain_drip");
    public static final SoundEvent RAFT_CREAK = register("raft_creak");
    public static final SoundEvent RAFT_BITE = register("raft_bite");
    public static final SoundEvent RAFT_BREAK = register("raft_break");
    public static final SoundEvent RAFT_BUILD = register("raft_build");
    public static final SoundEvent RAFT_REPAIR = register("raft_repair");
    public static final SoundEvent SAIL_FLAP = register("sail_flap");
    public static final SoundEvent SAIL_ROTATE = register("sail_rotate");
    public static final SoundEvent ANCHOR_DROP = register("anchor_drop");
    public static final SoundEvent ANCHOR_RAISE = register("anchor_raise");
    public static final SoundEvent PADDLE_STROKE = register("paddle_stroke");
    public static final SoundEvent HOOK_THROW = register("hook_throw");
    public static final SoundEvent HOOK_SPLASH = register("hook_splash");
    public static final SoundEvent HOOK_REEL = register("hook_reel");
    public static final SoundEvent HOOK_CATCH = register("hook_catch");
    public static final SoundEvent DEBRIS_OPEN = register("debris_open");
    public static final SoundEvent BOTTLE_CORK = register("bottle_cork");
    public static final SoundEvent SHARK_TENSION = register("shark_tension");
    public static final SoundEvent SHARK_BITE = register("shark_bite");
    public static final SoundEvent SHARK_SPLASH = register("shark_splash");
    public static final SoundEvent SHARK_HURT = register("shark_hurt");
    public static final SoundEvent SHARK_DEATH = register("shark_death");
    public static final SoundEvent SHARK_BREACH = register("shark_breach");
    public static final SoundEvent CRAB_CLICK = register("crab_click");
    public static final SoundEvent CRAB_HURT = register("crab_hurt");
    public static final SoundEvent CRAB_DEATH = register("crab_death");
    public static final SoundEvent RACE_COUNT = register("race_count");
    public static final SoundEvent RACE_GO = register("race_go");
    public static final SoundEvent RACE_SCUTTLE = register("race_scuttle");
    public static final SoundEvent RACE_WIN = register("race_win");
    public static final SoundEvent RACE_LOSE = register("race_lose");
    public static final SoundEvent VOLLEY_BUMP = register("volley_bump");
    public static final SoundEvent VOLLEY_SPIKE = register("volley_spike");
    public static final SoundEvent VOLLEY_NET = register("volley_net");
    public static final SoundEvent VOLLEY_LAND = register("volley_land");
    public static final SoundEvent VOLLEY_SPLASH = register("volley_splash");
    public static final SoundEvent VOLLEY_WHISTLE = register("volley_whistle");
    public static final SoundEvent VOLLEY_WIN = register("volley_win");
    public static final SoundEvent WHALE_SONG = register("whale_song");
    public static final SoundEvent WHALE_BLOW = register("whale_blow");
    public static final SoundEvent WHALE_BREACH = register("whale_breach");
    public static final SoundEvent WHALE_FLUKE = register("whale_fluke");
    public static final SoundEvent WHALE_CALF = register("whale_calf");
    public static final SoundEvent WHALE_SLAP = register("whale_slap");
    public static final SoundEvent SEAGULL_CRY = register("seagull_cry");
    public static final SoundEvent SEAGULL_HURT = register("seagull_hurt");
    public static final SoundEvent SEAGULL_FLAP = register("seagull_flap");
    public static final SoundEvent DAY_START = register("day_start");
    public static final SoundEvent WAVES = register("waves");
    public static final SoundEvent SUNBURN_SIZZLE = register("sunburn_sizzle");
    public static final SoundEvent SUNSTROKE = register("sunstroke");
    public static final SoundEvent SKIN_RUB = register("skin_rub");
    public static final SoundEvent SPEAR_THROW = register("spear_throw");
    public static final SoundEvent BOOMERANG_THROW = register("boomerang_throw");
    public static final SoundEvent BOOMERANG_WHIRR = register("boomerang_whirr");
    public static final SoundEvent BOOMERANG_CATCH = register("boomerang_catch");
    public static final SoundEvent BOOMERANG_HIT = register("boomerang_hit");
    public static final SoundEvent BOOMERANG_CLACK = register("boomerang_clack");
    public static final SoundEvent ANACONDA_HISS = register("anaconda_hiss");
    public static final SoundEvent ANACONDA_STRIKE = register("anaconda_strike");
    public static final SoundEvent ANACONDA_SQUEEZE = register("anaconda_squeeze");
    public static final SoundEvent ANACONDA_GULP = register("anaconda_gulp");
    public static final SoundEvent ANACONDA_DIGEST = register("anaconda_digest");
    public static final SoundEvent ANACONDA_SPIT = register("anaconda_spit");
    public static final SoundEvent ANACONDA_HURT = register("anaconda_hurt");
    public static final SoundEvent ANACONDA_DEATH = register("anaconda_death");
    public static final SoundEvent JELLYFISH_STING = register("jellyfish_sting");
    public static final SoundEvent JELLYFISH_SQUISH = register("jellyfish_squish");

    // 1.2: Tobia, the board, the rescue, the storm, the monkeys...
    public static final SoundEvent TOBIA_TALK = register("tobia_talk");
    public static final SoundEvent TOBIA_HEY = register("tobia_hey");
    public static final SoundEvent TOBIA_LAUGH = register("tobia_laugh");
    public static final SoundEvent TOBIA_HMM = register("tobia_hmm");
    public static final SoundEvent TOBIA_OUCH = register("tobia_ouch");
    public static final SoundEvent TOBIA_ANGRY = register("tobia_angry");
    public static final SoundEvent TOBIA_CHEER = register("tobia_cheer");
    public static final SoundEvent TOBIA_SNORE = register("tobia_snore");
    public static final SoundEvent TOBIA_WHISTLE = register("tobia_whistle");
    public static final SoundEvent TOBIA_SAD = register("tobia_sad");
    public static final SoundEvent PEG_STEP = register("peg_step");
    public static final SoundEvent SHELL_PIN = register("shell_pin");
    public static final SoundEvent SHELL_PICKUP = register("shell_pickup");
    public static final SoundEvent SHELL_ROW = register("shell_row");
    public static final SoundEvent QUEST_DONE = register("quest_done");
    public static final SoundEvent QUEST_NEW = register("quest_new");
    public static final SoundEvent QUEST_TICK = register("quest_tick");
    public static final SoundEvent COLLECTION_COMPLETE = register("collection_complete");
    public static final SoundEvent SHIP_HORN = register("ship_horn");
    public static final SoundEvent SHIP_HORN_TRIPLE = register("ship_horn_triple");
    public static final SoundEvent RESCUE_STING = register("rescue_sting");
    public static final SoundEvent PYRE_IGNITE = register("pyre_ignite");
    public static final SoundEvent PYRE_BURN = register("pyre_burn");
    public static final SoundEvent PYRE_ADD = register("pyre_add");
    public static final SoundEvent DRILL_SPIN = register("drill_spin");
    public static final SoundEvent DRILL_EMBER = register("drill_ember");
    public static final SoundEvent FLARE_SHOT = register("flare_shot");
    public static final SoundEvent FLARE_BURN = register("flare_burn");
    public static final SoundEvent ENDING_THEME = register("ending_theme");
    public static final SoundEvent INTRO_STORM = register("intro_storm");
    public static final SoundEvent INTRO_COUGH = register("intro_cough");
    public static final SoundEvent INTRO_WAKE = register("intro_wake");
    public static final SoundEvent STORM_WIND = register("storm_wind");
    public static final SoundEvent STORM_GUST = register("storm_gust");
    public static final SoundEvent STORM_WARNING = register("storm_warning");
    public static final SoundEvent STRUCTURE_BLOWN = register("structure_blown");
    public static final SoundEvent HAMMOCK_CREAK = register("hammock_creak");
    public static final SoundEvent HAMMOCK_IN = register("hammock_in");
    public static final SoundEvent MONKEY_CHATTER = register("monkey_chatter");
    public static final SoundEvent MONKEY_SCREECH = register("monkey_screech");
    public static final SoundEvent MONKEY_LAUGH = register("monkey_laugh");
    public static final SoundEvent MONKEY_EAT = register("monkey_eat");
    public static final SoundEvent MONKEY_HURT = register("monkey_hurt");
    public static final SoundEvent MONKEY_DEATH = register("monkey_death");
    public static final SoundEvent COCONUT_BONK = register("coconut_bonk");
    public static final SoundEvent BANANA_SLIP = register("banana_slip");
    public static final SoundEvent BANANA_PEEL_DROP = register("banana_peel_drop");
    public static final SoundEvent CLAM_OPEN = register("clam_open");
    public static final SoundEvent CLAM_SNAP = register("clam_snap");
    public static final SoundEvent PEARL_TAKE = register("pearl_take");
    public static final SoundEvent URCHIN_PRICK = register("urchin_prick");
    public static final SoundEvent CONCH_HORN = register("conch_horn");
    public static final SoundEvent PING = register("ping");
    public static final SoundEvent GRAVE_PLACE = register("grave_place");
    public static final SoundEvent GRAVE_TAKE = register("grave_take");

    // the wreck and the islands (2.0): vanilla recordings, see SOUNDS.md
    public static final SoundEvent WRECK_CRASH = register("wreck_crash");
    public static final SoundEvent WRECK_CRUNCH = register("wreck_crunch");
    public static final SoundEvent WRECK_CREAK = register("wreck_creak");
    public static final SoundEvent WRECK_LOCKED = register("wreck_locked");
    public static final SoundEvent WRECK_PRY = register("wreck_pry");
    public static final SoundEvent WRECK_UNLOCK = register("wreck_unlock");
    public static final SoundEvent WRECK_PATCH = register("wreck_patch");
    public static final SoundEvent WRECK_RIVET = register("wreck_rivet");
    public static final SoundEvent WRECK_LIGHTS = register("wreck_lights");
    public static final SoundEvent PUMP_STROKE = register("pump_stroke");
    public static final SoundEvent PUMP_GUSH = register("pump_gush");
    public static final SoundEvent PUMP_FIT = register("pump_fit");
    public static final SoundEvent TAR_COLLECT = register("tar_collect");
    public static final SoundEvent TAR_BUBBLE = register("tar_bubble");
    public static final SoundEvent FUMAROLE_HISS = register("fumarole_hiss");
    public static final SoundEvent DRAWING = register("drawing");

    private static SoundEvent register(String name) {
        Identifier id = Naufraghi.id(name);
        return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
    }

    public static void init() {
    }
}
