package com.canta.game;

import java.util.UUID;
import net.minecraft.nbt.CompoundTag;

/** One player who has to stand still when she is silent, and what it has cost him. */
public final class Member {
    public final UUID id;
    public String name;
    /** Hearts lost in the red. */
    public float hearts;
    /** Times he was caught. */
    public int fines;
    public int deaths;

    public Member(UUID id, String name) {
        this.id = id;
        this.name = name;
    }

    Member(UUID id, CompoundTag t) {
        this.id = id;
        this.name = t.getStringOr("name", "?");
        this.hearts = t.getFloatOr("hearts", 0.0F);
        this.fines = t.getIntOr("fines", 0);
        this.deaths = t.getIntOr("deaths", 0);
    }

    CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putString("id", this.id.toString());
        t.putString("name", this.name);
        t.putFloat("hearts", this.hearts);
        t.putInt("fines", this.fines);
        t.putInt("deaths", this.deaths);
        return t;
    }
}
