package com.poliziotti.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import net.minecraft.world.item.ItemStack;

/** The gadgets put aside when a cop dies, each with the slot it was in (0-35 inventory, 100+ equipment slot). */
public record Stash(List<Entry> entries) {
    public static final Stash EMPTY = new Stash(List.of());

    public record Entry(int slot, ItemStack stack) {
        public static final Codec<Entry> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.fieldOf("slot").forGetter(Entry::slot),
                ItemStack.CODEC.fieldOf("stack").forGetter(Entry::stack)
        ).apply(i, Entry::new));
    }

    public static final Codec<Stash> CODEC = Entry.CODEC.listOf().xmap(Stash::new, Stash::entries);
}
