package com.ascensore;

import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

/** Every sound of the mod, by name: recordings from free libraries (see SOUNDS.md). */
public final class ModSounds {
    private ModSounds() {
    }

    private static final String[] NAMES = {"ding", "porte_apri", "porte_chiudi", "porte_tonfo", "leva", "motore", "partenza", "frenata", "cigolio", "sfarfallio", "luce_spenta", "corrente_giu",
            "musichetta", "musichetta_rotta", "tetto", "aria_albergo", "aria_ospedale", "aria_pietra", "aria_carne", "aria_hall", "battito", "sussurri", "affanno", "paura", "urlo_vittima", "sollievo",
            "esultanza", "ossa", "carne", "stiramento", "risata", "risatina", "botto", "ringhio", "strillo", "urlo_mostro", "respiro", "gemito", "trascina", "passo_pesante", "zampe", "legno", "corda",
            "carillon", "viscido", "gocce", "ronzio", "ninna", "metallo", "colpo_porta", "graffi", "maniglia", "morso", "spavento", "vittoria"};
    private static final Map<String, SoundEvent> ALL = new LinkedHashMap<>();

    static {
        // heard from one end of the tower to the other, whatever the volume: how much is in sounds.json
        for (String n : NAMES) {
            Identifier id = Ascensore.id(n);
            ALL.put(n, Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createFixedRangeEvent(id, 64.0F)));
        }
    }

    public static void init() {
    }

    public static SoundEvent of(String name) {
        SoundEvent s = ALL.get(name);
        if (s == null) {
            throw new IllegalArgumentException("no sound called " + name);
        }
        return s;
    }

    public static boolean has(String name) {
        return ALL.containsKey(name);
    }
}
