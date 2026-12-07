package com.natale.role;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import org.jspecify.annotations.Nullable;

/** On the overworld: who has which role in this world, online or not (one Santa, one elf per colour). */
public record Taken(Map<UUID, Entry> entries) {
    public static final Taken EMPTY = new Taken(Map.of());

    public record Entry(String name, String role) {
        public static final Codec<Entry> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("name").forGetter(Entry::name),
                Codec.STRING.fieldOf("role").forGetter(Entry::role)
        ).apply(i, Entry::new));

        public @Nullable Role get() {
            return Role.byId(this.role);
        }
    }

    public static final Codec<Taken> CODEC = Codec.unboundedMap(UUIDUtil.STRING_CODEC, Entry.CODEC).xmap(Taken::new, Taken::entries);

    /** Roles held by everybody except {@code player}, as a mask (bit = ordinal). */
    public int maskExcept(UUID player) {
        int mask = 0;
        for (Map.Entry<UUID, Entry> e : this.entries.entrySet()) {
            Role r = e.getValue().get();
            if (r != null && !e.getKey().equals(player)) {
                mask |= 1 << r.ordinal();
            }
        }
        return mask;
    }

    /** Names of the players (except {@code player}) holding this role, comma separated. */
    public String holders(Role role, UUID player) {
        StringBuilder out = new StringBuilder();
        for (Map.Entry<UUID, Entry> e : this.entries.entrySet()) {
            if (!e.getKey().equals(player) && e.getValue().get() == role) {
                if (!out.isEmpty()) {
                    out.append(", ");
                }
                out.append(e.getValue().name());
            }
        }
        return out.toString();
    }

    /** Who is Santa (null: nobody yet). */
    public @Nullable UUID santa() {
        for (Map.Entry<UUID, Entry> e : this.entries.entrySet()) {
            if (e.getValue().get() == Role.BABBO) {
                return e.getKey();
            }
        }
        return null;
    }

    public Taken with(UUID player, String name, @Nullable Role role) {
        Map<UUID, Entry> copy = new HashMap<>(this.entries);
        if (role == null) {
            copy.remove(player);
        } else {
            copy.put(player, new Entry(name, role.id()));
        }
        return new Taken(Map.copyOf(copy));
    }
}
