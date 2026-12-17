package com.prigioni.data;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import org.jspecify.annotations.Nullable;

/** The two prisons: the poor one (starts as a wooden shack) and the rich one (starts in diamonds). */
public enum Side {
    POOR("povero", 0xC08A4A, ChatFormatting.GOLD, '\uE000', '\uE002'),
    RICH("ricco", 0xFFD84A, ChatFormatting.YELLOW, '\uE001', '\uE003');

    public static final Side[] ALL = values();
    private final String id;
    /** The side's colour (texts, HUD, banners). */
    public final int colour;
    public final ChatFormatting format;
    /** Glyphs of the font {@code prigioni:badges}: director and prisoner of this side. */
    public final char directorBadge;
    public final char prisonerBadge;

    Side(String id, int colour, ChatFormatting format, char directorBadge, char prisonerBadge) {
        this.id = id;
        this.colour = colour;
        this.format = format;
        this.directorBadge = directorBadge;
        this.prisonerBadge = prisonerBadge;
    }

    public String id() {
        return this.id;
    }

    public Side other() {
        return this == POOR ? RICH : POOR;
    }

    /** "Prigione del povero" / "Prigione del ricco". */
    public MutableComponent prisonName() {
        return Component.translatable("prigioni.side." + this.id + ".prison");
    }

    /** The prison's name for a banner or a bubble ("@" = a translation key the client resolves). */
    public String prisonKey() {
        return "@prigioni.side." + this.id + ".prison";
    }

    /** "povero" / "ricco", coloured. */
    public MutableComponent title() {
        return Component.translatable("prigioni.side." + this.id).withStyle(this.format);
    }

    public static @Nullable Side byOrdinal(int i) {
        return i >= 0 && i < ALL.length ? ALL[i] : null;
    }

    public static @Nullable Side byId(String id) {
        for (Side s : ALL) {
            if (s.id.equals(id) || s.name().equalsIgnoreCase(id)) {
                return s;
            }
        }
        return null;
    }
}
