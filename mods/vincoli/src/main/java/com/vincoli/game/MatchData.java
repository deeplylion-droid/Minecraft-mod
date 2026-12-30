package com.vincoli.game;

import com.mojang.serialization.Codec;
import com.vincoli.Vincoli;
import com.vincoli.vincolo.Vincolo;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import org.jspecify.annotations.Nullable;

/** Everything about the constraints that must survive the server: the match, who has what, what was given by hand. */
public final class MatchData extends SavedData {
    private static final Codec<MatchData> CODEC = CompoundTag.CODEC.xmap(MatchData::new, MatchData::save);
    public static final SavedDataType<MatchData> TYPE = new SavedDataType<>(Vincoli.id("partita"), MatchData::new, CODEC, null);

    public enum Phase {
        IDLE,
        /** The cards are being dealt on everybody's screen. */
        DEAL,
        RUNNING,
        /** The dragon is dead: everybody keeps what he has until /vincoli ferma. */
        FINISHED;

        public static Phase byId(int i) {
            return i >= 0 && i < values().length ? values()[i] : IDLE;
        }
    }

    public Phase phase = Phase.IDLE;
    /** The jobs (true), or constraints drawn at random. */
    public boolean jobsMode = true;
    public boolean paused;
    /** Ticks of the match (not in pause). */
    public long elapsed;
    /** Ticks left of the scene of the cards. */
    public int deal;
    public @Nullable UUID starter;
    public final List<Member> members = new ArrayList<>();
    /** Given with /vincoli dai: always in force, also without a match. */
    public final Map<UUID, Integer> hand = new LinkedHashMap<>();
    /** Minutes between changes set by command (less than 0 = the file's). */
    public double minutes = -1.0;
    /** Ticks to the next change (only when there is one). */
    public int next;
    public int changes;
    /** What everybody takes at the end of the scene of the change. */
    public final Map<UUID, Integer> changing = new LinkedHashMap<>();
    /** Who is on a rope with whom: one, his friend, another one, his friend... */
    public final List<UUID> ties = new ArrayList<>();
    /** Who came too late and only watches: his game mode comes back at the end. */
    public final Map<UUID, GameType> watchers = new LinkedHashMap<>();

    public MatchData() {
    }

    public static MatchData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    private MatchData(CompoundTag t) {
        this.phase = Phase.byId(t.getIntOr("phase", 0));
        this.jobsMode = t.getBooleanOr("jobs", true);
        this.paused = t.getBooleanOr("paused", false);
        this.elapsed = t.getLongOr("elapsed", 0L);
        this.deal = t.getIntOr("deal", 0);
        this.starter = uuid(t.getStringOr("starter", ""));
        for (Tag e : t.getListOrEmpty("members")) {
            if (e instanceof CompoundTag c && uuid(c.getStringOr("id", "")) instanceof UUID id) {
                this.members.add(new Member(id, c));
            }
        }
        masks(t, "hand", this.hand);
        masks(t, "changing", this.changing);
        this.minutes = t.getDoubleOr("minutes", -1.0);
        this.next = t.getIntOr("next", 0);
        this.changes = t.getIntOr("changes", 0);
        for (String id : t.getStringOr("ties", "").split(",")) {
            UUID u = uuid(id);
            if (u != null) {
                this.ties.add(u);
            }
        }
        CompoundTag w = t.getCompoundOrEmpty("watchers");
        for (String key : w.keySet()) {
            UUID id = uuid(key);
            if (id != null) {
                this.watchers.put(id, GameType.byId(w.getIntOr(key, 0)));
            }
        }
    }

    private static void masks(CompoundTag t, String key, Map<UUID, Integer> into) {
        CompoundTag c = t.getCompoundOrEmpty(key);
        for (String k : c.keySet()) {
            UUID id = uuid(k);
            if (id != null) {
                into.put(id, c.getIntOr(k, 0));
            }
        }
    }

    private static CompoundTag masks(Map<UUID, Integer> map) {
        CompoundTag c = new CompoundTag();
        map.forEach((id, m) -> c.putInt(id.toString(), m));
        return c;
    }

    private CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putInt("phase", this.phase.ordinal());
        t.putBoolean("jobs", this.jobsMode);
        t.putBoolean("paused", this.paused);
        t.putLong("elapsed", this.elapsed);
        t.putInt("deal", this.deal);
        t.putString("starter", this.starter == null ? "" : this.starter.toString());
        ListTag list = new ListTag();
        for (Member m : this.members) {
            list.add(m.save());
        }
        t.put("members", list);
        t.put("hand", masks(this.hand));
        t.put("changing", masks(this.changing));
        t.putDouble("minutes", this.minutes);
        t.putInt("next", this.next);
        t.putInt("changes", this.changes);
        t.putString("ties", String.join(",", this.ties.stream().map(UUID::toString).toList()));
        CompoundTag w = new CompoundTag();
        this.watchers.forEach((id, mode) -> w.putInt(id.toString(), mode.getId()));
        t.put("watchers", w);
        return t;
    }

    static @Nullable UUID uuid(String s) {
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

    /** During the match and after the dragon's death, until it is closed. */
    public boolean playing() {
        return this.phase == Phase.RUNNING || this.phase == Phase.FINISHED;
    }

    /** All of his constraints: what the match gave him, the jobs of who is away and he covers, what was given by hand. */
    public int mask(UUID id) {
        int mask = this.hand.getOrDefault(id, 0);
        if (this.playing()) {
            for (Member m : this.members) {
                if (m.id.equals(id) || id.equals(m.cover)) {
                    mask |= m.mask;
                }
            }
        }
        return mask;
    }

    /** The jobs somebody has. */
    public int jobs() {
        int mask = 0;
        for (int m : this.hand.values()) {
            mask |= m;
        }
        if (this.playing()) {
            for (Member m : this.members) {
                mask |= m.mask;
            }
        }
        return mask & Vincolo.JOBS;
    }
}
