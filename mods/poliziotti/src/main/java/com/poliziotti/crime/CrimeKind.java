package com.poliziotti.crime;

import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/** What the crooks do. The names are the ones of the command. */
public enum CrimeKind {
    /** Opens a chest or a barrel and runs away with up to three stacks in a sack. */
    BURGLARY("furto", 0xD9A441),
    /** Walks up to a player and steals something from their inventory. */
    PICKPOCKET("borseggio", 0x9A7BD1),
    /** Lifts an animal above its head and runs away with it. */
    RUSTLING("animale", 0x8BC34A),
    /** Sprays a big graffiti on a wall. */
    GRAFFITI("graffiti", 0xE040A0),
    /** Smashes windows. */
    VANDALISM("vetri", 0x7FC8E8),
    /** Robs another villager of its emeralds. */
    MUGGING("rapina", 0xE05040);

    public final String id;
    public final int color;

    CrimeKind(String id, int color) {
        this.id = id;
        this.color = color;
    }

    public Component title() {
        return Component.translatable("poliziotti.crime." + this.id);
    }

    public static @Nullable CrimeKind byOrdinal(int i) {
        return i >= 0 && i < values().length ? values()[i] : null;
    }

    public static @Nullable CrimeKind byId(String id) {
        for (CrimeKind k : values()) {
            if (k.id.equals(id)) {
                return k;
            }
        }
        return null;
    }
}
