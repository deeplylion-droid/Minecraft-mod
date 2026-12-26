package com.troll.arena;

import com.mojang.serialization.Codec;
import com.troll.Troll;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import org.jspecify.annotations.Nullable;

/**
 * The arena, one for the world (saved on the overworld): where its 16x16 square is in every dimension, the borders
 * and the spawn as they were before, the water the mod put, the rooms it built.
 */
public final class ArenaData extends SavedData {
    public static final Codec<ArenaData> CODEC = CompoundTag.CODEC.xmap(ArenaData::new, ArenaData::save);
    public static final SavedDataType<ArenaData> TYPE = new SavedDataType<>(Troll.id("arena"), ArenaData::new, CODEC, null);
    public static final int SIZE = 16;
    public static final long NONE = Long.MIN_VALUE;

    /** The square of a dimension: its lowest corner, and the world border that was there before. */
    public record Square(int minX, int minZ, double borderX, double borderZ, double borderSize, double damage, double safe, int warning) {
        public boolean has(double x, double z) {
            return x >= this.minX && x < this.minX + SIZE && z >= this.minZ && z < this.minZ + SIZE;
        }

        public double midX() {
            return this.minX + SIZE / 2.0;
        }

        public double midZ() {
            return this.minZ + SIZE / 2.0;
        }
    }

    public boolean on;
    public final Map<ResourceKey<Level>, Square> squares = new LinkedHashMap<>();
    /** The overworld is (or is being) filled: up to this height, and how far the water got. */
    public boolean water;
    public int waterTop;
    public int waterAt;
    public int waterFrom;
    /** What the mod filled, a bit per block (x + z*16 + (y - {@link #waterFrom}) * 256): taken away at the end. */
    public long[] filled = new long[0];
    /** The world's spawn before, and where the arena starts. */
    public long oldSpawn = NONE;
    public float oldYaw;
    public String oldSpawnLevel = "";
    public long start = NONE;
    /** The rooms built for finishing the game (saved also after the arena is over: they stay). */
    public final Map<Long, Long> endPortals = new HashMap<>();
    public final Map<Long, Long> blazeRooms = new HashMap<>();
    public final Map<Long, Long> chests = new HashMap<>();
    /** The water is going down (after /chunk ferma or asciuga). */
    public boolean draining;
    /** The bars around the End's crystals are gone. */
    public boolean cagesOpen;
    /** The Nether's room still has to be built (its chunk was not there yet). */
    public boolean wantBlaze;

    public ArenaData() {
    }

    public static ArenaData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    public @Nullable Square square(Level level) {
        return this.on || this.draining ? this.squares.get(level.dimension()) : null;
    }

    public void changed() {
        this.setDirty();
    }

    /** The key of an arena chunk, to remember its rooms. */
    public static long key(Square s) {
        return ((long) s.minX << 32) ^ (s.minZ & 0xFFFFFFFFL);
    }

    // ------------------------------------------------------------------ the water put by the mod

    private int bit(BlockPos pos, Square s) {
        int x = pos.getX() - s.minX;
        int z = pos.getZ() - s.minZ;
        int y = pos.getY() - this.waterFrom;
        return x < 0 || z < 0 || x >= SIZE || z >= SIZE || y < 0 ? -1 : x + z * SIZE + y * SIZE * SIZE;
    }

    /** Did the mod fill this block? */
    public boolean marked(BlockPos pos, Square s) {
        int b = this.bit(pos, s);
        return b >= 0 && b >> 6 < this.filled.length && (this.filled[b >> 6] & 1L << (b & 63)) != 0L;
    }

    /** Is there anything the mod filled? */
    public boolean anyFilled() {
        for (long l : this.filled) {
            if (l != 0L) {
                return true;
            }
        }
        return false;
    }

    public void mark(BlockPos pos, Square s) {
        int b = this.bit(pos, s);
        if (b < 0) {
            return;
        }
        if (b >> 6 >= this.filled.length) {
            long[] more = new long[Mth.positiveCeilDiv(b + 1, 64) + 64];
            System.arraycopy(this.filled, 0, more, 0, this.filled.length);
            this.filled = more;
        }
        this.filled[b >> 6] |= 1L << (b & 63);
    }

    // ------------------------------------------------------------------ saving

    private ArenaData(CompoundTag t) {
        this.on = t.getBooleanOr("on", false);
        CompoundTag squares = t.getCompoundOrEmpty("squares");
        for (String k : squares.keySet()) {
            Identifier id = Identifier.tryParse(k);
            CompoundTag s = squares.getCompoundOrEmpty(k);
            if (id != null) {
                this.squares.put(ResourceKey.create(Registries.DIMENSION, id), new Square(s.getIntOr("x", 0), s.getIntOr("z", 0), s.getDoubleOr("bx", 0.0),
                        s.getDoubleOr("bz", 0.0), s.getDoubleOr("bs", 5.9999968E7), s.getDoubleOr("dmg", 0.2), s.getDoubleOr("safe", 5.0), s.getIntOr("warn", 5)));
            }
        }
        this.water = t.getBooleanOr("water", false);
        this.waterTop = t.getIntOr("water_top", 0);
        this.waterAt = t.getIntOr("water_at", 0);
        this.waterFrom = t.getIntOr("water_from", 0);
        this.filled = t.getLongArray("filled").orElse(new long[0]);
        this.oldSpawn = t.getLongOr("old_spawn", NONE);
        this.oldYaw = t.getFloatOr("old_yaw", 0.0F);
        this.oldSpawnLevel = t.getStringOr("old_spawn_level", "");
        this.start = t.getLongOr("start", NONE);
        read(t.getCompoundOrEmpty("end_portals"), this.endPortals);
        read(t.getCompoundOrEmpty("blaze_rooms"), this.blazeRooms);
        read(t.getCompoundOrEmpty("chests"), this.chests);
        this.draining = t.getBooleanOr("draining", false);
        this.cagesOpen = t.getBooleanOr("cages_open", false);
        this.wantBlaze = t.getBooleanOr("want_blaze", false);
    }

    private static void read(CompoundTag t, Map<Long, Long> into) {
        for (String k : t.keySet()) {
            try {
                into.put(Long.parseLong(k), t.getLongOr(k, NONE));
            } catch (NumberFormatException ignored) {
            }
        }
    }

    private static CompoundTag write(Map<Long, Long> from) {
        CompoundTag t = new CompoundTag();
        from.forEach((k, v) -> t.putLong(Long.toString(k), v));
        return t;
    }

    private CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putBoolean("on", this.on);
        CompoundTag squares = new CompoundTag();
        this.squares.forEach((k, s) -> {
            CompoundTag c = new CompoundTag();
            c.putInt("x", s.minX);
            c.putInt("z", s.minZ);
            c.putDouble("bx", s.borderX);
            c.putDouble("bz", s.borderZ);
            c.putDouble("bs", s.borderSize);
            c.putDouble("dmg", s.damage);
            c.putDouble("safe", s.safe);
            c.putInt("warn", s.warning);
            squares.put(k.identifier().toString(), c);
        });
        t.put("squares", squares);
        t.putBoolean("water", this.water);
        t.putInt("water_top", this.waterTop);
        t.putInt("water_at", this.waterAt);
        t.putInt("water_from", this.waterFrom);
        t.putLongArray("filled", this.filled);
        t.putLong("old_spawn", this.oldSpawn);
        t.putFloat("old_yaw", this.oldYaw);
        t.putString("old_spawn_level", this.oldSpawnLevel);
        t.putLong("start", this.start);
        t.put("end_portals", write(this.endPortals));
        t.put("blaze_rooms", write(this.blazeRooms));
        t.put("chests", write(this.chests));
        t.putBoolean("draining", this.draining);
        t.putBoolean("cages_open", this.cagesOpen);
        t.putBoolean("want_blaze", this.wantBlaze);
        return t;
    }
}
