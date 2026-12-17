package com.tsunami;

import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

/** The mod's sounds (assets/tsunami/sounds.json: recordings from free libraries and Minecraft's own sounds, credits in SOUNDS.md). */
public final class ModSounds {
    private ModSounds() {
    }

    // the titans and the waves
    public static final SoundEvent TITAN_RISE = register("titan_rise");
    public static final SoundEvent TITAN_ROAR = register("titan_roar");
    public static final SoundEvent TITAN_SLAM = register("titan_slam");
    public static final SoundEvent WAVE_ROAR = register("wave_roar");
    public static final SoundEvent WAVE_HIT = register("wave_hit");
    public static final SoundEvent WAVE_LOOP = register("wave_loop");
    public static final SoundEvent FLOOD_LOOP = register("flood_loop");
    public static final SoundEvent FLOOD_RECEDE = register("flood_recede");
    public static final SoundEvent SIREN = register("siren");
    // the bunker
    public static final SoundEvent BUILD_START = register("build_start");
    public static final SoundEvent BUILD_TICK = register("build_tick");
    public static final SoundEvent BUILD_DONE = register("build_done");
    public static final SoundEvent BUY = register("buy");
    public static final SoundEvent CONSOLE_OPEN = register("console_open");
    public static final SoundEvent KEYPAD = register("keypad");
    public static final SoundEvent KEYPAD_ERROR = register("keypad_error");
    public static final SoundEvent DOOR_OPEN = register("door_open");
    public static final SoundEvent DOOR_CLOSE = register("door_close");
    public static final SoundEvent GLASS_CREAK = register("glass_creak");
    public static final SoundEvent GLASS_BREACH = register("glass_breach");
    public static final SoundEvent ELEVATOR = register("elevator");
    public static final SoundEvent ELEVATOR_ARRIVE = register("elevator_arrive");
    public static final SoundEvent HEAL = register("heal");
    public static final SoundEvent ESSENCE = register("essence");
    public static final SoundEvent TURRET_SHOT = register("turret_shot");
    public static final SoundEvent REACTOR = register("reactor");
    // powers
    public static final SoundEvent POWER_WATER = register("power_water");
    public static final SoundEvent POWER_ICE = register("power_ice");
    public static final SoundEvent POWER_FIRE = register("power_fire");
    public static final SoundEvent POWER_VOLCANO = register("power_volcano");
    public static final SoundEvent POWER_ACID = register("power_acid");
    public static final SoundEvent POWER_CLOUD = register("power_cloud");
    public static final SoundEvent POWER_ROOTS = register("power_roots");
    public static final SoundEvent POWER_TREE = register("power_tree");
    public static final SoundEvent POWER_BLACK_HOLE = register("power_black_hole");
    public static final SoundEvent POWER_STEP = register("power_step");
    public static final SoundEvent POWER_FAIL = register("power_fail");
    public static final SoundEvent WHEEL = register("wheel");
    // version 1.1: the new powers, weapons and elements
    public static final SoundEvent POWER_LIGHTNING = register("power_lightning");
    public static final SoundEvent POWER_WORM = register("power_worm");
    public static final SoundEvent POWER_MIDAS = register("power_midas");
    public static final SoundEvent POWER_DELETE = register("power_delete");
    public static final SoundEvent ARC = register("arc");
    public static final SoundEvent TORNADO = register("tornado");
    public static final SoundEvent GOLD_STATUE = register("gold_statue");
    public static final SoundEvent GOLD_SHATTER = register("gold_shatter");
    public static final SoundEvent COIN = register("coin");
    public static final SoundEvent CANNON_SHOT = register("cannon_shot");
    public static final SoundEvent SPEAR_THROW = register("spear_throw");
    public static final SoundEvent SPEAR_RETURN = register("spear_return");
    public static final SoundEvent WORM_BURROW = register("worm_burrow");
    public static final SoundEvent WORM_EMERGE = register("worm_emerge");
    public static final SoundEvent QUICKSAND = register("quicksand");
    public static final SoundEvent GLITCH = register("glitch");
    public static final SoundEvent GLITCH_LAG = register("glitch_lag");
    public static final SoundEvent ROOM_BOOST = register("room_boost");
    // the creatures
    public static final SoundEvent ELEMENTAL_AMBIENT = register("elemental_ambient");
    public static final SoundEvent ELEMENTAL_HURT = register("elemental_hurt");
    public static final SoundEvent ELEMENTAL_DEATH = register("elemental_death");
    public static final SoundEvent BOSS_ROAR = register("boss_roar");
    public static final SoundEvent BOSS_SLAM = register("boss_slam");
    public static final SoundEvent BOSS_ARRIVE = register("boss_arrive");
    public static final SoundEvent BOSS_DEATH = register("boss_death");
    // per element (index = Element.ordinal(): acqua, lava, acido, natura, vuoto)
    public static final SoundEvent[] MOB_AMBIENT = perElement("mob_%s_ambient");
    public static final SoundEvent[] MOB_HURT = perElement("mob_%s_hurt");
    public static final SoundEvent[] MOB_DEATH = perElement("mob_%s_death");
    public static final SoundEvent[] MOB_ATTACK = perElement("mob_%s_attack");
    public static final SoundEvent[] MOB_CAST = perElement("mob_%s_cast");
    public static final SoundEvent[] BOSS_VOICE = perElement("boss_%s_voice");
    public static final SoundEvent[] BOSS_HURT = perElement("boss_%s_hurt");
    public static final SoundEvent[] BOSS_SPECIAL = perElement("boss_%s_special");
    // the end of a round
    public static final SoundEvent ROUND_WON = register("round_won");
    public static final SoundEvent VICTORY = register("victory");

    private static SoundEvent[] perElement(String pattern) {
        com.tsunami.element.Element[] all = com.tsunami.element.Element.values();
        SoundEvent[] out = new SoundEvent[all.length];
        for (int i = 0; i < all.length; i++) {
            out[i] = register(String.format(java.util.Locale.ROOT, pattern, all[i].id));
        }
        return out;
    }

    private static SoundEvent register(String name) {
        Identifier id = Tsunami.id(name);
        return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
    }

    public static Holder<SoundEvent> holder(SoundEvent sound) {
        return BuiltInRegistries.SOUND_EVENT.wrapAsHolder(sound);
    }

    public static void init() {
    }
}
