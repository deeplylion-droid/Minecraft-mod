package com.catena.game;

import net.minecraft.ChatFormatting;

/** The colours of the couples, in order: the first couple is red, the second blue... */
public enum Colour {
    RED("rossi", 0xF0483A, ChatFormatting.RED),
    BLUE("blu", 0x4C8CFF, ChatFormatting.BLUE),
    YELLOW("gialli", 0xFFD23E, ChatFormatting.YELLOW),
    GREEN("verdi", 0x58D468, ChatFormatting.GREEN),
    PURPLE("viola", 0xB46CFF, ChatFormatting.LIGHT_PURPLE),
    ORANGE("arancioni", 0xFF8C2E, ChatFormatting.GOLD),
    AQUA("azzurri", 0x4CE0E0, ChatFormatting.AQUA),
    WHITE("bianchi", 0xF0F0F0, ChatFormatting.WHITE);

    public final String id;
    public final int rgb;
    public final ChatFormatting chat;

    Colour(String id, int rgb, ChatFormatting chat) {
        this.id = id;
        this.rgb = rgb;
        this.chat = chat;
    }

    public static Colour of(int couple) {
        return values()[Math.floorMod(couple, values().length)];
    }
}
