package com.ondate.game;

import com.mojang.serialization.Codec;
import com.ondate.Ondate;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import org.jspecify.annotations.Nullable;

/**
 * The game, one for the world (saved on the overworld): phase and timers, where the bunker is, which wave,
 * how many of each group came out, who directs and who plays (with the game mode to give back at the end).
 */
public final class GameData extends SavedData {
    public static final Codec<GameData> CODEC = CompoundTag.CODEC.xmap(GameData::new, GameData::save);
    public static final SavedDataType<GameData> TYPE = new SavedDataType<>(Ondate.id("partita"), GameData::new, CODEC, null);

    public Phase phase = Phase.IDLE;
    /** The director's pause: timers, spawns and mobs are frozen. */
    public boolean paused;
    /** Increases at every game: the mobs carry it in a tag. */
    public int gameId;
    /** The scenario of the game being played (or the last one). */
    public String scenario = "";
    /** The director's choice for the next game (empty = the preferred one). */
    public String selected = "";
    /** The director's minutes for the next preparation. */
    public int minutes = 5;
    /** 0-based index of the current (or coming) wave; equal to the number of waves for the boss. */
    public int wave;
    /** Ticks left in a phase that counts down. */
    public long remaining;
    /** Ticks of the whole countdown (for the bar). */
    public long total;
    /** Ticks since the wave (or the boss) came. */
    public long elapsed;
    /** How many of each group of the current wave (or of the boss's escort) came out. */
    public int[] spawned = new int[0];
    /** Failed tries to place each group (it is given up after a while). */
    public int[] failed = new int[0];
    public boolean bossOut;
    public @Nullable UUID boss;
    /** Where the boss was last seen (0 = never): it counts as gone only if that place is loaded and it is not there. */
    public long bossSeen;
    public BlockPos centre = BlockPos.ZERO;
    public ResourceKey<Level> dimension = Level.OVERWORLD;
    /** True once a centre was chosen (by the preparation or by "centro"). */
    public boolean hasCentre;
    /** True if the director fixed the centre before the preparation (the preparation does not move it then). */
    public boolean centreFixed;
    public @Nullable UUID director;
    public String directorName = "";
    /** The players of the game, in order of arrival. */
    public final Map<UUID, Member> members = new LinkedHashMap<>();
    /** The furthest wave reached (1-based, for the end titles). */
    public int reached;
    public int kills;
    /** Players beyond the scenario's base number when the wave (or the boss) came: the groups grow with them. */
    public int extra;

    public GameData() {
    }

    public static final class Member {
        public String name;
        public GameType mode;
        public boolean out;

        public Member(String name, GameType mode, boolean out) {
            this.name = name;
            this.mode = mode;
            this.out = out;
        }
    }

    private GameData(CompoundTag t) {
        this.phase = Phase.byId(t.getIntOr("phase", 0));
        this.paused = t.getBooleanOr("paused", false);
        this.gameId = t.getIntOr("game_id", 0);
        this.scenario = t.getStringOr("scenario", "");
        this.selected = t.getStringOr("selected", "");
        this.minutes = t.getIntOr("minutes", 5);
        this.wave = t.getIntOr("wave", 0);
        this.remaining = t.getLongOr("remaining", 0L);
        this.total = t.getLongOr("total", 0L);
        this.elapsed = t.getLongOr("elapsed", 0L);
        this.spawned = t.getIntArray("spawned").orElse(new int[0]);
        this.failed = t.getIntArray("failed").orElse(new int[0]);
        this.bossOut = t.getBooleanOr("boss_out", false);
        this.boss = uuid(t.getStringOr("boss", ""));
        this.bossSeen = t.getLongOr("boss_seen", 0L);
        this.centre = BlockPos.of(t.getLongOr("centre", 0L));
        Identifier dim = Identifier.tryParse(t.getStringOr("dimension", "minecraft:overworld"));
        this.dimension = dim == null ? Level.OVERWORLD : ResourceKey.create(Registries.DIMENSION, dim);
        this.hasCentre = t.getBooleanOr("has_centre", false);
        this.centreFixed = t.getBooleanOr("centre_fixed", false);
        this.director = uuid(t.getStringOr("director", ""));
        this.directorName = t.getStringOr("director_name", "");
        for (Tag e : t.getListOrEmpty("members")) {
            if (e instanceof CompoundTag m) {
                UUID id = uuid(m.getStringOr("id", ""));
                if (id != null) {
                    GameType mode = GameType.byId(m.getIntOr("mode", 0));
                    this.members.put(id, new Member(m.getStringOr("name", "?"), mode, m.getBooleanOr("out", false)));
                }
            }
        }
        this.reached = t.getIntOr("reached", 0);
        this.kills = t.getIntOr("kills", 0);
        this.extra = t.getIntOr("extra", 0);
    }

    private CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putInt("phase", this.phase.ordinal());
        t.putBoolean("paused", this.paused);
        t.putInt("game_id", this.gameId);
        t.putString("scenario", this.scenario);
        t.putString("selected", this.selected);
        t.putInt("minutes", this.minutes);
        t.putInt("wave", this.wave);
        t.putLong("remaining", this.remaining);
        t.putLong("total", this.total);
        t.putLong("elapsed", this.elapsed);
        t.putIntArray("spawned", this.spawned.clone());
        t.putIntArray("failed", this.failed.clone());
        t.putBoolean("boss_out", this.bossOut);
        t.putString("boss", this.boss == null ? "" : this.boss.toString());
        t.putLong("boss_seen", this.bossSeen);
        t.putLong("centre", this.centre.asLong());
        t.putString("dimension", this.dimension.identifier().toString());
        t.putBoolean("has_centre", this.hasCentre);
        t.putBoolean("centre_fixed", this.centreFixed);
        t.putString("director", this.director == null ? "" : this.director.toString());
        t.putString("director_name", this.directorName);
        ListTag list = new ListTag();
        for (Map.Entry<UUID, Member> e : this.members.entrySet()) {
            CompoundTag m = new CompoundTag();
            m.putString("id", e.getKey().toString());
            m.putString("name", e.getValue().name);
            m.putInt("mode", e.getValue().mode.getId());
            m.putBoolean("out", e.getValue().out);
            list.add(m);
        }
        t.put("members", list);
        t.putInt("extra", this.extra);
        t.putInt("reached", this.reached);
        t.putInt("kills", this.kills);
        return t;
    }

    private static @Nullable UUID uuid(String s) {
        if (s.isEmpty()) {
            return null;
        }
        try {
            return UUID.fromString(s);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    public static GameData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    public void changed() {
        this.setDirty();
    }

    public int alive() {
        int n = 0;
        for (Member m : this.members.values()) {
            if (!m.out) {
                n++;
            }
        }
        return n;
    }

    public boolean isOut(UUID id) {
        Member m = this.members.get(id);
        return m != null && m.out;
    }
}
