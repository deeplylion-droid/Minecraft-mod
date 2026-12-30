package com.chiride.game;

import com.chiride.ChiRide;
import com.chiride.voice.Severity;
import com.mojang.serialization.Codec;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import org.jspecify.annotations.Nullable;

/** The match, saved with the world: how many hearts each has left. */
public final class MatchData extends SavedData {
    private static final Codec<MatchData> CODEC = CompoundTag.CODEC.xmap(MatchData::new, MatchData::save);
    public static final SavedDataType<MatchData> TYPE = new SavedDataType<>(ChiRide.id("partita"), MatchData::new, CODEC, null);

    public enum Phase {
        IDLE,
        /** Three knocks: silence in the hall. */
        OPENING,
        RUNNING,
        /** One serious person is left, or the dragon is dead: laughing is free until /risate ferma. */
        FINISHED;

        public static Phase byId(int i) {
            return i >= 0 && i < values().length ? values()[i] : IDLE;
        }
    }

    public Phase phase = Phase.IDLE;
    public boolean paused;
    public @Nullable UUID starter;
    /** Hearts of everybody at the beginning. */
    public int hearts = 10;
    /** Ticks of the match (not in pause). */
    public long elapsed;
    /** Ticks left of the opening. */
    public int wait;
    /** Ticks until the next temptation; the one that is on and how long it goes on (0 = none). */
    public int next;
    public int tempt = -1;
    public int temptLeft;
    /** Who won (null = nobody yet). */
    public @Nullable UUID winner;
    public boolean dragon;
    public final List<Member> members = new ArrayList<>();
    /** Who is judged more or less strictly than the others: it stays from the rehearsal to the match, and to the next one. */
    public final Map<UUID, Severity> severities = new HashMap<>();

    public MatchData() {
    }

    public static MatchData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    private MatchData(CompoundTag t) {
        this.phase = Phase.byId(t.getIntOr("phase", 0));
        this.paused = t.getBooleanOr("paused", false);
        this.starter = uuid(t.getStringOr("starter", ""));
        this.hearts = t.getIntOr("hearts", 10);
        this.elapsed = t.getLongOr("elapsed", 0L);
        this.wait = t.getIntOr("wait", 0);
        this.next = t.getIntOr("next", 0);
        this.tempt = t.getIntOr("tempt", -1);
        this.temptLeft = t.getIntOr("tempt_left", 0);
        this.winner = uuid(t.getStringOr("winner", ""));
        this.dragon = t.getBooleanOr("dragon", false);
        for (Tag e : t.getListOrEmpty("members")) {
            if (e instanceof CompoundTag c && uuid(c.getStringOr("id", "")) instanceof UUID id) {
                this.members.add(new Member(id, c));
            }
        }
        CompoundTag strict = t.getCompoundOrEmpty("severities");
        for (String k : strict.keySet()) {
            UUID id = uuid(k);
            Severity v = Severity.byName(strict.getStringOr(k, ""));
            if (id != null && v != null) {
                this.severities.put(id, v);
            }
        }
    }

    private CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putInt("phase", this.phase.ordinal());
        t.putBoolean("paused", this.paused);
        t.putString("starter", this.starter == null ? "" : this.starter.toString());
        t.putInt("hearts", this.hearts);
        t.putLong("elapsed", this.elapsed);
        t.putInt("wait", this.wait);
        t.putInt("next", this.next);
        t.putInt("tempt", this.tempt);
        t.putInt("tempt_left", this.temptLeft);
        t.putString("winner", this.winner == null ? "" : this.winner.toString());
        t.putBoolean("dragon", this.dragon);
        ListTag list = new ListTag();
        for (Member m : this.members) {
            list.add(m.save());
        }
        t.put("members", list);
        CompoundTag strict = new CompoundTag();
        this.severities.forEach((id, v) -> strict.putString(id.toString(), v.id));
        t.put("severities", strict);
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

    /** Who still has hearts. */
    public List<Member> alive() {
        return this.members.stream().filter(m -> !m.out).toList();
    }

    public boolean running() {
        return this.phase == Phase.RUNNING && !this.paused;
    }
}
