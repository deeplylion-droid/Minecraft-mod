package com.elementi;

import com.elementi.element.Element;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

/** Every sound of the mod (where they come from: SOUNDS.md). */
public final class ModSounds {
    private ModSounds() {
    }

    public static final SoundEvent CARDS = sound("carte");
    public static final SoundEvent CARD = sound("carta_gira");
    public static final SoundEvent IS_FIRE = sound("scelto_fuoco");
    public static final SoundEvent IS_WATER = sound("scelto_acqua");
    public static final SoundEvent IS_EARTH = sound("scelto_terra");
    public static final SoundEvent IS_AIR = sound("scelto_aria");
    public static final SoundEvent IS_THUNDER = sound("scelto_fulmine");
    public static final SoundEvent IS_GAS = sound("scelto_puzza");
    public static final SoundEvent FIREBALL = sound("fuoco_palla");
    public static final SoundEvent FIRE_HIT = sound("fuoco_scoppio");
    public static final SoundEvent COOK = sound("fuoco_cuoce");
    public static final SoundEvent STEAM = sound("vapore");
    public static final SoundEvent WAVE = sound("acqua_onda");
    public static final SoundEvent SPRING = sound("acqua_sorgente");
    public static final SoundEvent WATER_HEAL = sound("acqua_cura");
    public static final SoundEvent DRY = sound("asciutto");
    public static final SoundEvent WALL = sound("terra_muro");
    public static final SoundEvent PILLAR = sound("terra_pilastro");
    public static final SoundEvent CRUMBLE = sound("terra_crolla");
    public static final SoundEvent SINK = sound("terra_affonda");
    public static final SoundEvent GUST = sound("aria_raffica");
    public static final SoundEvent BURST = sound("aria_scoppio");
    public static final SoundEvent AIR_JUMP = sound("aria_salto");
    public static final SoundEvent BOLT = sound("fulmine_colpo");
    public static final SoundEvent DASH = sound("fulmine_scatto");
    public static final SoundEvent SHOCK = sound("fulmine_scossa");
    public static final SoundEvent ROCKET = sound("puzza_razzo");
    public static final SoundEvent SILENT = sound("puzza_loffa");
    public static final SoundEvent ESCAPED = sound("puzza_scappa");
    public static final SoundEvent GAS_BOOM = sound("puzza_boom");
    public static final SoundEvent RETCH = sound("puzza_conati");
    public static final SoundEvent CANNOT = sound("non_puoi");
    public static final SoundEvent EXCLUSIVE = sound("esclusiva");
    public static final SoundEvent RELIC = sound("reliquia");
    public static final SoundEvent READY = sound("ricarica");
    public static final SoundEvent SWAP = sound("scambio");
    public static final SoundEvent COUNT = sound("conto");
    public static final SoundEvent STAGE = sound("tappa");
    public static final SoundEvent VICTORY = sound("vittoria");

    private static SoundEvent sound(String name) {
        Identifier id = Elementi.id(name);
        return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
    }

    /** "You are this element". */
    public static SoundEvent is(Element e) {
        return switch (e) {
            case FUOCO -> IS_FIRE;
            case ACQUA -> IS_WATER;
            case TERRA -> IS_EARTH;
            case ARIA -> IS_AIR;
            case FULMINE -> IS_THUNDER;
            case PUZZA -> IS_GAS;
        };
    }

    public static void init() {
    }
}
