package com.letale.run;

import com.letale.Letale;
import com.mojang.serialization.Codec;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/**
 * The attempts of the world (one for the whole group, saved on the overworld): which attempt is in
 * course and since when, in which zone of the world, the record, the deaths and who died of what.
 */
public final class Run extends SavedData {
    public static final Codec<Run> CODEC = CompoundTag.CODEC.xmap(Run::new, Run::save);
    public static final SavedDataType<Run> TYPE = new SavedDataType<>(Letale.id("run"), Run::new, CODEC, null);

    public enum Phase {
        /** Nobody played yet: the first player who arrives wakes up and the first attempt starts. */
        NEW,
        PLAYING,
        /** Somebody died: the cinematic, then everybody starts again. */
        DYING,
        /** The dragon is dead: no more starting again. */
        WON;

        public static Phase byId(int id) {
            Phase[] all = values();
            return id >= 0 && id < all.length ? all[id] : NEW;
        }
    }

    public record Death(int attempt, String victim, String cause, long ticks) {
    }

    public int attempt = 1;
    public Phase phase = Phase.NEW;
    public long phaseStart;
    /** Game time this attempt's clock started (the end of the wake up), -1 if not yet. */
    public long runStart = -1;
    public int zone;
    /** Where zone 0 is (the first spawn of the world): the other zones go round it. */
    public long originX;
    public long originZ;
    public boolean originSet;
    /** The longest attempt so far (ticks). */
    public long best;
    public int deaths;
    public long wonTicks;
    /** The attempt the End was put back for (dragon healed, crystals back). */
    public int endAttempt;
    /** The blood moon lasts until this game time (0 = none). */
    public long bloodUntil;
    public final List<Death> history = new ArrayList<>();

    public Run() {
    }

    private Run(CompoundTag t) {
        this.attempt = Math.max(1, t.getIntOr("attempt", 1));
        this.phase = Phase.byId(t.getIntOr("phase", 0));
        this.phaseStart = t.getLongOr("phase_start", 0);
        this.runStart = t.getLongOr("run_start", -1);
        this.zone = t.getIntOr("zone", 0);
        this.originX = t.getLongOr("origin_x", 0);
        this.originZ = t.getLongOr("origin_z", 0);
        this.originSet = t.getBooleanOr("origin_set", false);
        this.best = t.getLongOr("best", 0);
        this.deaths = t.getIntOr("deaths", 0);
        this.wonTicks = t.getLongOr("won_ticks", 0);
        this.endAttempt = t.getIntOr("end_attempt", 0);
        this.bloodUntil = t.getLongOr("blood_until", 0);
        for (Tag e : t.getListOrEmpty("history")) {
            if (e instanceof CompoundTag d) {
                this.history.add(new Death(d.getIntOr("attempt", 0), d.getStringOr("victim", "?"), d.getStringOr("cause", ""),
                        d.getLongOr("ticks", 0)));
            }
        }
        // a server stopped during the cinematic starts the next attempt as soon as it is back
        if (this.phase == Phase.DYING) {
            this.phaseStart = Long.MIN_VALUE / 4;
        }
    }

    private CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putInt("attempt", this.attempt);
        t.putInt("phase", this.phase.ordinal());
        t.putLong("phase_start", this.phaseStart);
        t.putLong("run_start", this.runStart);
        t.putInt("zone", this.zone);
        t.putLong("origin_x", this.originX);
        t.putLong("origin_z", this.originZ);
        t.putBoolean("origin_set", this.originSet);
        t.putLong("best", this.best);
        t.putInt("deaths", this.deaths);
        t.putLong("won_ticks", this.wonTicks);
        t.putInt("end_attempt", this.endAttempt);
        t.putLong("blood_until", this.bloodUntil);
        ListTag list = new ListTag();
        for (Death d : this.history) {
            CompoundTag e = new CompoundTag();
            e.putInt("attempt", d.attempt());
            e.putString("victim", d.victim());
            e.putString("cause", d.cause());
            e.putLong("ticks", d.ticks());
            list.add(e);
        }
        t.put("history", list);
        return t;
    }

    public static Run get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    public void changed() {
        this.setDirty();
    }

    /** Ticks this attempt has lasted (0 before the clock starts). */
    public long elapsed(long now) {
        if (this.phase == Phase.WON) {
            return this.wonTicks;
        }
        return this.runStart < 0 ? 0 : Math.max(0, now - this.runStart);
    }

    public void remember(Death death) {
        this.history.add(death);
        while (this.history.size() > 40) {
            this.history.remove(0);
        }
    }
}
