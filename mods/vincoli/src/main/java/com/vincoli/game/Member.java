package com.vincoli.game;

import com.vincoli.vincolo.Action;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import org.jspecify.annotations.Nullable;

/** One player of the match: what the match gave him and what he did (for the final panel). */
public final class Member {
    public final UUID id;
    public String name;
    /** The job (or jobs, when they are few), or what was drawn at random. */
    public int mask;
    /** He has been away for a while: who does his job in the meantime. */
    public @Nullable UUID cover;
    /** Things done, for each {@link Action}. */
    public final int[] work = new int[Action.values().length];
    /** Times he tried what he could not do, damage to the dragon, deaths. */
    public int denied;
    public float dragon;
    public int deaths;
    /** Ticks since he left the server (0 = he is here). */
    public int away;

    public Member(UUID id, String name) {
        this.id = id;
        this.name = name;
    }

    Member(UUID id, CompoundTag t) {
        this.id = id;
        this.name = t.getStringOr("name", "?");
        this.mask = t.getIntOr("mask", 0);
        this.cover = MatchData.uuid(t.getStringOr("cover", ""));
        int[] w = t.getIntArray("work").orElse(new int[0]);
        System.arraycopy(w, 0, this.work, 0, Math.min(w.length, this.work.length));
        this.denied = t.getIntOr("denied", 0);
        this.dragon = t.getFloatOr("dragon", 0.0F);
        this.deaths = t.getIntOr("deaths", 0);
        this.away = t.getIntOr("away", 0);
    }

    CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putString("id", this.id.toString());
        t.putString("name", this.name);
        t.putInt("mask", this.mask);
        t.putString("cover", this.cover == null ? "" : this.cover.toString());
        t.putIntArray("work", this.work);
        t.putInt("denied", this.denied);
        t.putFloat("dragon", this.dragon);
        t.putInt("deaths", this.deaths);
        t.putInt("away", this.away);
        return t;
    }

    public int total() {
        int n = 0;
        for (int w : this.work) {
            n += w;
        }
        return n;
    }
}
