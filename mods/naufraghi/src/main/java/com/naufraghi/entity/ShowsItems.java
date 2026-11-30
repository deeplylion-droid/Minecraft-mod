package com.naufraghi.entity;

import net.minecraft.world.item.ItemStack;

/** A structure that shows items on it (food on the grill, fish in the trap). */
public interface ShowsItems {
    int SLOTS = 4;

    ItemStack shown(int slot);

    /**
     * Where item {@code slot} is drawn: {right, up, forward} in blocks from the structure, pitch, yaw
     * (degrees), scale.
     */
    float[] itemPose(int slot, float time);
}
