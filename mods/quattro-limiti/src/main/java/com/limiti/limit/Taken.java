package com.limiti.limit;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.UUIDUtil;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Who has which limit in this world, online or not. Saved on the overworld. */
public record Taken(Map<UUID, Entry> entries) {
    public static final Taken EMPTY = new Taken(Map.of());

    public record Entry(String name, String limit) {
        public static final Codec<Entry> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("name").forGetter(Entry::name),
                Codec.STRING.fieldOf("limit").forGetter(Entry::limit)
        ).apply(i, Entry::new));

        public Limit get() {
            return Limit.byId(this.limit);
        }
    }

    public static final Codec<Taken> CODEC = Codec.unboundedMap(UUIDUtil.STRING_CODEC, Entry.CODEC).xmap(Taken::new, Taken::entries);

    /** Limits held by everybody except {@code player}, as a mask. */
    public int maskExcept(UUID player) {
        int mask = 0;
        for (Map.Entry<UUID, Entry> e : this.entries.entrySet()) {
            Limit l = e.getValue().get();
            if (l != null && !e.getKey().equals(player)) {
                mask |= l.bit();
            }
        }
        return mask;
    }

    /** Names of the players (except {@code player}) holding this limit, comma separated. */
    public String holders(Limit limit, UUID player) {
        StringBuilder out = new StringBuilder();
        for (Map.Entry<UUID, Entry> e : this.entries.entrySet()) {
            if (!e.getKey().equals(player) && e.getValue().get() == limit) {
                if (!out.isEmpty()) {
                    out.append(", ");
                }
                out.append(e.getValue().name());
            }
        }
        return out.toString();
    }

    public Taken with(UUID player, String name, Limit limit) {
        Map<UUID, Entry> copy = new HashMap<>(this.entries);
        if (limit == null) {
            copy.remove(player);
        } else {
            copy.put(player, new Entry(name, limit.id()));
        }
        return new Taken(Map.copyOf(copy));
    }
}
