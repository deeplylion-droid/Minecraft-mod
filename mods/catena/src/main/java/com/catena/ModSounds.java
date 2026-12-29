package com.catena;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

/** Every sound of the mod (where they come from: SOUNDS.md). */
public final class ModSounds {
    private ModSounds() {
    }

    public static final SoundEvent SHACKLE = sound("manetta");
    public static final SoundEvent STEP = sound("catena_passo");
    public static final SoundEvent TIGHT = sound("catena_tesa");
    public static final SoundEvent DRAG = sound("catena_trascina");
    public static final SoundEvent HANG = sound("catena_appeso");
    public static final SoundEvent FALLEN = sound("catena_cade");
    public static final SoundEvent YANK = sound("strattone");
    public static final SoundEvent DRAW = sound("estrazione");
    public static final SoundEvent DRAWN = sound("estratto");
    public static final SoundEvent START = sound("partenza");
    public static final SoundEvent MISHAP = sound("imprevisto");
    public static final SoundEvent MISHAP_OVER = sound("imprevisto_fine");
    public static final SoundEvent SHORT = sound("corta");
    public static final SoundEvent RUBBER = sound("elastico");
    public static final SoundEvent SHOCK = sound("scossa");
    public static final SoundEvent BUZZ = sound("scossa_ronzio");
    public static final SoundEvent BALL = sound("palla");
    public static final SoundEvent DIVORCE = sound("divorzio");
    public static final SoundEvent TOGETHER = sound("riconciliazione");
    public static final SoundEvent SWAP = sound("scambio");
    public static final SoundEvent PILE = sound("ammucchiata");
    public static final SoundEvent BELLY = sound("pancia");
    public static final SoundEvent FART = sound("scoreggia");
    public static final SoundEvent PLOP = sound("cacca");
    public static final SoundEvent STAMP = sound("colpa");
    public static final SoundEvent DIED = sound("morte_insieme");
    public static final SoundEvent REBORN = sound("rinascita");
    public static final SoundEvent RIVALS = sound("rivali");
    public static final SoundEvent STAGE = sound("tappa");
    public static final SoundEvent VICTORY = sound("vittoria");

    private static SoundEvent sound(String name) {
        Identifier id = Catena.id(name);
        return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
    }

    public static void init() {
    }
}
