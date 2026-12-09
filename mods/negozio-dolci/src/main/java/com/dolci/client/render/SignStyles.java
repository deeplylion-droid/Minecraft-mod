package com.dolci.client.render;

/** The six looks of the shop sign: paint, frame, text and shadow colours (ARGB) and the kind of frame. */
public final class SignStyles {
    public static final int WOOD = 0;
    public static final int CANDY = 1;
    public static final int NEON = 2;

    /** Board paint. */
    public static final int[] PAINT = {0xFFF6A9C9, 0xFFAEE8D2, 0xFF5B3521, 0xFFFFE27A, 0xFF1B1E3F, 0xFFFFF6EC};
    /** Frame tint (multiplies the frame texture). */
    public static final int[] FRAME = {0xFFFFFFFF, 0xFFFFFFFF, 0xFFE8C79A, 0xFFFFFFFF, 0xFFFF7AD0, 0xFFFFFFFF};
    /** Frame kind: wood, candy stripes or neon tube. */
    public static final int[] FRAME_KIND = {WOOD, WOOD, WOOD, WOOD, NEON, CANDY};
    public static final int[] TEXT = {0xFF8C1650, 0xFF155741, 0xFFFFE6BF, 0xFFC4231E, 0xFFFF79D3, 0xFFD3203A};
    public static final int[] SHADOW = {0xFFFFE3EF, 0xFFE9FFF6, 0xFF2A160B, 0xFFFFF7D0, 0xFF4A0F3A, 0xFFF3C7C7};

    private SignStyles() {
    }

    public static int of(int[] table, int style) {
        return table[Math.floorMod(style, table.length)];
    }
}
