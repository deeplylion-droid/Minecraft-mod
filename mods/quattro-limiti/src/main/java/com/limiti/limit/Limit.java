package com.limiti.limit;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.util.Locale;

/**
 * The four limits. Every player gets one. Each has an icon (a glyph of the badge font, U+E000 +
 * ordinal) and a colour.
 */
public enum Limit {
    BLIND(0xB8C4E0, "cieco"),
    DEAF(0xF2B072, "sordo"),
    MUTE(0xE8607C, "muto"),
    TIED(0xC8A064, "legato");

    public final int color;
    /** Italian name used by the /limiti command. */
    public final String command;

    Limit(int color, String command) {
        this.color = color;
        this.command = command;
    }

    public int bit() {
        return 1 << this.ordinal();
    }

    /** Lower-case id used in translation keys and textures. */
    public String id() {
        return this.name().toLowerCase(Locale.ROOT);
    }

    /** The icon as a character of the badge font. */
    public char glyph() {
        return (char) (0xE000 + this.ordinal());
    }

    public MutableComponent displayName() {
        return Component.translatable("limiti.limit." + this.id());
    }

    /** What it means for you (several lines separated by \n). */
    public MutableComponent forYou() {
        return Component.translatable("limiti.limit." + this.id() + ".you");
    }

    public static Limit byId(String id) {
        String key = id.toLowerCase(Locale.ROOT);
        for (Limit l : values()) {
            if (l.id().equals(key) || l.command.equals(key)) {
                return l;
            }
        }
        return null;
    }

    public static Limit byOrdinal(int ordinal) {
        Limit[] all = values();
        return ordinal >= 0 && ordinal < all.length ? all[ordinal] : null;
    }

    public static final int ALL_MASK = (1 << values().length) - 1;
}
