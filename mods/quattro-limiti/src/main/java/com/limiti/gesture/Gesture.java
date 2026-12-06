package com.limiti.gesture;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.util.Locale;

/**
 * The signs everybody can make with the wheel (Z). Each has an icon in the badge font
 * (U+E100 + ordinal). Players with tied hands can only make the ones done with the head.
 */
public enum Gesture {
    YES(false),
    NO(false),
    COME(false),
    FOLLOW(false),
    STOP(true),
    DANGER(true),
    POINT(false),
    NOISE(false);

    /** How long the gesture (animation and bubble) lasts, in ticks. */
    public static final int DURATION = 50;

    /** True if it needs free hands. */
    public final boolean hands;

    Gesture(boolean hands) {
        this.hands = hands;
    }

    public String id() {
        return this.name().toLowerCase(Locale.ROOT);
    }

    public char glyph() {
        return (char) (0xE100 + this.ordinal());
    }

    public MutableComponent displayName() {
        return Component.translatable("limiti.gesture." + this.id());
    }

    public static Gesture byOrdinal(int ordinal) {
        Gesture[] all = values();
        return ordinal >= 0 && ordinal < all.length ? all[ordinal] : null;
    }
}
