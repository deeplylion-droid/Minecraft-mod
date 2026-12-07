package com.natale.sound;

import com.natale.Natale;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

/** Every sound of the mod (assets/natale/sounds.json; the files are synthesized, see CLAUDE.md). */
public final class ModSounds {
    private ModSounds() {
    }

    // Santa and the elves
    public static final SoundEvent SPANK = register("spank");
    public static final SoundEvent ELF_YELP = register("elf_yelp");
    public static final SoundEvent HO_HO_HO = register("ho_ho_ho");
    public static final SoundEvent BELLY_POKE = register("belly_poke");
    public static final SoundEvent ELF_FART = register("elf_fart");
    public static final SoundEvent FART_JUMP = register("fart_jump");
    public static final SoundEvent NAUGHTY = register("naughty");
    // gifts
    public static final SoundEvent GIFT_THROW = register("gift_throw");
    public static final SoundEvent GIFT_LAND = register("gift_land");
    public static final SoundEvent GIFT_OPEN = register("gift_open");
    public static final SoundEvent GIFT_COAL = register("gift_coal");
    public static final SoundEvent GIFT_TICK = register("gift_tick");
    public static final SoundEvent SACK_DING = register("sack_ding");
    // reindeer and sleigh
    public static final SoundEvent SLEIGH_BELLS = register("sleigh_bells");
    public static final SoundEvent SLEIGH_BOOST = register("sleigh_boost");
    public static final SoundEvent REINDEER_AMBIENT = register("reindeer_ambient");
    public static final SoundEvent REINDEER_HURT = register("reindeer_hurt");
    public static final SoundEvent REINDEER_DEATH = register("reindeer_death");
    // weapons
    public static final SoundEvent CANE_HOOK = register("cane_hook");
    public static final SoundEvent NUT_CRACK = register("nut_crack");
    public static final SoundEvent NUT_CRIT = register("nut_crit");
    public static final SoundEvent SNOW_SHOT = register("snow_shot");
    public static final SoundEvent SNOW_HIT = register("snow_hit");
    public static final SoundEvent SNOW_OVERHEAT = register("snow_overheat");
    public static final SoundEvent BAUBLE_EXPLODE = register("bauble_explode");
    public static final SoundEvent STAR_SHOT = register("star_shot");
    public static final SoundEvent STAR_HIT = register("star_hit");
    public static final SoundEvent THROW_WHOOSH = register("throw_whoosh");
    // the Giant Reindeer
    public static final SoundEvent BOSS_ROAR = register("boss_roar");
    public static final SoundEvent BOSS_HURT = register("boss_hurt");
    public static final SoundEvent BOSS_DEATH = register("boss_death");
    public static final SoundEvent BOSS_GALLOP = register("boss_gallop");
    public static final SoundEvent BOSS_POOP = register("boss_poop");
    public static final SoundEvent POOP_SPLAT = register("poop_splat");
    public static final SoundEvent STINK = register("stink");
    public static final SoundEvent BLIZZARD = register("blizzard");
    public static final SoundEvent FREEZE = register("freeze");
    public static final SoundEvent VICTORY = register("victory");
    // food
    public static final SoundEvent SLURP = register("slurp");

    private static SoundEvent register(String name) {
        Identifier id = Natale.id(name);
        return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
    }

    public static void init() {
    }
}
