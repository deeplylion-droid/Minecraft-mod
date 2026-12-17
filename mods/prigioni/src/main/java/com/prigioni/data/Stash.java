package com.prigioni.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import net.minecraft.world.item.ItemStack;

/** What a player had before becoming a prisoner (slot 0-35 inventory, 100+ equipment slot): given back when free. */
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
