package com.catena.game;

import java.util.UUID;
import net.minecraft.nbt.CompoundTag;

/** One player of a couple, with what he did (read out at the end). */
public final class Member {
    public final UUID id;
    public String name;
    /** Deaths of the couple that were his fault. */
    public int faults;
    public int yanks;
    /** Blocks he was dragged along by the chain, and blocks he dragged the other. */
    public double dragged;
    public double dragging;
    /** Damage to the dragon. */
    public double dragon;

    public Member(UUID id, String name) {
        this.id = id;
        this.name = name;
    }

    Member(CompoundTag t, UUID id) {
        this(id, t.getStringOr("name", "?"));
        this.faults = t.getIntOr("faults", 0);
        this.yanks = t.getIntOr("yanks", 0);
        this.dragged = t.getDoubleOr("dragged", 0.0);
        this.dragging = t.getDoubleOr("dragging", 0.0);
        this.dragon = t.getDoubleOr("dragon", 0.0);
    }

    CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putString("id", this.id.toString());
        t.putString("name", this.name);
        t.putInt("faults", this.faults);
        t.putInt("yanks", this.yanks);
        t.putDouble("dragged", this.dragged);
        t.putDouble("dragging", this.dragging);
        t.putDouble("dragon", this.dragon);
        return t;
    }
}
