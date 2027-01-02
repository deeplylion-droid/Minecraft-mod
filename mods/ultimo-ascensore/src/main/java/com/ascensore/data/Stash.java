package com.ascensore.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** Where a player was and what he had before getting in the lift: saved with him, given back when he comes out, whatever happens in the meantime. */
public record Stash(String dimension, Vec3 at, float yaw, float pitch, int mode, List<Entry> entries) {
    public record Entry(int slot, ItemStack stack) {
        public static final Codec<Entry> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.fieldOf("slot").forGetter(Entry::slot),
                ItemStack.CODEC.fieldOf("stack").forGetter(Entry::stack)
        ).apply(i, Entry::new));
    }

    public static final Codec<Stash> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("dimension").forGetter(Stash::dimension),
            Vec3.CODEC.fieldOf("at").forGetter(Stash::at),
            Codec.FLOAT.optionalFieldOf("yaw", 0.0F).forGetter(Stash::yaw),
            Codec.FLOAT.optionalFieldOf("pitch", 0.0F).forGetter(Stash::pitch),
            Codec.INT.optionalFieldOf("mode", 0).forGetter(Stash::mode),
            Entry.CODEC.listOf().optionalFieldOf("items", List.of()).forGetter(Stash::entries)
    ).apply(i, Stash::new));
}
