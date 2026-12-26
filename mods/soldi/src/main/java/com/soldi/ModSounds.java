package com.soldi;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.sounds.SoundEvent;

/** The sounds (what they are and who made them: SOUNDS.md). */
public final class ModSounds {
    private ModSounds() {
    }

    public static final SoundEvent GAIN = register("guadagno");
    public static final SoundEvent BIG_GAIN = register("guadagno_grande");
    public static final SoundEvent EXPENSE = register("spesa");
    public static final SoundEvent SALE = register("vendita");
    public static final SoundEvent NOTE = register("banconota");
    public static final SoundEvent WALLET = register("portafoglio");
    public static final SoundEvent RECEIPT = register("scontrino");
    public static final SoundEvent STAMP = register("timbro");
    public static final SoundEvent TAX_SOON = register("tassa_arriva");
    public static final SoundEvent TAX = register("tassa");
    public static final SoundEvent COLLECTOR_PUFF = register("esattore_puff");
    public static final SoundEvent NEARLY_BROKE = register("verde");
    public static final SoundEvent BANKRUPT = register("bancarotta");
    public static final SoundEvent LOTTERY_TICK = register("lotteria_tic");
    public static final SoundEvent LOTTERY_ROLL = register("lotteria_rullo");
    public static final SoundEvent LOTTERY_WON = register("lotteria_vinta");
    public static final SoundEvent PAYDAY = register("paga");
    public static final SoundEvent CRASH = register("crollo");
    public static final SoundEvent PRICES = register("prezzi");
    public static final SoundEvent EVENT = register("evento");
    public static final SoundEvent MATCH = register("partita");
    public static final SoundEvent VICTORY = register("vittoria");
    public static final SoundEvent CLICK = register("click");
    public static final SoundEvent ERROR = register("errore");

    private static SoundEvent register(String name) {
        return Registry.register(BuiltInRegistries.SOUND_EVENT, Soldi.id(name), SoundEvent.createVariableRangeEvent(Soldi.id(name)));
    }

    public static void init() {
    }
}
