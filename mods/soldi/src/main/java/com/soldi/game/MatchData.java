package com.soldi.game;

import com.mojang.serialization.Codec;
import com.soldi.Soldi;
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

/**
 * The match, one for the world (saved on the overworld): everybody's wallet, the tax's countdown, the running
 * event, who directs. The wallets are here and only here: the clients are told, never asked.
 */
public final class MatchData extends SavedData {
    public static final Codec<MatchData> CODEC = CompoundTag.CODEC.xmap(MatchData::new, MatchData::save);
    public static final SavedDataType<MatchData> TYPE = new SavedDataType<>(Soldi.id("partita"), MatchData::new, CODEC, null);

    public Phase phase = Phase.IDLE;
    public boolean paused;
    /** Increases at every match: the banknotes carry it, so the old ones are worth nothing. */
    public int serial;
    /** Ticks played (not in pause, with somebody online). */
    public long elapsed;
    /** Ticks to the next tax (-1 = there is no tax), and how many were taken. */
    public long taxLeft = -1;
    public int taxes;
    /** The price event in course: what the counter pays and what everything costs are multiplied. */
    public String eventId = "";
    public String eventName = "";
    public String eventIcon = "";
    public double saleFactor = 1.0;
    public double costFactor = 1.0;
    public long eventLeft;
    public long eventTotal;
    /** Ticks to the next event that starts by itself (-1 = none). */
    public long autoLeft = -1;
    public @Nullable UUID director;
    public String directorName = "";
    /** The amount on the remote for the next match (0 = the file's). */
    public int amount;
    /** The wallets, in order of arrival. */
    public final Map<UUID, Wallet> wallets = new LinkedHashMap<>();
    /** The amounts given with /soldi dai before the match (used once). */
    public final Map<UUID, Integer> starts = new LinkedHashMap<>();
    /** Who was out and offline when the match was closed: his game mode comes back when he does. */
    public final Map<UUID, GameType> restore = new LinkedHashMap<>();
    /** How many players were eliminated so far (for the final ranking). */
    public int outs;
    /** True when the match was won by killing the dragon. */
    public boolean dragon;

    public enum Phase {
        IDLE, RUNNING, FINISHED;

        public static Phase byId(int i) {
            return i >= 0 && i < values().length ? values()[i] : IDLE;
        }
    }

    public MatchData() {
    }

    public static MatchData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    private MatchData(CompoundTag t) {
        this.phase = Phase.byId(t.getIntOr("phase", 0));
        this.paused = t.getBooleanOr("paused", false);
        this.serial = t.getIntOr("serial", 0);
        this.elapsed = t.getLongOr("elapsed", 0L);
        this.taxLeft = t.getLongOr("tax_left", -1L);
        this.taxes = t.getIntOr("taxes", 0);
        this.eventId = t.getStringOr("event", "");
        this.eventName = t.getStringOr("event_name", "");
        this.eventIcon = t.getStringOr("event_icon", "");
        this.saleFactor = t.getDoubleOr("sale_factor", 1.0);
        this.costFactor = t.getDoubleOr("cost_factor", 1.0);
        this.eventLeft = t.getLongOr("event_left", 0L);
        this.eventTotal = t.getLongOr("event_total", 0L);
        this.autoLeft = t.getLongOr("auto_left", -1L);
        this.director = uuid(t.getStringOr("director", ""));
        this.directorName = t.getStringOr("director_name", "");
        this.amount = t.getIntOr("amount", 0);
        this.outs = t.getIntOr("outs", 0);
        this.dragon = t.getBooleanOr("dragon", false);
        for (Tag e : t.getListOrEmpty("wallets")) {
            if (e instanceof CompoundTag w) {
                UUID id = uuid(w.getStringOr("id", ""));
                if (id != null) {
                    this.wallets.put(id, new Wallet(id, w));
                }
            }
        }
        for (Tag e : t.getListOrEmpty("starts")) {
            if (e instanceof CompoundTag s) {
                UUID id = uuid(s.getStringOr("id", ""));
                if (id != null) {
                    this.starts.put(id, s.getIntOr("amount", 0));
                }
            }
        }
        for (Tag e : t.getListOrEmpty("restore")) {
            if (e instanceof CompoundTag s) {
                UUID id = uuid(s.getStringOr("id", ""));
                if (id != null) {
                    this.restore.put(id, GameType.byId(s.getIntOr("mode", 0)));
                }
            }
        }
    }

    private CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putInt("phase", this.phase.ordinal());
        t.putBoolean("paused", this.paused);
        t.putInt("serial", this.serial);
        t.putLong("elapsed", this.elapsed);
        t.putLong("tax_left", this.taxLeft);
        t.putInt("taxes", this.taxes);
        t.putString("event", this.eventId);
        t.putString("event_name", this.eventName);
        t.putString("event_icon", this.eventIcon);
        t.putDouble("sale_factor", this.saleFactor);
        t.putDouble("cost_factor", this.costFactor);
        t.putLong("event_left", this.eventLeft);
        t.putLong("event_total", this.eventTotal);
        t.putLong("auto_left", this.autoLeft);
        t.putString("director", this.director == null ? "" : this.director.toString());
        t.putString("director_name", this.directorName);
        t.putInt("amount", this.amount);
        t.putInt("outs", this.outs);
        t.putBoolean("dragon", this.dragon);
        ListTag list = new ListTag();
        for (Wallet w : this.wallets.values()) {
            list.add(w.save());
        }
        t.put("wallets", list);
        ListTag st = new ListTag();
        for (Map.Entry<UUID, Integer> e : this.starts.entrySet()) {
            CompoundTag s = new CompoundTag();
            s.putString("id", e.getKey().toString());
            s.putInt("amount", e.getValue());
            st.add(s);
        }
        t.put("starts", st);
        ListTag re = new ListTag();
        for (Map.Entry<UUID, GameType> e : this.restore.entrySet()) {
            CompoundTag s = new CompoundTag();
            s.putString("id", e.getKey().toString());
            s.putInt("mode", e.getValue().getId());
            re.add(s);
        }
        t.put("restore", re);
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

    public boolean running() {
        return this.phase == Phase.RUNNING;
    }

    /** How many took part (not who came too late and only watches). */
    public int players() {
        int n = 0;
        for (Wallet w : this.wallets.values()) {
            if (!w.watcher) {
                n++;
            }
        }
        return n;
    }

    /** The wallets still in the match. */
    public List<Wallet> alive() {
        List<Wallet> out = new ArrayList<>();
        for (Wallet w : this.wallets.values()) {
            if (!w.out) {
                out.add(w);
            }
        }
        return out;
    }
}
