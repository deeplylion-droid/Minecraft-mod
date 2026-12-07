package com.natale.role;

import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/**
 * Who a player is: Santa (only one) or one of the eight elves (one per colour). The elves' costumes
 * are drawn with textures/entity/elf_<id>.png; Santa's with textures/entity/santa.png.
 */
public enum Role {
    BABBO("babbo", 0xD32F2F, 0xFFFFFF),
    ROSSO("rosso", 0xB5222C, 0x1F7D3B),
    VERDE("verde", 0x23893F, 0xC2262F),
    BLU("blu", 0x2754B9, 0xE3E8EF),
    GIALLO("giallo", 0xE2B01F, 0xC2262F),
    VIOLA("viola", 0x6B2D9F, 0xE9B93B),
    ARANCIONE("arancione", 0xE4721D, 0x1C5F35),
    ROSA("rosa", 0xE56AA3, 0xF3F2F1),
    AZZURRO("azzurro", 0x4AB3E6, 0xF3F2F1);

    private static final Role[] VALUES = values();

    private final String id;
    /** Main colour of the costume (chat, cards, particles) and its trim. */
    public final int color;
    public final int accent;

    Role(String id, int color, int accent) {
        this.id = id;
        this.color = color;
        this.accent = accent;
    }

    public String id() {
        return this.id;
    }

    public boolean isSanta() {
        return this == BABBO;
    }

    public boolean isElf() {
        return this != BABBO;
    }

    /** "Babbo Natale", "Elfo Rosso"... */
    public Component title() {
        return Component.translatable("natale.role." + this.id);
    }

    public static @Nullable Role byOrdinal(int i) {
        return i >= 0 && i < VALUES.length ? VALUES[i] : null;
    }

    public static @Nullable Role byId(String id) {
        for (Role r : VALUES) {
            if (r.id.equals(id)) {
                return r;
            }
        }
        return null;
    }

    public static Role[] all() {
        return VALUES.clone();
    }
}
