package com.poliziotti.role;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import org.jspecify.annotations.Nullable;

/** The two cops of the video: the 1€ one (cardboard, string, a chicken) and the 1.000.000€ one (gold, lasers, a K9). */
public enum Tier {
    POOR("povero", 0xB08A57),
    RICH("ricco", 0xF2C230);

    private static final Tier[] VALUES = values();

    private final String id;
    /** Colour of the name, of the card and of the messages. */
    public final int color;

    Tier(String id, int color) {
        this.id = id;
        this.color = color;
    }

    public String id() {
        return this.id;
    }

    public boolean rich() {
        return this == RICH;
    }

    /** "Poliziotto da 1€", "Poliziotto da 1.000.000€". */
    public Component title() {
        return Component.translatable("poliziotti.tier." + this.id);
    }

    public MutableComponent coloured() {
        return this.title().copy().withStyle(Style.EMPTY.withColor(this.color).withBold(true));
    }

    public static @Nullable Tier byOrdinal(int i) {
        return i >= 0 && i < VALUES.length ? VALUES[i] : null;
    }

    public static @Nullable Tier byId(String id) {
        for (Tier t : VALUES) {
            if (t.id.equals(id)) {
                return t;
            }
        }
        return null;
    }
}
