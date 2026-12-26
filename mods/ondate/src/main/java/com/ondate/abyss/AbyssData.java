package com.ondate.abyss;

import com.mojang.serialization.Codec;
import com.ondate.Ondate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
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

/** The dive, one for the world (saved on the overworld): where the house is, how deep, its cracks, its air, who is in it. */
public final class AbyssData extends SavedData {
    public static final Codec<AbyssData> CODEC = CompoundTag.CODEC.xmap(AbyssData::new, AbyssData::save);
    public static final SavedDataType<AbyssData> TYPE = new SavedDataType<>(Ondate.id("abisso"), AbyssData::new, CODEC, null);

    /** A platform on the surface, with the ground that was there before it. */
    public record Platform(ResourceKey<Level> dimension, BlockPos origin, int width, int height, CompoundTag terrain) {
    }

    /** A block cracked by the pressure or by a monster: 0 = just a scratch, 1 = it gives way. */
    public static final class Crack {
        public final BlockPos pos;
        public float progress;

        public Crack(BlockPos pos, float progress) {
            this.pos = pos.immutable();
            this.progress = progress;
        }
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

    public AbyssPhase phase = AbyssPhase.IDLE;
    public boolean paused;
    public int gameId;
    public String scenario = "";
    /** The place where the house was built, and where it is in the deep (the platform's lowest corner). */
    public ResourceKey<Level> surface = Level.OVERWORLD;
    public BlockPos top = BlockPos.ZERO;
    public BlockPos deep = BlockPos.ZERO;
    public int width;
    public int height;
    /** The stop where the house is, or is going to: the stages, then the boss's (if there is one), then the bottom. */
    public int stop;
    public long remaining;
    public long total;
    public long elapsed;
    /** Metres. */
    public double depth;
    public double from;
    public double to;
    /** Ticks of air left. */
    public double air;
    /** Ticks the dive has waited for the house to be closed. */
    public int waited;
    /** The rooms of the house: one bit for each cell of the box where there was air inside. */
    public long[] inside = new long[0];
    public final Map<BlockPos, Crack> cracks = new LinkedHashMap<>();
    public int[] spawned = new int[0];
    public int[] failed = new int[0];
    public @Nullable UUID boss;
    public boolean bossOut;
    public boolean bossBeaten;
    public int extra;
    public int reached;
    public final Map<UUID, Member> members = new LinkedHashMap<>();
    public final List<Platform> platforms = new ArrayList<>();

    public AbyssData() {
    }

    private AbyssData(CompoundTag t) {
        this.phase = AbyssPhase.byId(t.getIntOr("phase", 0));
        this.paused = t.getBooleanOr("paused", false);
        this.gameId = t.getIntOr("game_id", 0);
        this.scenario = t.getStringOr("scenario", "");
        this.surface = dim(t.getStringOr("surface", "minecraft:overworld"));
        this.top = BlockPos.of(t.getLongOr("top", 0L));
        this.deep = BlockPos.of(t.getLongOr("deep", 0L));
        this.width = t.getIntOr("width", 15);
        this.height = t.getIntOr("height", 9);
        this.stop = t.getIntOr("stop", 0);
        this.remaining = t.getLongOr("remaining", 0L);
        this.total = t.getLongOr("total", 0L);
        this.elapsed = t.getLongOr("elapsed", 0L);
        this.depth = t.getDoubleOr("depth", 0.0);
        this.from = t.getDoubleOr("from", 0.0);
        this.to = t.getDoubleOr("to", 0.0);
        this.air = t.getDoubleOr("air", 0.0);
        this.waited = t.getIntOr("waited", 0);
        this.inside = t.getLongArray("inside").orElse(new long[0]);
        for (Tag e : t.getListOrEmpty("cracks")) {
            if (e instanceof CompoundTag c) {
                BlockPos pos = BlockPos.of(c.getLongOr("pos", 0L));
                this.cracks.put(pos, new Crack(pos, c.getFloatOr("progress", 0.0F)));
            }
        }
        this.spawned = t.getIntArray("spawned").orElse(new int[0]);
        this.failed = t.getIntArray("failed").orElse(new int[0]);
        this.boss = uuid(t.getStringOr("boss", ""));
        this.bossOut = t.getBooleanOr("boss_out", false);
        this.bossBeaten = t.getBooleanOr("boss_beaten", false);
        this.extra = t.getIntOr("extra", 0);
        this.reached = t.getIntOr("reached", 0);
        for (Tag e : t.getListOrEmpty("members")) {
            if (e instanceof CompoundTag m) {
                UUID id = uuid(m.getStringOr("id", ""));
                if (id != null) {
                    this.members.put(id, new Member(m.getStringOr("name", "?"), GameType.byId(m.getIntOr("mode", 0)), m.getBooleanOr("out", false)));
                }
            }
        }
        for (Tag e : t.getListOrEmpty("platforms")) {
            if (e instanceof CompoundTag p) {
                this.platforms.add(new Platform(dim(p.getStringOr("dimension", "minecraft:overworld")), BlockPos.of(p.getLongOr("origin", 0L)),
                        p.getIntOr("width", 15), p.getIntOr("height", 9), p.getCompoundOrEmpty("terrain")));
            }
        }
    }

    private CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putInt("phase", this.phase.ordinal());
        t.putBoolean("paused", this.paused);
        t.putInt("game_id", this.gameId);
        t.putString("scenario", this.scenario);
        t.putString("surface", this.surface.identifier().toString());
        t.putLong("top", this.top.asLong());
        t.putLong("deep", this.deep.asLong());
        t.putInt("width", this.width);
        t.putInt("height", this.height);
        t.putInt("stop", this.stop);
        t.putLong("remaining", this.remaining);
        t.putLong("total", this.total);
        t.putLong("elapsed", this.elapsed);
        t.putDouble("depth", this.depth);
        t.putDouble("from", this.from);
        t.putDouble("to", this.to);
        t.putDouble("air", this.air);
        t.putInt("waited", this.waited);
        t.putLongArray("inside", this.inside.clone());
        ListTag cracks = new ListTag();
        for (Crack c : this.cracks.values()) {
            CompoundTag x = new CompoundTag();
            x.putLong("pos", c.pos.asLong());
            x.putFloat("progress", c.progress);
            cracks.add(x);
        }
        t.put("cracks", cracks);
        t.putIntArray("spawned", this.spawned.clone());
        t.putIntArray("failed", this.failed.clone());
        t.putString("boss", this.boss == null ? "" : this.boss.toString());
        t.putBoolean("boss_out", this.bossOut);
        t.putBoolean("boss_beaten", this.bossBeaten);
        t.putInt("extra", this.extra);
        t.putInt("reached", this.reached);
        ListTag members = new ListTag();
        for (Map.Entry<UUID, Member> e : this.members.entrySet()) {
            CompoundTag m = new CompoundTag();
            m.putString("id", e.getKey().toString());
            m.putString("name", e.getValue().name);
            m.putInt("mode", e.getValue().mode.getId());
            m.putBoolean("out", e.getValue().out);
            members.add(m);
        }
        t.put("members", members);
        ListTag platforms = new ListTag();
        for (Platform p : this.platforms) {
            CompoundTag x = new CompoundTag();
            x.putString("dimension", p.dimension().identifier().toString());
            x.putLong("origin", p.origin().asLong());
            x.putInt("width", p.width());
            x.putInt("height", p.height());
            x.put("terrain", p.terrain());
            platforms.add(x);
        }
        t.put("platforms", platforms);
        return t;
    }

    private static ResourceKey<Level> dim(String s) {
        Identifier id = Identifier.tryParse(s);
        return id == null ? Level.OVERWORLD : ResourceKey.create(Registries.DIMENSION, id);
    }

    private static @Nullable UUID uuid(String s) {
        try {
            return s.isEmpty() ? null : UUID.fromString(s);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    public static AbyssData get(MinecraftServer server) {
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

    /** The platform's lowest corner, wherever the house is now. */
    public BlockPos origin() {
        return this.phase.deep() ? this.deep : this.top;
    }
}
