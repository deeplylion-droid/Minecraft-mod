package com.catena.game;

import com.catena.Catena;
import com.catena.mishap.Mishap;
import com.mojang.serialization.Codec;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import org.jspecify.annotations.Nullable;

/**
 * The race, one for the world (saved on the overworld): the couples and how far they are, the mishap in course. It is
 * here and only here: the clients are told, never asked.
 */
public final class MatchData extends SavedData {
    public static final Codec<MatchData> CODEC = CompoundTag.CODEC.xmap(MatchData::new, MatchData::save);
    public static final SavedDataType<MatchData> TYPE = new SavedDataType<>(Catena.id("gara"), MatchData::new, CODEC, null);

    public enum Phase {
        /** Nobody is chained. */
        IDLE,
        /** The couples are being drawn on everybody's screen. */
        DRAW,
        RUNNING,
        /** The dragon is dead: the winners are free, the others still chained. */
        FINISHED;

        public static Phase byId(int i) {
            return i >= 0 && i < values().length ? values()[i] : IDLE;
        }
    }

    /** Where somebody was before being taken elsewhere (the pile). */
    public record Place(String level, double x, double y, double z, float yaw, float pitch) {
    }

    public Phase phase = Phase.IDLE;
    public boolean paused;
    /** The length set by command (0 = the file's). */
    public double length;
    /** Ticks of the race (not in pause). */
    public long elapsed;
    /** Ticks left of the draw. */
    public int draw;
    /** Who started the race: he is told when something in the file is wrong. */
    public @Nullable UUID starter;
    public final List<Couple> couples = new ArrayList<>();
    /** Couples put together before the start: names by id, in order. */
    public final List<Map<UUID, String>> prepared = new ArrayList<>();
    /** Somebody opened the End portal: nobody else needs the eyes any more. */
    public boolean endOpen;

    // ---- the mishap
    /** {@link Mishap} in course, or -1. */
    public int mishap = -1;
    /** Ticks before it starts (the roulette is spinning), then ticks left. */
    public int spin;
    public int mishapLeft;
    public int mishapTotal;
    /** Ticks to the next one. */
    public int nextMishap;
    /** The ones still to come out before starting again. */
    public final List<Integer> bag = new ArrayList<>();
    /** Chains different from the couples' (swap, pile): each list is a chain. */
    public final List<List<UUID>> chains = new ArrayList<>();
    /** Who drags the ball, who needs the toilet (and how far he is, 0-100). */
    public final Set<UUID> balls = new LinkedHashSet<>();
    public final Map<UUID, Integer> needs = new LinkedHashMap<>();
    /** Where everybody was before the pile. */
    public final Map<UUID, Place> back = new LinkedHashMap<>();
    /** Who came too late and only watches: his game mode comes back when the race is closed. */
    public final Map<UUID, GameType> watchers = new LinkedHashMap<>();

    public MatchData() {
    }

    public static MatchData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    private MatchData(CompoundTag t) {
        this.phase = Phase.byId(t.getIntOr("phase", 0));
        this.paused = t.getBooleanOr("paused", false);
        this.length = t.getDoubleOr("length", 0.0);
        this.elapsed = t.getLongOr("elapsed", 0L);
        this.draw = t.getIntOr("draw", 0);
        this.starter = uuid(t.getStringOr("starter", ""));
        this.endOpen = t.getBooleanOr("end_open", false);
        for (Tag e : t.getListOrEmpty("couples")) {
            if (e instanceof CompoundTag c) {
                this.couples.add(new Couple(c));
            }
        }
        for (Tag e : t.getListOrEmpty("prepared")) {
            if (e instanceof CompoundTag c) {
                Map<UUID, String> one = new LinkedHashMap<>();
                for (Tag m : c.getListOrEmpty("members")) {
                    if (m instanceof CompoundTag mm) {
                        UUID id = uuid(mm.getStringOr("id", ""));
                        if (id != null) {
                            one.put(id, mm.getStringOr("name", "?"));
                        }
                    }
                }
                if (one.size() > 1) {
                    this.prepared.add(one);
                }
            }
        }
        this.mishap = t.getIntOr("mishap", -1);
        this.spin = t.getIntOr("spin", 0);
        this.mishapLeft = t.getIntOr("mishap_left", 0);
        this.mishapTotal = t.getIntOr("mishap_total", 0);
        this.nextMishap = t.getIntOr("next_mishap", 0);
        for (int i : t.getIntArray("bag").orElse(new int[0])) {
            this.bag.add(i);
        }
        for (Tag e : t.getListOrEmpty("chains")) {
            if (e instanceof ListTag l) {
                List<UUID> chain = new ArrayList<>();
                for (Tag s : l) {
                    UUID id = uuid(s.asString().orElse(""));
                    if (id != null) {
                        chain.add(id);
                    }
                }
                this.chains.add(chain);
            }
        }
        for (Tag s : t.getListOrEmpty("balls")) {
            UUID id = uuid(s.asString().orElse(""));
            if (id != null) {
                this.balls.add(id);
            }
        }
        for (Tag e : t.getListOrEmpty("needs")) {
            if (e instanceof CompoundTag n) {
                UUID id = uuid(n.getStringOr("id", ""));
                if (id != null) {
                    this.needs.put(id, n.getIntOr("done", 0));
                }
            }
        }
        for (Tag e : t.getListOrEmpty("back")) {
            if (e instanceof CompoundTag p) {
                UUID id = uuid(p.getStringOr("id", ""));
                if (id != null) {
                    this.back.put(id, new Place(p.getStringOr("level", "minecraft:overworld"), p.getDoubleOr("x", 0.0), p.getDoubleOr("y", 80.0),
                            p.getDoubleOr("z", 0.0), p.getFloatOr("yaw", 0.0F), p.getFloatOr("pitch", 0.0F)));
                }
            }
        }
        for (Tag e : t.getListOrEmpty("watchers")) {
            if (e instanceof CompoundTag w) {
                UUID id = uuid(w.getStringOr("id", ""));
                if (id != null) {
                    this.watchers.put(id, GameType.byId(w.getIntOr("mode", 0)));
                }
            }
        }
    }

    private CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putInt("phase", this.phase.ordinal());
        t.putBoolean("paused", this.paused);
        t.putDouble("length", this.length);
        t.putLong("elapsed", this.elapsed);
        t.putInt("draw", this.draw);
        t.putString("starter", this.starter == null ? "" : this.starter.toString());
        t.putBoolean("end_open", this.endOpen);
        ListTag cs = new ListTag();
        for (Couple c : this.couples) {
            cs.add(c.save());
        }
        t.put("couples", cs);
        ListTag pr = new ListTag();
        for (Map<UUID, String> one : this.prepared) {
            CompoundTag c = new CompoundTag();
            ListTag ms = new ListTag();
            one.forEach((id, name) -> {
                CompoundTag m = new CompoundTag();
                m.putString("id", id.toString());
                m.putString("name", name);
                ms.add(m);
            });
            c.put("members", ms);
            pr.add(c);
        }
        t.put("prepared", pr);
        t.putInt("mishap", this.mishap);
        t.putInt("spin", this.spin);
        t.putInt("mishap_left", this.mishapLeft);
        t.putInt("mishap_total", this.mishapTotal);
        t.putInt("next_mishap", this.nextMishap);
        t.putIntArray("bag", this.bag.stream().mapToInt(Integer::intValue).toArray());
        ListTag ch = new ListTag();
        for (List<UUID> chain : this.chains) {
            ch.add(strings(chain));
        }
        t.put("chains", ch);
        t.put("balls", strings(this.balls));
        ListTag ne = new ListTag();
        this.needs.forEach((id, done) -> {
            CompoundTag n = new CompoundTag();
            n.putString("id", id.toString());
            n.putInt("done", done);
            ne.add(n);
        });
        t.put("needs", ne);
        ListTag ba = new ListTag();
        this.back.forEach((id, p) -> {
            CompoundTag b = new CompoundTag();
            b.putString("id", id.toString());
            b.putString("level", p.level());
            b.putDouble("x", p.x());
            b.putDouble("y", p.y());
            b.putDouble("z", p.z());
            b.putFloat("yaw", p.yaw());
            b.putFloat("pitch", p.pitch());
            ba.add(b);
        });
        t.put("back", ba);
        ListTag wa = new ListTag();
        this.watchers.forEach((id, mode) -> {
            CompoundTag w = new CompoundTag();
            w.putString("id", id.toString());
            w.putInt("mode", mode.getId());
            wa.add(w);
        });
        t.put("watchers", wa);
        return t;
    }

    private static ListTag strings(Iterable<UUID> ids) {
        ListTag l = new ListTag();
        for (UUID id : ids) {
            l.add(StringTag.valueOf(id.toString()));
        }
        return l;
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

    /** The chains are on. */
    public boolean chained() {
        return (this.phase == Phase.RUNNING || this.phase == Phase.FINISHED) && !this.paused;
    }

    public boolean running() {
        return this.phase == Phase.RUNNING;
    }

    /** The mishap that is having its effect now (not the one still spinning). */
    public @Nullable Mishap active() {
        return this.spin > 0 ? null : Mishap.byOrdinal(this.mishap);
    }

    public @Nullable Couple coupleOf(UUID player) {
        for (Couple c : this.couples) {
            if (c.has(player)) {
                return c;
            }
        }
        return null;
    }

    public @Nullable Member member(UUID player) {
        Couple c = this.coupleOf(player);
        return c == null ? null : c.member(player);
    }
}
