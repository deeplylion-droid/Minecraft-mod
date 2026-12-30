package com.canta.game;

import com.canta.Canta;
import com.mojang.serialization.Codec;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import org.jspecify.annotations.Nullable;

/** The show, saved with the world: who sings, how long, who moved when he should not have. */
public final class ShowData extends SavedData {
    private static final Codec<ShowData> CODEC = CompoundTag.CODEC.xmap(ShowData::new, ShowData::save);
    public static final SavedDataType<ShowData> TYPE = new SavedDataType<>(Canta.id("spettacolo"), ShowData::new, CODEC, null);

    public enum Phase {
        IDLE,
        /** Drum roll, the curtain goes up. */
        OPENING,
        RUNNING,
        /** The dragon is dead: everybody walks as he likes until /canta ferma. */
        FINISHED;

        public static Phase byId(int i) {
            return i >= 0 && i < values().length ? values()[i] : IDLE;
        }
    }

    public Phase phase = Phase.IDLE;
    public boolean paused;
    public @Nullable UUID singer;
    public String singerName = "";
    public @Nullable UUID starter;
    /** Ticks of the show (not in pause, not while she is away). */
    public long elapsed;
    /** Ticks left of the opening. */
    public int wait;
    public boolean green;
    /** Ticks since the light changed. */
    public int since;
    /** Ticks sung in all, the longest song, and how many times she stopped. */
    public int sung;
    public int longest;
    public int stops;
    public final List<Member> members = new ArrayList<>();

    public ShowData() {
    }

    public static ShowData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    private ShowData(CompoundTag t) {
        this.phase = Phase.byId(t.getIntOr("phase", 0));
        this.paused = t.getBooleanOr("paused", false);
        this.singer = uuid(t.getStringOr("singer", ""));
        this.singerName = t.getStringOr("singer_name", "");
        this.starter = uuid(t.getStringOr("starter", ""));
        this.elapsed = t.getLongOr("elapsed", 0L);
        this.wait = t.getIntOr("wait", 0);
        this.sung = t.getIntOr("sung", 0);
        this.longest = t.getIntOr("longest", 0);
        this.stops = t.getIntOr("stops", 0);
        for (Tag e : t.getListOrEmpty("members")) {
            if (e instanceof CompoundTag c && uuid(c.getStringOr("id", "")) instanceof UUID id) {
                this.members.add(new Member(id, c));
            }
        }
    }

    private CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putInt("phase", this.phase.ordinal());
        t.putBoolean("paused", this.paused);
        t.putString("singer", this.singer == null ? "" : this.singer.toString());
        t.putString("singer_name", this.singerName);
        t.putString("starter", this.starter == null ? "" : this.starter.toString());
        t.putLong("elapsed", this.elapsed);
        t.putInt("wait", this.wait);
        t.putInt("sung", this.sung);
        t.putInt("longest", this.longest);
        t.putInt("stops", this.stops);
        ListTag list = new ListTag();
        for (Member m : this.members) {
            list.add(m.save());
        }
        t.put("members", list);
        return t;
    }

    private static @Nullable UUID uuid(String s) {
        try {
            return s.isEmpty() ? null : UUID.fromString(s);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    public void changed() {
        this.setDirty();
    }

    public @Nullable Member member(UUID id) {
        for (Member m : this.members) {
            if (m.id.equals(id)) {
                return m;
            }
        }
        return null;
    }

    public Member orNew(UUID id, String name) {
        Member m = this.member(id);
        if (m == null) {
            m = new Member(id, name);
            this.members.add(m);
            this.changed();
        }
        return m;
    }

    public boolean isSinger(UUID id) {
        return id.equals(this.singer);
    }
}
