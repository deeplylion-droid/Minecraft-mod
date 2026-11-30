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

    private static SoundEvent register(String name) {
        Identifier id = Naufraghi.id(name);
        return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
    }

    public static void init() {
    }
}
