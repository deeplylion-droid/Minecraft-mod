package com.limiti.guide;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

/**
 * The steps to the dragon, in order. Each one is shown as an item icon (nothing written): the icon
 * is also what the team has to collect, and the bar under it counts it.
 */
public enum Step {
    WOOD(Items.OAK_LOG, 0xB8874A),
    STONE(Items.STONE_PICKAXE, 0xA8A8A8),
    IRON(Items.IRON_INGOT, 0xE8E8E8),
    NETHER(Items.OBSIDIAN, 0xB050FF),
    FORTRESS(Items.NETHER_BRICKS, 0xD04040),
    BLAZE(Items.BLAZE_ROD, 0xFFB020),
    PEARLS(Items.ENDER_PEARL, 0x30C8A8),
    EYES(Items.ENDER_EYE, 0x70E870),
    STRONGHOLD(Items.END_PORTAL_FRAME, 0x60D0C0),
    END(Items.END_STONE, 0xF4F0A8),
    DRAGON(Items.DRAGON_HEAD, 0xE070FF);

    public static final Step[] ALL = values();
    /** {@code current} when the dragon is dead. */
    public static final int VICTORY = ALL.length;

    public final Item icon;
    /** Colour of its light beams and of its bar. */
    public final int color;

    Step(Item icon, int color) {
        this.icon = icon;
        this.color = color;
    }

    public static Step byOrdinal(int i) {
        return i >= 0 && i < ALL.length ? ALL[i] : null;
    }
}
