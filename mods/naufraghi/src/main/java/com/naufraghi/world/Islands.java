package com.naufraghi.world;

import com.mojang.serialization.Codec;
import com.naufraghi.Naufraghi;
import com.naufraghi.block.ModBlocks;
import com.naufraghi.entity.ModEntities;
import com.naufraghi.entity.Seagull;
import com.naufraghi.quest.QuestBook;
import com.naufraghi.wreck.Wreck;
import com.naufraghi.wreck.WreckData;
import com.naufraghi.wreck.WreckLayout;
import com.naufraghi.wreck.WreckMask;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.features.TreeFeatures;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.MultifaceBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SkullBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.level.saveddata.maps.MapId;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The three islands off the home island, and the captain's sea chart that shows them.
 *
 * <ul>
 *   <li><b>Mangroves</b> (the nearest): mud flats, creeks and pools, a forest of mangroves, black pools of
 *   tar and the ruin of a hut on stilts.</li>
 *   <li><b>Cliffs</b>: a mesa with sheer layered walls and ledges white with the gulls' guano; a sea cave
 *   with coal and iron in its walls and, on the shingle at its back, a smashed lifeboat.</li>
 *   <li><b>Volcano</b> (the farthest): a cone of tuff and basalt with a lava lake in its crater, black
 *   tongues of old lava running into the sea as obsidian, fumaroles crusted with sulfur.</li>
 * </ul>
 *
 * <p>They are not made by the world's generator but built by code in the open sea, so that they also rise
 * in worlds made before this version. On the first start the plan (where each goes: 250-450 blocks from
 * the camp, in deep water, a third of a turn apart) is made a candidate per tick; then each island's chunks
 * are held loaded by a ticket of ours, its ground is raised from the sea floor a slice per tick (a few
 * milliseconds), then it is decorated in a few steps, its biome painted and the chunks let go. Only then is
 * the chart painted, in the background. The shapes are pure functions of the island's seed: the chart
 * draws the islands from the same numbers that built them.
 */
public final class Islands extends SavedData {
    public static final Codec<Islands> CODEC = CompoundTag.CODEC.xmap(Islands::new, Islands::save);
    public static final SavedDataType<Islands> TYPE = new SavedDataType<>(Naufraghi.id("islands"), Islands::new, CODEC, null);

    public static final ResourceKey<Biome> VOLCANO_BIOME = ResourceKey.create(Registries.BIOME, Naufraghi.id("volcano"));
    private static final ResourceKey<LootTable> LIFEBOAT_LOOT = ResourceKey.create(Registries.LOOT_TABLE, Naufraghi.id("chests/lifeboat"));
    private static final ResourceKey<LootTable> HUT_LOOT = ResourceKey.create(Registries.LOOT_TABLE, Naufraghi.id("chests/stilt_hut"));

    /** Our chunk ticket: loads (does not tick) the chunks of the island being built; never saved. */
    private static TicketType ticket;

    public enum Kind {
        MANGROVES("mangrovie", 54, 265, 1.62, 0.0),
        CLIFFS("scogliera", 38, 335, 1.5, 1.0 / 3.0),
        VOLCANO("vulcano", 48, 405, 1.62, 2.0 / 3.0),
        // since 2.1 (planned in the worlds made before too: they come after the first three, never instead)
        ATOLL("atollo", 46, 420, 1.5, 1.0 / 12.0),
        LIGHTHOUSE("faro", 26, 380, 1.7, 0.5),
        GRAVEYARD("cimitero", 44, 340, 1.45, 5.0 / 6.0),
        JUNGLE("giungla", 52, 300, 1.55, 7.0 / 36.0);

        public final String id;
        /** Where the land meets the sea (before the coast's own wobble). */
        public final int radius;
        /** From the camp. */
        public final int distance;
        /** How far out (in radii) the island's underwater skirt is built. */
        final double reach;
        /** Which way from the camp, in turns from the world's own starting angle. */
        final double turn;

        Kind(String id, int radius, int distance, double reach, double turn) {
            this.id = id;
            this.radius = radius;
            this.distance = distance;
            this.reach = reach;
            this.turn = turn;
        }

        /** Half the side of the square of columns that is built. */
        public int box() {
            return (int) Math.ceil(this.radius * this.reach) + 6;
        }

        public static @Nullable Kind byId(String id) {
            for (Kind k : values()) {
                if (k.id.equals(id)) {
                    return k;
                }
            }
            return null;
        }
    }

    static final long NO_POS = Long.MIN_VALUE;
    static final int PLANNED = 1, LOADING = 2, TERRAIN = 3, DETAILS = 4, DONE = 5;
    private static final String[] STAGE_NAMES = {"da decidere", "decisa", "carico la zona", "costruisco", "dettagli", "finita"};
    /** Time a tick may spend raising ground, and painting the chart. */
    private static final long BUILD_NS = 6_000_000L, PAINT_NS = 3_000_000L;
    /** The ground is raised without neighbour updates or on-place effects: the lava stays in its crater, the sea where it is. */
    static final int TERRAIN_FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SKIP_ON_PLACE;
    static final int DETAIL_FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    /** The chart: 1024 blocks across, 8 to a pixel, centred on the camp. */
    private static final byte CHART_SCALE = 3;
    private static final int PIXELS = 128 * 128;
    static final double TAU = Math.PI * 2.0;

    // ---------------------------------------------------------------- saved state

    /**
     * One island to raise: one of the three of the plan, or one more put somewhere by command
     * ({@code /place structure naufraghi:isola_...}, see {@link PlacedStructure}). One is built at a time.
     */
    static final class Job {
        final Kind kind;
        /** Put by command: its own seed, built at once, never waits for the players to go away. */
        final boolean extra;
        long centre = NO_POS;
        /** The shape's seed (only for the extra ones: the three of the plan take theirs from the world's). */
        long seed;
        int stage;
        /** The tar pools and the hut of the mangroves (for the chart and the teleports of the test commands). */
        final long[] tar = {NO_POS, NO_POS, NO_POS, NO_POS};
        long hut = NO_POS;
        /**
         * Since 2.1, the islands' buildings put from templates (the temple, the lighthouse, the pirates' hideout,
         * the boats of the graveyard): where each template's origin went and how it was turned
         * ({@link net.minecraft.world.level.block.Rotation#ordinal()}); {@link #NO_POS} where there is none.
         */
        final long[] sites = {NO_POS, NO_POS, NO_POS, NO_POS, NO_POS, NO_POS, NO_POS, NO_POS};
        final int[] turns = new int[8];
        /** Our ticket is on its chunks (not saved: tickets die with the server). */
        boolean held;

        Job(Kind kind, boolean extra) {
            this.kind = kind;
            this.extra = extra;
        }

        BlockPos centre() {
            return BlockPos.of(this.centre);
        }
    }

    private long home = NO_POS;
    private long seed;
    private boolean planned;
    private int planKind;
    private int planTry;
    private double planBest = -9.0;
    private long planBestAt = NO_POS;
    /** The islands of the plan, one of each {@link Kind} in its order (the first three since 2.0, the others since 2.1). */
    private final Job[] plan = planJobs();
    /** The islands put by command, in the order they were asked for. */
    private final List<Job> extras = new ArrayList<>();
    /** Where the island being built is: the column it is at, then the step of its details. */
    private int cursor;
    private int detail;
    private int chart = -1;
    private int painted;
    private boolean wreckDrawn;

    // not saved
    private int waited;
    private boolean hurry;
    private int @Nullable [] heights;
    private long lastError = Long.MIN_VALUE / 2;

    public Islands() {
    }

    private static Job[] planJobs() {
        Job[] jobs = new Job[Kind.values().length];
        for (Kind k : Kind.values()) {
            jobs[k.ordinal()] = new Job(k, false);
        }
        return jobs;
    }

    private Islands(CompoundTag t) {
        this.home = t.getLongOr("home", NO_POS);
        this.seed = t.getLongOr("seed", 0L);
        this.planned = t.getBooleanOr("planned", false);
        this.planKind = t.getIntOr("plan_kind", 0);
        this.planTry = t.getIntOr("plan_try", 0);
        this.planBest = t.getDoubleOr("plan_best", -9.0);
        this.planBestAt = t.getLongOr("plan_best_at", NO_POS);
        for (int i = 0; i < this.plan.length; i++) {
            this.plan[i].centre = t.getLongOr("centre" + i, NO_POS);
            this.plan[i].stage = t.getIntOr("stage" + i, 0);
            loadSites(this.plan[i], t.getCompoundOrEmpty("sites" + i));
        }
        if (this.planKind < this.plan.length) {
            // a world of an older version: its plan goes on with the islands it does not know yet
            this.planned = false;
        }
        this.cursor = t.getIntOr("cursor", 0);
        this.detail = t.getIntOr("detail", 0);
        this.chart = t.getIntOr("chart", -1);
        this.painted = t.getIntOr("painted", 0);
        this.wreckDrawn = t.getBooleanOr("wreck_drawn", false);
        Job mangroves = this.plan[Kind.MANGROVES.ordinal()];
        for (int i = 0; i < mangroves.tar.length; i++) {
            mangroves.tar[i] = t.getLongOr("tar" + i, NO_POS);
        }
        mangroves.hut = t.getLongOr("hut", NO_POS);
        for (CompoundTag e : t.getListOrEmpty("extras").compoundStream().toList()) {
            Kind k = Kind.byId(e.getStringOr("kind", ""));
            if (k == null) {
                continue;
            }
            Job j = new Job(k, true);
            j.centre = e.getLongOr("centre", NO_POS);
            j.seed = e.getLongOr("seed", 0L);
            j.stage = e.getIntOr("stage", PLANNED);
            for (int i = 0; i < j.tar.length; i++) {
                j.tar[i] = e.getLongOr("tar" + i, NO_POS);
            }
            j.hut = e.getLongOr("hut", NO_POS);
            loadSites(j, e.getCompoundOrEmpty("sites"));
            if (j.centre != NO_POS) {
                this.extras.add(j);
            }
        }
    }

    private CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putLong("home", this.home);
        t.putLong("seed", this.seed);
        t.putBoolean("planned", this.planned);
        t.putInt("plan_kind", this.planKind);
        t.putInt("plan_try", this.planTry);
        t.putDouble("plan_best", this.planBest);
        t.putLong("plan_best_at", this.planBestAt);
        for (int i = 0; i < this.plan.length; i++) {
            t.putLong("centre" + i, this.plan[i].centre);
            t.putInt("stage" + i, this.plan[i].stage);
            t.put("sites" + i, saveSites(this.plan[i]));
        }
        t.putInt("cursor", this.cursor);
        t.putInt("detail", this.detail);
        t.putInt("chart", this.chart);
        t.putInt("painted", this.painted);
        t.putBoolean("wreck_drawn", this.wreckDrawn);
        Job mangroves = this.plan[Kind.MANGROVES.ordinal()];
        for (int i = 0; i < mangroves.tar.length; i++) {
            t.putLong("tar" + i, mangroves.tar[i]);
        }
        t.putLong("hut", mangroves.hut);
        net.minecraft.nbt.ListTag list = new net.minecraft.nbt.ListTag();
        for (Job j : this.extras) {
            CompoundTag e = new CompoundTag();
            e.putString("kind", j.kind.id);
            e.putLong("centre", j.centre);
            e.putLong("seed", j.seed);
            e.putInt("stage", j.stage);
            for (int i = 0; i < j.tar.length; i++) {
                e.putLong("tar" + i, j.tar[i]);
            }
            e.putLong("hut", j.hut);
            e.put("sites", saveSites(j));
            list.add(e);
        }
        t.put("extras", list);
        return t;
    }

    private static void loadSites(Job j, CompoundTag t) {
        for (int i = 0; i < j.sites.length; i++) {
            j.sites[i] = t.getLongOr("site" + i, NO_POS);
            j.turns[i] = t.getIntOr("turn" + i, 0);
        }
    }

    private static CompoundTag saveSites(Job j) {
        CompoundTag t = new CompoundTag();
        for (int i = 0; i < j.sites.length; i++) {
            if (j.sites[i] != NO_POS) {
                t.putLong("site" + i, j.sites[i]);
                t.putInt("turn" + i, j.turns[i]);
            }
        }
        return t;
    }

    /** The islands of the plan first, then the ones put by command. */
    List<Job> jobs() {
        List<Job> all = new ArrayList<>(this.plan.length + this.extras.size());
        all.addAll(Arrays.asList(this.plan));
        all.addAll(this.extras);
        return all;
    }

    public static Islands get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    public static void init() {
        ticket = Registry.register(BuiltInRegistries.TICKET_TYPE, Naufraghi.id("island"), new TicketType(0L, TicketType.FLAG_LOADING));
    }

    /** True if (x, z) is on one of the islands (planned, built or put by command) or within the margin of it: the wreck keeps away. */
    public static boolean near(MinecraftServer server, double x, double z, double margin) {
        Islands d = get(server);
        for (Job j : d.jobs()) {
            if (j.centre != NO_POS && Math.hypot(x - BlockPos.getX(j.centre), z - BlockPos.getZ(j.centre)) < j.kind.radius * j.kind.reach + margin) {
                return true;
            }
        }
        return false;
    }

    /** Where the island of the plan of this kind is (null while it is not decided). */
    public @Nullable BlockPos centre(Kind k) {
        long c = this.plan[k.ordinal()].centre;
        return c == NO_POS ? null : BlockPos.of(c);
    }

    public boolean built(Kind k) {
        return this.plan[k.ordinal()].stage == DONE;
    }

    /** True where the ground is the volcano's: its heat dries a castaway out faster. */
    public static boolean onVolcano(Level level, BlockPos pos) {
        return level.getBiome(pos).is(VOLCANO_BIOME);
    }

    // ---------------------------------------------------------------- the tick

    public static void tick(ServerLevel level) {
        Islands d = get(level.getServer());
        try {
            if (!d.planned) {
                d.plan(level);
            }
            if (d.toBuild()) {
                long t0 = System.nanoTime();
                String before = d.where();
                d.build(level);
                long ms = (System.nanoTime() - t0) / 1_000_000L;
                if (ms > 250L) {
                    // a long tick while building: say which step it was, so it can be made smaller
                    Naufraghi.LOGGER.warn("Building the islands took {} ms in one tick ({})", ms, before);
                }
            } else if (d.planned) {
                d.paint(level);
            }
        } catch (RuntimeException e) {
            // the islands must never stop a server: say it (once a minute) and try again later
            long now = level.getGameTime();
            if (now - d.lastError > 1200L) {
                d.lastError = now;
                Naufraghi.LOGGER.error("Building the islands failed", e);
            }
        }
    }

    private void ensureHome(ServerLevel level) {
        if (this.home != NO_POS) {
            return;
        }
        BlockPos camp = QuestBook.get(level.getServer()).camp();
        BlockPos at = camp != null ? camp : level.getRespawnData().globalPos().pos();
        this.home = BlockPos.asLong(at.getX(), 0, at.getZ());
        this.seed = level.getSeed() * 0x9E3779B97F4A7C15L + 0x51A4D5L;
        this.setDirty();
    }

    private BlockPos home() {
        return BlockPos.of(this.home);
    }

    private long seedOf(Kind k) {
        return this.seed * 31L + (k.ordinal() + 1) * 0x632BE59BD9B4E019L;
    }

    private long seedOf(Job j) {
        return j.extra ? j.seed : this.seedOf(j.kind);
    }

    // ---------------------------------------------------------------- the plan

    private static final int[] PLAN_DIST = {0, 25, -25, 50, -50, 75, -80, -110};
    private static final int[] PLAN_ANGLE = {0, 12, -12, 24, -24, 36, -36, 50, -50};
    /** If none of those places is free: every 10 degrees, every 25 blocks from 200 to 475, six a tick. */
    private static final int EXT_ANGLES = 36;
    private static final int EXT_DISTS = 12;
    private static final int EXT_PER_TICK = 6;

    private double baseAngle(Kind k) {
        return hash01(this.seed, 3, 7) * TAU + k.turn * TAU;
    }

    /**
     * One place tried per tick round the island's own direction: the first in water deep enough wins, else
     * the best of them; if none of them is free of the other islands and the wreck, all round the camp.
     */
    private void plan(ServerLevel level) {
        this.ensureHome(level);
        if (this.planKind >= this.plan.length) {
            this.planned = true;
            this.chartMap(level);
            StringBuilder where = new StringBuilder();
            for (Job j : this.plan) {
                where.append(where.isEmpty() ? "" : ", ").append(j.centre().toShortString()).append(" (").append(j.kind.id).append(')');
            }
            Naufraghi.LOGGER.info("The islands will rise at {}", where);
            this.setDirty();
            return;
        }
        Kind k = Kind.values()[this.planKind];
        int tries = PLAN_DIST.length * PLAN_ANGLE.length;
        int all = tries + EXT_ANGLES * EXT_DISTS;
        BlockPos h = this.home();
        if (this.planTry < tries) {
            int dist = Mth.clamp(k.distance + PLAN_DIST[this.planTry / PLAN_ANGLE.length], 200, 500 - k.radius);
            double a = this.baseAngle(k) + Math.toRadians(PLAN_ANGLE[this.planTry % PLAN_ANGLE.length]);
            this.tryPlace(level, k, h, dist, a);
            this.planTry = this.planBest >= 6.0 ? all : this.planTry + 1;
        } else if (this.planBest < 0 && this.planTry < all) {
            for (int n = 0; n < EXT_PER_TICK && this.planTry < all; n++) {
                int e = this.planTry - tries;
                int dist = Mth.clamp(200 + 25 * (e / EXT_ANGLES), 200, 500 - k.radius);
                double a = this.baseAngle(k) + (e % EXT_ANGLES) * TAU / EXT_ANGLES;
                this.tryPlace(level, k, h, dist, a);
                this.planTry = this.planBest >= 6.0 ? all : this.planTry + 1;
            }
        }
        if (this.planTry >= all || this.planTry >= tries && this.planBest >= 0) {
            long at = this.planBestAt;
            if (at == NO_POS) {
                double a = this.baseAngle(k);
                at = BlockPos.asLong(h.getX() + (int) Math.round(Math.cos(a) * k.distance), 0, h.getZ() + (int) Math.round(Math.sin(a) * k.distance));
            }
            if (this.planBest < 0) {
                Naufraghi.LOGGER.warn("No free place for the {} island: it rises at {} (score {})", k.id,
                        BlockPos.of(at).toShortString(), String.format(java.util.Locale.ROOT, "%.2f", this.planBest));
            }
            this.plan[k.ordinal()].centre = at;
            this.plan[k.ordinal()].stage = PLANNED;
            this.planKind++;
            this.planTry = 0;
            this.planBest = -9.0;
            this.planBestAt = NO_POS;
        }
        this.setDirty();
    }

    private void tryPlace(ServerLevel level, Kind k, BlockPos h, int dist, double a) {
        int x = h.getX() + (int) Math.round(Math.cos(a) * dist);
        int z = h.getZ() + (int) Math.round(Math.sin(a) * dist);
        double score = this.score(level, k, x, z);
        if (score > this.planBest) {
            this.planBest = score;
            this.planBestAt = BlockPos.asLong(x, 0, z);
        }
    }

    /** Below -2 if a place is too near something, the nearer the lower (so the least bad can be chosen). */
    private static double crowded(double dist, double needed) {
        return dist < needed ? -2.0 - (needed - dist) / needed : 0.0;
    }

    /**
     * How good a place for an island: the smallest depth of the sea over and around it (at most 12), or a
     * number below 0 if some of it is land (the more land, the lower) or another island or the wreck is near.
     */
    private double score(ServerLevel level, Kind k, int x, int z) {
        BlockPos h = this.home();
        double crowd = crowded(Math.hypot(x - h.getX(), z - h.getZ()), 180);
        for (int i = 0; i < this.planKind; i++) {
            BlockPos o = this.plan[i].centre();
            crowd = Math.min(crowd, crowded(Math.hypot(x - o.getX(), z - o.getZ()), k.radius + Kind.values()[i].radius + 80));
        }
        for (Job e : this.extras) {
            crowd = Math.min(crowd, crowded(Math.hypot(x - BlockPos.getX(e.centre), z - BlockPos.getZ(e.centre)), k.radius + e.kind.radius + 80));
        }
        WreckData w = WreckData.get(level.getServer());
        if (w.placed || w.crashRot >= 0) {
            BlockPos o = w.placed ? w.origin() : BlockPos.of(w.crashAt);
            crowd = Math.min(crowd, crowded(Math.hypot(x - o.getX(), z - o.getZ()), k.radius + 100));
        }
        if (crowd < 0) {
            return crowd;
        }
        int sea = level.getSeaLevel();
        double reach = k.radius * 1.3 + 6;
        int wet = 0;
        int n = 0;
        int minDepth = 99;
        for (int ring = 0; ring <= 2; ring++) {
            int points = ring == 0 ? 1 : ring * 8;
            for (int i = 0; i < points; i++) {
                double a = i * TAU / points;
                int px = x + (int) Math.round(Math.cos(a) * reach * ring / 2.0);
                int pz = z + (int) Math.round(Math.sin(a) * reach * ring / 2.0);
                int depth = sea - 1 - floorTop(level, px, pz);
                n++;
                if (depth >= 1) {
                    wet++;
                }
                minDepth = Math.min(minDepth, depth);
            }
        }
        if (wet < n) {
            return wet / (double) n - 1.0;
        }
        return Math.min(minDepth, 12);
    }

    /** The highest solid block of the sea floor (or of the land), loaded or not. */
    static int floorTop(ServerLevel level, int x, int z) {
        if (level.getChunkSource().getChunkNow(x >> 4, z >> 4) != null) {
            return level.getHeight(Heightmap.Types.OCEAN_FLOOR, x, z) - 1;
        }
        return level.getChunkSource().getGenerator().getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, level,
                level.getChunkSource().randomState()) - 1;
    }

    // ---------------------------------------------------------------- building

    /** Lets the next island start even with somebody near its place (the test commands). */
    public void hurry() {
        this.hurry = true;
    }

    /**
     * One more island of this kind round {@code centre} ({@code /place structure naufraghi:isola_...}): its
     * own shape (the seed comes from the place), raised at once in the same slices as the others. Returns
     * false if one is already being raised there.
     */
    public boolean addExtra(ServerLevel level, Kind k, BlockPos centre) {
        this.ensureHome(level);
        for (Job j : this.extras) {
            if (j.stage != DONE && Math.hypot(BlockPos.getX(j.centre) - centre.getX(), BlockPos.getZ(j.centre) - centre.getZ()) < 8) {
                return false;
            }
        }
        Job j = new Job(k, true);
        j.centre = BlockPos.asLong(centre.getX(), 0, centre.getZ());
        j.seed = level.getSeed() * 0x9E3779B97F4A7C15L ^ BlockPos.asLong(centre.getX(), 0, centre.getZ()) * 0xC2B2AE3D27D4EB4FL
                ^ (k.ordinal() + 1) * 0x632BE59BD9B4E019L;
        j.stage = PLANNED;
        this.extras.add(j);
        this.setDirty();
        Naufraghi.LOGGER.info("An island ({}) was put at {} by command", k.id, centre.toShortString());
        return true;
    }

    /** How many islands put by command are still to rise (the command says it). */
    public int extrasWaiting() {
        int n = 0;
        for (Job j : this.extras) {
            if (j.stage != DONE) {
                n++;
            }
        }
        return n;
    }

    /** Waiting to be built or being built: the three of the plan once the plan is made, the ones put by command at once. */
    private boolean buildable(Job j) {
        return (j.extra || this.planned) && j.stage != 0 && j.stage != DONE;
    }

    private boolean toBuild() {
        for (Job j : this.jobs()) {
            if (this.buildable(j)) {
                return true;
            }
        }
        return false;
    }

    /** The island being built and its step, for the log. */
    private String where() {
        for (Job j : this.jobs()) {
            if (this.buildable(j)) {
                return (j.extra ? "extra " : "") + j.kind.id + " " + STAGE_NAMES[Math.min(j.stage, DONE)] + " "
                        + (j.stage == DETAILS ? "step " + this.detail : "at " + this.cursor);
            }
        }
        return "done";
    }

    private void build(ServerLevel level) {
        List<Job> all = this.jobs();
        // the one under way goes on: one at a time, they share the cursor
        Job job = null;
        for (Job j : all) {
            if (this.buildable(j) && j.stage != PLANNED) {
                job = j;
                break;
            }
        }
        if (job == null) {
            boolean waiting = false;
            for (Job j : all) {
                if (!this.buildable(j)) {
                    continue;
                }
                // not under somebody's nose, if it can be helped (ten minutes at most); one put by command, at once
                if (!j.extra && !this.hurry && this.waited < 12000 && nearestPlayer(level, j.centre()) < 150) {
                    waiting = true;
                    continue;
                }
                job = j;
                break;
            }
            if (job == null) {
                if (waiting) {
                    this.waited++;
                }
                return;
            }
            this.waited = 0;
            this.hold(level, job);
            job.stage = LOADING;
            this.cursor = 0;
            this.detail = 0;
            Naufraghi.LOGGER.info("Raising the {} island at {}{}", job.kind.id, job.centre().toShortString(), job.extra ? " (put there by command)" : "");
            this.setDirty();
            return;
        }
        switch (job.stage) {
            case LOADING -> {
                this.hold(level, job);
                if (this.loaded(level, job)) {
                    job.stage = TERRAIN;
                    evacuate(level, job);
                }
            }
            case TERRAIN -> {
                this.hold(level, job);
                if (this.loaded(level, job) && this.terrain(level, job)) {
                    job.stage = DETAILS;
                    this.detail = 0;
                }
            }
            case DETAILS -> {
                this.hold(level, job);
                if (this.loaded(level, job) && this.details(level, job)) {
                    this.release(level, job);
                    job.stage = DONE;
                    if (!job.extra) {
                        this.hurry = false;
                    }
                    Naufraghi.LOGGER.info("The {} island is ready at {}", job.kind.id, job.centre().toShortString());
                    // drawn on the chart if the chart is already there (one put by command, or one of the plan
                    // that came with a newer version); otherwise the chart gets there by itself
                    this.repaint(level, job);
                }
            }
            default -> job.stage = PLANNED;
        }
        this.setDirty();
    }

    static double nearestPlayer(ServerLevel level, BlockPos c) {
        double best = Double.MAX_VALUE;
        for (ServerPlayer p : level.players()) {
            best = Math.min(best, Math.hypot(p.getX() - c.getX(), p.getZ() - c.getZ()));
        }
        return best;
    }

    /**
     * Whoever stands where an island is about to rise (one put by command, near the players) is moved out
     * to sea, facing it: not buried in the rock.
     */
    private static void evacuate(ServerLevel level, Job j) {
        Kind k = j.kind;
        BlockPos c = j.centre();
        double inner = k.radius * 1.2 + 4.0;
        double out = k.radius * 1.35 + 8.0;
        int sea = level.getSeaLevel();
        for (ServerPlayer p : level.players()) {
            double dx = p.getX() - (c.getX() + 0.5);
            double dz = p.getZ() - (c.getZ() + 0.5);
            double d = Math.sqrt(dx * dx + dz * dz);
            if (p.isSpectator() || d >= inner || p.getY() > sea + 64) {
                continue;
            }
            if (d < 0.5) {
                dx = 1.0;
                dz = 0.0;
                d = 1.0;
            }
            double x = c.getX() + 0.5 + dx / d * out;
            double z = c.getZ() + 0.5 + dz / d * out;
            int y = Math.max(sea, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(x), Mth.floor(z)));
            float yaw = (float) (Mth.atan2(dx, -dz) * Mth.RAD_TO_DEG);
            p.teleportTo(level, x, y + 0.1, z, java.util.Set.of(), yaw, -12.0F, true);
            p.sendSystemMessage(Component.translatable("naufraghi.place.moved_out").withStyle(net.minecraft.ChatFormatting.GRAY));
        }
    }

    private int ticketRadius(Job j) {
        return Mth.ceil(j.kind.box() / 16.0) + 1;
    }

    private void hold(ServerLevel level, Job j) {
        if (!j.held) {
            j.held = true;
            level.getChunkSource().addTicketWithRadius(ticket, ChunkPos.containing(j.centre()), this.ticketRadius(j));
        }
    }

    private void release(ServerLevel level, Job j) {
        if (j.held) {
            j.held = false;
            level.getChunkSource().removeTicketWithRadius(ticket, ChunkPos.containing(j.centre()), this.ticketRadius(j));
        }
    }

    private boolean loaded(ServerLevel level, Job j) {
        BlockPos c = j.centre();
        int box = j.kind.box();
        for (int cx = (c.getX() - box) >> 4; cx <= (c.getX() + box) >> 4; cx++) {
            for (int cz = (c.getZ() - box) >> 4; cz <= (c.getZ() + box) >> 4; cz++) {
                // generated and loaded, not just wanted: hasChunk() is already true while the chunk is still being
                // generated, and the first block read would then wait for it on the server thread (seconds)
                if (level.getChunkSource().getChunkNow(cx, cz) == null) {
                    return false;
                }
            }
        }
        return true;
    }

    /** Raises columns until the tick's time is up; true when the whole square is done. */
    private boolean terrain(ServerLevel level, Job j) {
        Kind k = j.kind;
        int box = k.box();
        int w = 2 * box + 1;
        int total = w * w;
        BlockPos c = j.centre();
        long s = this.seedOf(j);
        long start = System.nanoTime();
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        while (this.cursor < total) {
            int dx = this.cursor % w - box;
            int dz = this.cursor / w - box;
            this.cursor++;
            column(level, k, s, c.getX() + dx, c.getZ() + dz, dx, dz, p);
            if ((this.cursor & 15) == 0 && System.nanoTime() - start > BUILD_NS) {
                return false;
            }
        }
        return true;
    }

    private static void column(ServerLevel level, Kind k, long s, int x, int z, int dx, int dz, BlockPos.MutableBlockPos p) {
        int sea = level.getSeaLevel();
        Col col = shape(k, s, sea, dx, dz);
        if (col == null) {
            return;
        }
        int floorTop = level.getHeight(Heightmap.Types.OCEAN_FLOOR, x, z) - 1;
        if (col.carve && floorTop > col.top) {
            // dug: the old ground over the new floor goes (water under the sea, air over it), and the new
            // floor gets its own blocks
            for (int y = col.top + 1; y <= floorTop; y++) {
                p.set(x, y, z);
                set(level, p, y < sea ? Blocks.WATER.defaultBlockState() : Blocks.AIR.defaultBlockState(), TERRAIN_FLAGS);
            }
            for (int y = col.top - 3; y <= col.top; y++) {
                p.set(x, y, z);
                set(level, p, block(k, s, col, sea, x, y, z), TERRAIN_FLAGS);
            }
            floorTop = col.top;
        }
        if (col.water > col.top) {
            // still water over the ground (a river, a pond): sources, which only flow if something changes
            for (int y = col.top + 1; y <= col.water; y++) {
                p.set(x, y, z);
                set(level, p, Blocks.WATER.defaultBlockState(), TERRAIN_FLAGS);
            }
        }
        if (col.top <= floorTop) {
            return; // the ground already there is as high (old land, or a column done before a restart)
        }
        boolean cave = k == Kind.CLIFFS && mayCave(s, dx, dz);
        for (int y = floorTop + 1; y <= col.top; y++) {
            p.set(x, y, z);
            BlockState state;
            int open = cave ? cave(s, sea, dx, dz, y) : 0;
            if (open == 1) {
                state = Blocks.WATER.defaultBlockState();
            } else if (open == 2) {
                state = Blocks.AIR.defaultBlockState();
            } else if (cave && y < col.top && cave(s, sea, dx, dz, y + 1) != 0) {
                // the floor of the cave: shingle on the shelf, sand and gravel under the water
                state = cave(s, sea, dx, dz, y + 1) == 2 || hash01(s + 31, x, z) < 0.6 ? Blocks.GRAVEL.defaultBlockState() : Blocks.SAND.defaultBlockState();
            } else {
                state = block(k, s, col, sea, x, y, z);
            }
            set(level, p, state, TERRAIN_FLAGS);
        }
        // the water plants of the old floor would float above the new one
        if (col.top < sea - 1) {
            for (int y = Math.max(col.top + 1, floorTop + 1); y < sea; y++) {
                p.set(x, y, z);
                BlockState old = level.getBlockState(p);
                if (!old.is(Blocks.WATER) && !old.isAir() && old.getFluidState().is(Fluids.WATER)) {
                    level.setBlock(p, Blocks.WATER.defaultBlockState(), TERRAIN_FLAGS);
                }
            }
        }
    }

    static void set(ServerLevel level, BlockPos pos, BlockState state, int flags) {
        if (level.getBlockState(pos) != state) {
            level.setBlock(pos, state, flags);
        }
    }

    // ---------------------------------------------------------------- the shapes

    /**
     * One column of an island: its top block and what kind of ground it is. Since 2.1 a column can also hold
     * still water over its ground above the sea ({@code water}: the top block of a river or a pond; below it
     * the column is water down to {@code top}), and {@code carve} digs: the ground that was there over
     * {@code top} goes (the lagoon of the atoll, its blue hole).
     */
    record Col(int top, int zone, double u, double d, double theta, int water, boolean carve) {
        static final int DRY = Integer.MIN_VALUE;

        Col(int top, int zone, double u, double d, double theta) {
            this(top, zone, u, d, theta, DRY, false);
        }
    }

    // zones
    private static final int V_SEA = 0, V_BEACH = 1, V_SLOPE = 2, V_GREEN = 3, V_FLOW = 4, V_DELTA = 5, V_WALL = 6,
            V_FLOOR = 7, V_RING = 8, V_LAKE = 9;
    private static final int C_SEA = 20, C_SHORE = 21, C_LEDGE = 22, C_TOP = 23, C_EDGE = 24, C_GULLY = 25, C_STACK = 26;
    private static final int M_SEA = 40, M_FLAT = 41, M_LAND = 42, M_CREEK = 43, M_POOL = 44;

    static @Nullable Col shape(Kind k, long s, int sea, double dx, double dz) {
        return switch (k) {
            case MANGROVES -> mangroves(s, sea, dx, dz);
            case CLIFFS -> cliffs(s, sea, dx, dz);
            case VOLCANO -> volcano(s, sea, dx, dz);
            default -> Isles.shape(k, s, sea, dx, dz);
        };
    }

    static BlockState block(Kind k, long s, Col col, int sea, int x, int y, int z) {
        return switch (k) {
            case MANGROVES -> mangroveBlock(s, col, sea, x, y, z);
            case CLIFFS -> cliffBlock(s, col, x, y, z);
            case VOLCANO -> volcanoBlock(s, col, x, y, z);
            default -> Isles.block(k, s, col, sea, x, y, z);
        };
    }

    // ------------------------------------------- the volcano

    /** The crater's rim, the edge of its floor, the lava lake and the magma round it (in radii). */
    private static final double V_RIM = 0.23, V_FLOOR_D = 0.165, V_LAKE_D = 0.10, V_RING_D = 0.13;
    /** The rim's height above the sea, and the floor of the crater (the same everywhere: it holds the lava). */
    private static final int V_PEAK = 48, V_FLOOR_H = 32;

    private static double[] flows(long s) {
        double f0 = hash01(s, 11, 0) * TAU;
        return new double[]{f0, f0 + 2.1 + 0.5 * hash01(s, 12, 0)};
    }

    /** The side where grass, dry bushes and a few palms got a hold. */
    private static double greenAngle(long s) {
        return hash01(s, 11, 0) * TAU - 2.2 - 0.3 * hash01(s, 13, 0);
    }

    private static @Nullable Col volcano(long s, int sea, double dx, double dz) {
        int radius = Kind.VOLCANO.radius;
        double r = Math.sqrt(dx * dx + dz * dz);
        if (r > radius * Kind.VOLCANO.reach + 4) {
            return null;
        }
        double theta = Math.atan2(dz, dx);
        // the coast wobbles; the crater stays round
        double d = r / radius + 0.09 * fbm(s, dx / 26.0, dz / 26.0, 3) * Math.min(1.0, r / (radius * 0.45));
        double[] flows = flows(s);
        double peak = V_PEAK + 3.0 * vnoise(s + 1, Math.cos(theta) * 1.7, Math.sin(theta) * 1.7);
        boolean flow = false;
        double core = 0.0;
        for (int i = 0; i < flows.length; i++) {
            peak -= 5.0 * Math.exp(-sq(angDiff(theta, flows[i]) / 0.16)); // where the lava broke the rim
            double along = flows[i] + 0.22 * vnoise(s + 40 + i, d * 3.2, i * 7.0);
            double lateral = angDiff(theta, along) * r;
            double half = 1.5 + 3.0 * Math.min(d, 1.1);
            if (d >= V_RIM - 0.02 && d < 1.2 && lateral < half) {
                flow = true;
                core = Math.max(core, 1.0 - lateral / half);
            }
        }
        if (d >= 1.0) {
            int top = sea - 2 - (int) Math.round((d - 1.0) * 34.0);
            if (flow && d < 1.18) {
                return new Col(Math.max(top, sea - 1), V_DELTA, 0.0, d, theta); // old lava, flush with the sea
            }
            return new Col(top, V_SEA, 0.0, d, theta);
        }
        if (d >= V_RIM) {
            double u = (1.0 - d) / (1.0 - V_RIM);
            double h = peak * Math.pow(u, 1.75);
            h += 9.6 * u * (1.0 - u) * vnoise(s + 2, Math.cos(theta) * 6.0 + d * 2.0, Math.sin(theta) * 6.0); // gullies
            h += 0.8 * vnoise(s + 3, dx / 5.0, dz / 5.0);
            if (flow && core > 0.35) {
                h += 1.0; // the tongue stands above the slope
            }
            int top = sea + Math.max(0, (int) Math.round(h));
            int zone = flow ? V_FLOW : u < 0.05 ? V_BEACH : u < 0.32 && angDiff(theta, greenAngle(s)) < 0.6 ? V_GREEN : V_SLOPE;
            return new Col(top, zone, u, d, theta);
        }
        if (d >= V_FLOOR_D) {
            double w = (V_RIM - d) / (V_RIM - V_FLOOR_D); // 0 at the rim, 1 at the floor
            return new Col(sea + (int) Math.round(peak - (peak - V_FLOOR_H) * Math.sqrt(w)), V_WALL, 1.0, d, theta);
        }
        return new Col(sea + V_FLOOR_H, d < V_LAKE_D ? V_LAKE : d < V_RING_D ? V_RING : V_FLOOR, 1.0, d, theta);
    }

    private static BlockState volcanoBlock(long s, Col c, int x, int y, int z) {
        int depth = c.top - y;
        double n = vnoise(s + 5, x / 4.0, z / 4.0);
        double h = hash01(s + 6, x, y * 31 + z);
        switch (c.zone) {
            case V_LAKE -> {
                if (depth == 0) {
                    return Blocks.LAVA.defaultBlockState();
                }
                if (depth <= 2) {
                    return Blocks.MAGMA_BLOCK.defaultBlockState();
                }
            }
            case V_RING -> {
                if (depth == 0) {
                    return h < 0.6 ? Blocks.MAGMA_BLOCK.defaultBlockState() : basalt();
                }
            }
            case V_FLOOR -> {
                if (depth == 0) {
                    return n > 0.2 ? Blocks.BLACKSTONE.defaultBlockState() : h < 0.15 ? Blocks.MAGMA_BLOCK.defaultBlockState() : basalt();
                }
            }
            case V_WALL -> {
                if (depth <= 1) {
                    int band = Math.floorMod(Math.floorDiv(y + (int) Math.round(1.5 * n), 2), 3);
                    return band == 0 ? Blocks.TUFF.defaultBlockState() : band == 1 ? basalt() : Blocks.BLACKSTONE.defaultBlockState();
                }
            }
            case V_FLOW -> {
                if (depth <= 1) {
                    if (c.u < 0.2) {
                        return h < 0.45 ? Blocks.OBSIDIAN.defaultBlockState() : h < 0.75 ? basalt() : Blocks.BLACKSTONE.defaultBlockState();
                    }
                    if (c.u > 0.55 && depth == 0 && h < 0.16) {
                        return Blocks.MAGMA_BLOCK.defaultBlockState();
                    }
                    return n > 0.1 ? basalt() : h < 0.5 ? Blocks.BLACKSTONE.defaultBlockState() : Blocks.SMOOTH_BASALT.defaultBlockState();
                }
                if (depth <= 3) {
                    return basalt();
                }
            }
            case V_DELTA -> {
                if (depth <= 1) {
                    return h < 0.5 ? Blocks.OBSIDIAN.defaultBlockState() : h < 0.8 ? basalt() : Blocks.BLACKSTONE.defaultBlockState();
                }
            }
            case V_BEACH -> {
                if (depth == 0) {
                    return n > 0.35 ? Blocks.SAND.defaultBlockState() : n < -0.3 ? Blocks.TUFF.defaultBlockState() : Blocks.GRAVEL.defaultBlockState();
                }
                if (depth <= 2) {
                    return Blocks.GRAVEL.defaultBlockState();
                }
            }
            case V_GREEN -> {
                if (depth == 0) {
                    return n > -0.1 ? Blocks.GRASS_BLOCK.defaultBlockState() : n > -0.45 ? Blocks.COARSE_DIRT.defaultBlockState() : Blocks.GRAVEL.defaultBlockState();
                }
                if (depth <= 2) {
                    return Blocks.DIRT.defaultBlockState();
                }
            }
            case V_SLOPE -> {
                if (depth == 0) {
                    if (c.u > 0.75 && h < 0.03) {
                        return Blocks.MAGMA_BLOCK.defaultBlockState();
                    }
                    if (c.u > 0.6) {
                        return n > 0.4 ? Blocks.GRAVEL.defaultBlockState() : n > 0.0 ? Blocks.TUFF.defaultBlockState()
                                : n > -0.35 ? basalt() : Blocks.ANDESITE.defaultBlockState();
                    }
                    return n > 0.45 ? Blocks.COARSE_DIRT.defaultBlockState() : n > 0.05 ? Blocks.TUFF.defaultBlockState()
                            : n > -0.3 ? Blocks.ANDESITE.defaultBlockState() : Blocks.STONE.defaultBlockState();
                }
                if (depth <= 2) {
                    return Blocks.TUFF.defaultBlockState();
                }
            }
            case V_SEA -> {
                if (depth == 0) {
                    return n > 0.3 ? Blocks.GRAVEL.defaultBlockState() : n > -0.2 ? Blocks.TUFF.defaultBlockState() : basalt();
                }
                if (depth <= 1) {
                    return Blocks.TUFF.defaultBlockState();
                }
            }
            default -> {
            }
        }
        double k = vnoise(s + 7, x / 7.0 + y / 9.0, z / 7.0 - y / 11.0);
        return k > 0.45 ? Blocks.TUFF.defaultBlockState() : k < -0.55 ? basalt() : Blocks.STONE.defaultBlockState();
    }

    private static BlockState basalt() {
        return Blocks.BASALT.defaultBlockState();
    }

    // ------------------------------------------- the cliffs

    private static final int C_PLATEAU = 27;
    /** The middle of the sea cave's chamber, along its axis from the island's middle. */
    private static final double CAVE_AT = 9.0;

    private static double caveAngle(long s) {
        return hash01(s, 77, 3) * TAU;
    }

    /** The gully that climbs from a pebble cove to the top: the way up on foot (opposite the cave). */
    private static double gullyAngle(long s) {
        return caveAngle(s) + Math.PI + (hash01(s, 78, 4) - 0.5) * 1.2;
    }

    /** How far the gully reaches in from the shore (it climbs about a block for every block). */
    private static final double GULLY_LEN = 30.0;

    /** The shore's distance from the middle, round the island: headlands and two coves (never over the cave or the gully). */
    private static double cliffRadius(long s, double theta) {
        double c = Math.cos(theta);
        double sn = Math.sin(theta);
        double wobble = 0.14 * vnoise(s + 21, c * 1.7, sn * 1.7) + 0.06 * vnoise(s + 22, c * 4.3, sn * 4.3);
        for (int i = 0; i < 2; i++) {
            double a = hash01(s, 91, i) * TAU;
            if (angDiff(a, caveAngle(s)) < 1.0 || angDiff(a, gullyAngle(s)) < 0.7) {
                continue;
            }
            double w = angDiff(theta, a) / (0.22 + 0.1 * hash01(s, 92, i));
            if (w < 1.0) {
                wobble -= 0.26 * (1.0 - w * w);
            }
        }
        if (angDiff(theta, caveAngle(s)) < 0.5) {
            // the cave's cliff stands out a little
            wobble = Math.max(wobble, 0.02);
        }
        return Kind.CLIFFS.radius * (1.0 + wobble);
    }

    /** The plateau's height above the sea here: rolling, tipped one way. */
    private static double plateau(long s, double dx, double dz) {
        return C_PLATEAU + 3.0 * fbm(s + 5, dx / 15.0, dz / 15.0, 3) + 2.4 * dx / Kind.CLIFFS.radius;
    }

    /** Three sea stacks off the cliffs, and their shapes. */
    private static @Nullable Col stack(long s, int sea, double dx, double dz, double d, double theta) {
        for (int i = 0; i < 3; i++) {
            double a = hash01(s, 93, i) * TAU;
            if (angDiff(a, caveAngle(s)) < 0.5 || angDiff(a, gullyAngle(s)) < 0.5) {
                a += 1.1;
            }
            double dist = cliffRadius(s, a) + 5.0 + 5.0 * hash01(s, 94, i);
            double sx = Math.cos(a) * dist;
            double sz = Math.sin(a) * dist;
            double rad = 1.9 + 1.7 * hash01(s, 95, i);
            double q = Math.hypot(dx - sx, dz - sz) / (rad * (1.0 + 0.22 * vnoise(s + 23 + i, dx / 2.0, dz / 2.0)));
            if (q < 1.0) {
                double height = 8.0 + 14.0 * hash01(s, 96, i);
                return new Col(sea + (int) Math.round(height * (1.0 - 0.25 * q * q * q)), C_STACK, 0.0, d, theta);
            }
        }
        return null;
    }

    private static @Nullable Col cliffs(long s, int sea, double dx, double dz) {
        int radius = Kind.CLIFFS.radius;
        double r = Math.sqrt(dx * dx + dz * dz);
        if (r > radius * Kind.CLIFFS.reach + 4) {
            return null;
        }
        double theta = Math.atan2(dz, dx);
        double rr = cliffRadius(s, theta);
        double d = r / rr + 0.035 * fbm(s, dx / 9.0, dz / 9.0, 2);
        double e = (1.0 - d) * rr + 0.7 * vnoise(s + 6, dx / 3.0, dz / 3.0); // blocks in from the shore
        double top = plateau(s, dx, dz);
        // the gully: a cleft with a slope of scree from a cove of pebbles up to the plateau
        double g = gullyAngle(s);
        double along = dx * Math.cos(g) + dz * Math.sin(g);
        double lat = -dx * Math.sin(g) + dz * Math.cos(g);
        double eg = cliffRadius(s, g) - along;
        if (along > 0.0 && eg > -2.5 && eg < GULLY_LEN + 2.0) {
            double half = 2.4 + 2.2 * Mth.clamp(1.0 - eg / GULLY_LEN, 0.0, 1.0) + 0.6 * vnoise(s + 24, along / 5.0, 0.5);
            if (Math.abs(lat) < half) {
                double floor = Mth.clamp(eg / GULLY_LEN, 0.0, 1.0) * (top - 1.0);
                return new Col(sea + (int) Math.floor(floor), C_GULLY, eg, d, theta);
            }
        }
        if (e < 0.0) {
            Col st = stack(s, sea, dx, dz, d, theta);
            if (st != null) {
                return st;
            }
            return new Col(sea - 2 + (int) Math.floor(e * 1.3), C_SEA, 0.0, d, theta);
        }
        if (e < 2.2) {
            boolean boulder = vnoise(s + 8, dx / 2.5, dz / 2.5) > 0.45;
            return new Col(boulder ? sea : sea - 1, C_SHORE, 0.0, d, theta);
        }
        // a crumbling edge, here and there
        if (e < 4.5) {
            top -= (4.5 - e) * 1.3 * Math.max(0.0, vnoise(s + 25, dx / 4.0, dz / 4.0));
        }
        // ledges come and go round the island (the birds nest on them); never over the cave's mouth
        double ledges = vnoise(s + 4, Math.cos(theta) * 2.5, Math.sin(theta) * 2.5);
        if (angDiff(theta, caveAngle(s)) < 0.4) {
            ledges = -1.0;
        }
        if (ledges > 0.15) {
            if (e < 4.4) {
                return new Col(sea + (int) Math.round(top * 0.30), C_LEDGE, 0.0, d, theta);
            }
            if (e < 6.9) {
                return new Col(sea + (int) Math.round(top * 0.62), C_LEDGE, 0.0, d, theta);
            }
        } else if (ledges > -0.25 && e < 5.0) {
            return new Col(sea + (int) Math.round(top * 0.62), C_LEDGE, 0.0, d, theta);
        }
        return new Col(sea + (int) Math.round(top), e < 9.0 ? C_EDGE : C_TOP, 0.0, d, theta);
    }

    /** The rock of the cliffs: greys in thin waving layers, one band of white (no stripes like a cake). */
    private static final BlockState[] STRATA = {
            Blocks.STONE.defaultBlockState(), Blocks.ANDESITE.defaultBlockState(), Blocks.STONE.defaultBlockState(),
            Blocks.TUFF.defaultBlockState(), Blocks.STONE.defaultBlockState(), Blocks.ANDESITE.defaultBlockState(),
            Blocks.STONE.defaultBlockState(), Blocks.DIORITE.defaultBlockState(), Blocks.STONE.defaultBlockState(),
            Blocks.TUFF.defaultBlockState(), Blocks.STONE.defaultBlockState(), Blocks.CALCITE.defaultBlockState()};

    private static BlockState strata(long s, int x, int y, int z) {
        double wave = 3.4 * vnoise(s + 9, x / 23.0, z / 23.0) + 1.1 * vnoise(s + 19, x / 7.0, z / 7.0) + 0.07 * (x + z);
        int band = Mth.floor((y + wave) / 2.4);
        double h = hash01(s + 12, x, y * 53 + z);
        // ragged layers: now and then a block of the band above or below
        if (h < 0.12) {
            band++;
        } else if (h > 0.9) {
            band--;
        }
        return STRATA[Math.floorMod(band, STRATA.length)];
    }

    private static BlockState cliffBlock(long s, Col c, int x, int y, int z) {
        int depth = c.top - y;
        double h = hash01(s + 10, x, y * 31 + z);
        double n = vnoise(s + 11, x / 3.5, z / 3.5);
        switch (c.zone) {
            case C_TOP, C_EDGE -> {
                if (depth == 0) {
                    return c.zone == C_EDGE && h < 0.12 ? ModBlocks.GUANO_BLOCK.defaultBlockState() : Blocks.GRASS_BLOCK.defaultBlockState();
                }
                if (depth <= 3) {
                    return Blocks.DIRT.defaultBlockState();
                }
            }
            case C_LEDGE -> {
                if (depth == 0) {
                    return h < 0.6 ? ModBlocks.GUANO_BLOCK.defaultBlockState() : h < 0.8 ? Blocks.GRASS_BLOCK.defaultBlockState() : strata(s, x, y, z);
                }
            }
            case C_SHORE -> {
                if (depth == 0) {
                    return n > 0.35 ? Blocks.GRAVEL.defaultBlockState() : n > -0.1 ? Blocks.STONE.defaultBlockState()
                            : n > -0.4 ? Blocks.MOSSY_COBBLESTONE.defaultBlockState() : Blocks.ANDESITE.defaultBlockState();
                }
            }
            case C_GULLY -> {
                // pebbles at the bottom, scree up the slope, grass where it reaches the top
                if (depth == 0) {
                    if (c.u < 2.0) {
                        return h < 0.5 ? Blocks.GRAVEL.defaultBlockState() : Blocks.SAND.defaultBlockState();
                    }
                    if (c.u > GULLY_LEN - 7.0 && n > -0.2) {
                        return Blocks.GRASS_BLOCK.defaultBlockState();
                    }
                    return n > 0.3 ? Blocks.GRAVEL.defaultBlockState() : n > -0.15 ? Blocks.COBBLESTONE.defaultBlockState()
                            : n > -0.45 ? Blocks.COARSE_DIRT.defaultBlockState() : Blocks.MOSSY_COBBLESTONE.defaultBlockState();
                }
                if (depth == 1 && c.u > GULLY_LEN - 7.0) {
                    return Blocks.DIRT.defaultBlockState();
                }
            }
            case C_STACK -> {
                if (depth == 0) {
                    return h < 0.55 ? ModBlocks.GUANO_BLOCK.defaultBlockState() : strata(s, x, y, z);
                }
            }
            case C_SEA -> {
                if (depth == 0) {
                    return n > 0.2 ? Blocks.GRAVEL.defaultBlockState() : n > -0.3 ? Blocks.STONE.defaultBlockState() : Blocks.SAND.defaultBlockState();
                }
            }
            default -> {
            }
        }
        if (depth > 2) {
            // a little coal and iron for whoever digs
            if (h < 0.012) {
                return Blocks.COAL_ORE.defaultBlockState();
            }
            if (h < 0.0165) {
                return Blocks.IRON_ORE.defaultBlockState();
            }
        }
        return strata(s, x, y, z);
    }

    private static boolean mayCave(long s, double dx, double dz) {
        double a = caveAngle(s);
        double along = dx * Math.cos(a) + dz * Math.sin(a);
        double lat = -dx * Math.sin(a) + dz * Math.cos(a);
        return along >= CAVE_AT - 12 && along <= Kind.CLIFFS.radius + 8 && Math.abs(lat) <= 11;
    }

    /**
     * The sea cave under the cliffs: a tunnel from the sea into a chamber, the sea's own water in it, a
     * shelf of shingle at its back. 0 = rock, 1 = water, 2 = air.
     */
    private static int cave(long s, int sea, double dx, double dz, int y) {
        double a = caveAngle(s);
        double along = dx * Math.cos(a) + dz * Math.sin(a);
        double lat = -dx * Math.sin(a) + dz * Math.cos(a);
        if (along < CAVE_AT - 12 || along > Kind.CLIFFS.radius + 8 || Math.abs(lat) > 11 || y < sea - 7 || y > sea + 11) {
            return 0;
        }
        double wob = vnoise(s + 20, along / 4.0 + y / 5.0, lat / 4.0);
        double da = (along - CAVE_AT) / 10.5;
        double dl = lat / 9.0;
        double dy = (y - (sea + 1)) / (y >= sea + 1 ? 8.0 : 5.0);
        boolean open = da * da + dl * dl + dy * dy < 1.0 + 0.18 * wob;
        if (!open && along > CAVE_AT) {
            double half = 3.0 + 0.6 * wob;
            double roof = sea + 4.6 + 0.8 * wob - lat * lat / 5.0;
            open = Math.abs(lat) <= half && y >= sea - 4 && y <= roof;
        }
        if (!open) {
            return 0;
        }
        if (along < CAVE_AT - 3.5 && y <= sea - 1) {
            return 0; // the shelf at the back, at the water's level
        }
        if (along < CAVE_AT - 7.0 && y <= sea) {
            return 0; // and a step up
        }
        return y <= sea - 1 ? 1 : 2;
    }

    /** A place in the cave's frame: along its axis (from the island's middle) and across it. */
    private static BlockPos caveSpot(Job j, long s, double along, double lat, int y) {
        BlockPos c = j.centre();
        double a = caveAngle(s);
        return new BlockPos(c.getX() + (int) Math.round(along * Math.cos(a) - lat * Math.sin(a)), y,
                c.getZ() + (int) Math.round(along * Math.sin(a) + lat * Math.cos(a)));
    }

    // ------------------------------------------- the mangroves

    private static @Nullable Col mangroves(long s, int sea, double dx, double dz) {
        int radius = Kind.MANGROVES.radius;
        double r = Math.sqrt(dx * dx + dz * dz);
        if (r > radius * Kind.MANGROVES.reach + 4) {
            return null;
        }
        double d = r / radius + 0.20 * fbm(s, dx / 30.0, dz / 30.0, 3);
        double land = (1.06 - d) + 0.30 * fbm(s + 1, dx / 17.0, dz / 17.0, 3);
        if (land < 0.0) {
            return new Col(sea - 2 + (int) Math.floor(land * 20.0), M_SEA, land, d, 0.0);
        }
        if (Math.abs(fbm(s + 2, dx / 21.0, dz / 21.0, 2)) < 0.045 && land < 0.6) {
            return new Col(sea - 2, M_CREEK, land, d, 0.0);
        }
        if (land > 0.25 && vnoise(s + 3, dx / 13.0, dz / 13.0) > 0.6) {
            return new Col(sea - 3, M_POOL, land, d, 0.0);
        }
        int h = Math.min(3, (int) Math.floor(land * 5.0));
        return new Col(sea - 1 + h, h == 0 ? M_FLAT : M_LAND, land, d, 0.0);
    }

    private static BlockState mangroveBlock(long s, Col c, int sea, int x, int y, int z) {
        int depth = c.top - y;
        double n = vnoise(s + 12, x / 4.0, z / 4.0);
        switch (c.zone) {
            case M_FLAT -> {
                if (depth == 0) {
                    return n > 0.25 ? Blocks.MUDDY_MANGROVE_ROOTS.defaultBlockState() : n > -0.55 ? Blocks.MUD.defaultBlockState() : Blocks.COARSE_DIRT.defaultBlockState();
                }
            }
            case M_LAND -> {
                if (depth == 0) {
                    if (c.top >= sea + 1 && n > 0.0) {
                        return Blocks.GRASS_BLOCK.defaultBlockState();
                    }
                    return n > -0.3 ? Blocks.MUD.defaultBlockState() : n > -0.5 ? Blocks.MOSS_BLOCK.defaultBlockState() : Blocks.ROOTED_DIRT.defaultBlockState();
                }
                if (depth <= 2 && c.top >= sea + 1 && n > 0.0) {
                    return Blocks.DIRT.defaultBlockState();
                }
            }
            default -> {
                if (depth == 0) {
                    return n > -0.3 ? Blocks.MUD.defaultBlockState() : n > -0.5 ? Blocks.CLAY.defaultBlockState() : Blocks.SAND.defaultBlockState();
                }
            }
        }
        if (depth <= 2) {
            return Blocks.MUD.defaultBlockState();
        }
        if (depth <= 4) {
            return n > 0.3 ? Blocks.CLAY.defaultBlockState() : Blocks.DIRT.defaultBlockState();
        }
        return Blocks.STONE.defaultBlockState();
    }

    // ---------------------------------------------------------------- the details (one step per tick)

    private boolean details(ServerLevel level, Job j) {
        Kind k = j.kind;
        long s = this.seedOf(j);
        int step = this.detail++;
        switch (k) {
            case MANGROVES -> {
                switch (step) {
                    case 0 -> this.tarPools(level, j, s);
                    case 1 -> this.stiltHut(level, j, s);
                    case 2 -> this.mangroveTrees(level, j, s);
                    case 3 -> this.plants(level, j, s);
                    case 4 -> this.biome(level, j, s, Biomes.MANGROVE_SWAMP);
                    default -> {
                        return true;
                    }
                }
            }
            case CLIFFS -> {
                switch (step) {
                    case 0 -> this.caveWalls(level, j, s);
                    case 1 -> this.lifeboat(level, j, s);
                    case 2 -> this.cliffTrees(level, j, s);
                    case 3 -> this.plants(level, j, s);
                    case 4 -> this.gulls(level, j, s);
                    case 5 -> this.cliffVines(level, j, s);
                    default -> {
                        return true;
                    }
                }
            }
            case VOLCANO -> {
                switch (step) {
                    case 0 -> this.fumaroles(level, j, s);
                    case 1 -> this.volcanoPalms(level, j, s);
                    case 2 -> this.plants(level, j, s);
                    case 3 -> this.biome(level, j, s, VOLCANO_BIOME);
                    default -> {
                        return true;
                    }
                }
            }
            default -> {
                // the islands of 2.1
                return Isles.details(this, level, j, s, step);
            }
        }
        return false;
    }

    static int surface(ServerLevel level, int x, int z) {
        return level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1;
    }

    // ------------------------------------------- the mangroves' details

    private void tarPools(ServerLevel level, Job j, long s) {
        BlockPos c = j.centre();
        int sea = level.getSeaLevel();
        int radius = Kind.MANGROVES.radius;
        int found = 0;
        for (int n = 0; n < 400 && found < j.tar.length; n++) {
            int dx = (int) Math.round((hash01(s, 200 + n, 1) * 2.0 - 1.0) * radius * 0.75);
            int dz = (int) Math.round((hash01(s, 200 + n, 2) * 2.0 - 1.0) * radius * 0.75);
            Col col = mangroves(s, sea, dx, dz);
            if (col == null || col.zone != M_LAND || col.u < 0.32) {
                continue;
            }
            boolean near = false;
            for (int i = 0; i < found; i++) {
                BlockPos o = BlockPos.of(j.tar[i]);
                near |= Math.hypot(o.getX() - c.getX() - dx, o.getZ() - c.getZ() - dz) < 15.0;
            }
            if (near) {
                continue;
            }
            // a pool of a dozen black cells where the ground is level, mud round it
            for (int ox = -4; ox <= 4; ox++) {
                for (int oz = -4; oz <= 4; oz++) {
                    Col o = mangroves(s, sea, dx + ox, dz + oz);
                    if (o == null || o.top != col.top || o.zone != M_LAND) {
                        continue;
                    }
                    double dist = Math.sqrt(ox * ox + oz * oz) + 0.9 * vnoise(s + 50 + n, ox / 2.0, oz / 2.0);
                    BlockPos p = new BlockPos(c.getX() + dx + ox, col.top, c.getZ() + dz + oz);
                    if (dist < 2.3) {
                        level.setBlock(p, ModBlocks.TAR_PIT.defaultBlockState(), DETAIL_FLAGS);
                        level.setBlock(p.above(), Blocks.AIR.defaultBlockState(), DETAIL_FLAGS);
                    } else if (dist < 3.8 && hash01(s + 51, p.getX(), p.getZ()) < 0.6) {
                        level.setBlock(p, Blocks.MUD.defaultBlockState(), DETAIL_FLAGS);
                    }
                }
            }
            j.tar[found++] = BlockPos.asLong(c.getX() + dx, col.top, c.getZ() + dz);
        }
    }

    private static boolean nearTar(Job j, int x, int z, double dist) {
        for (long t : j.tar) {
            if (t != NO_POS && Math.hypot(BlockPos.getX(t) - x, BlockPos.getZ(t) - z) < dist) {
                return true;
            }
        }
        return false;
    }

    /** The ruin of somebody's hut on stilts over a creek: rotten planks, a fallen roof of thatch, a chest. */
    private void stiltHut(ServerLevel level, Job j, long s) {
        BlockPos c = j.centre();
        int sea = level.getSeaLevel();
        int radius = Kind.MANGROVES.radius;
        int hx = 0;
        int hz = 0;
        boolean found = false;
        for (int n = 0; n < 600 && !found; n++) {
            int dx = (int) Math.round((hash01(s, 300 + n, 1) * 2.0 - 1.0) * radius * 0.8);
            int dz = (int) Math.round((hash01(s, 300 + n, 2) * 2.0 - 1.0) * radius * 0.8);
            Col col = mangroves(s, sea, dx, dz);
            if (col == null || col.zone == M_SEA || nearTar(j, c.getX() + dx, c.getZ() + dz, 9.0)) {
                continue;
            }
            boolean wet = col.zone == M_CREEK || col.zone == M_POOL;
            if (!wet && n < 450) {
                continue; // over the water if there is a place, else on the mud
            }
            for (int i = 0; i < 8 && !found; i++) {
                double a = i * TAU / 8;
                Col bank = mangroves(s, sea, dx + Math.cos(a) * 4.0, dz + Math.sin(a) * 4.0);
                found = bank != null && bank.zone == M_LAND;
            }
            hx = dx;
            hz = dz;
        }
        if (!found) {
            Naufraghi.LOGGER.warn("No place for the hut on the mangroves");
            return;
        }
        Direction front = Direction.getApproximateNearest(-hx, 0.0, -hz);
        BlockPos base = new BlockPos(c.getX() + hx, 0, c.getZ() + hz);
        int deck = sea + 3;
        j.hut = BlockPos.asLong(base.getX(), deck + 1, base.getZ());
        buildHut(level, base, front, deck, s);
    }

    /**
     * The hut on stilts round a middle (y ignored), its open front towards {@code front}, its deck at
     * {@code deck}: on the mangroves, or alone where somebody puts it by command.
     */
    static void buildHut(ServerLevel level, BlockPos base, Direction front, int deck, long s) {
        Direction right = front.getClockWise();
        List<BlockPos> shaped = new ArrayList<>();
        // the stilts: the four corners and one in the middle of the front, for the ladder
        int[][] posts = {{-2, -2}, {2, -2}, {-2, 2}, {2, 2}, {0, 2}};
        for (int[] q : posts) {
            BlockPos p = at(base, right, front, q[0], 0, q[1]);
            int ground = level.getHeight(Heightmap.Types.OCEAN_FLOOR, p.getX(), p.getZ());
            int topPost = q[0] == 0 ? deck : deck + 2;
            for (int y = ground; y <= topPost; y++) {
                level.setBlock(p.atY(y), Blocks.MANGROVE_LOG.defaultBlockState(), DETAIL_FLAGS);
            }
        }
        // the deck, with a few planks rotted through
        for (int i = -2; i <= 2; i++) {
            for (int j = -2; j <= 2; j++) {
                boolean post = Math.abs(i) == 2 && Math.abs(j) == 2 || i == 0 && j == 2;
                boolean rotten = i == 1 && j == 0 || i == -1 && j == 1 || i == 2 && j == 0;
                if (!post) {
                    level.setBlock(at(base, right, front, i, deck, j),
                            rotten ? Blocks.AIR.defaultBlockState() : Blocks.MANGROVE_PLANKS.defaultBlockState(), DETAIL_FLAGS);
                }
            }
        }
        // walls behind and on the left, a rail on the right, the front open
        for (int k = -1; k <= 1; k++) {
            level.setBlock(at(base, right, front, k, deck + 1, -2), Blocks.MANGROVE_PLANKS.defaultBlockState(), DETAIL_FLAGS);
            if (k != 0) {
                level.setBlock(at(base, right, front, k, deck + 2, -2), Blocks.MANGROVE_PLANKS.defaultBlockState(), DETAIL_FLAGS);
            }
            level.setBlock(at(base, right, front, -2, deck + 1, k), Blocks.MANGROVE_PLANKS.defaultBlockState(), DETAIL_FLAGS);
            if (k == -1) {
                level.setBlock(at(base, right, front, -2, deck + 2, k), Blocks.MANGROVE_PLANKS.defaultBlockState(), DETAIL_FLAGS);
            }
            BlockPos rail = at(base, right, front, 2, deck + 1, k);
            level.setBlock(rail, Blocks.MANGROVE_FENCE.defaultBlockState(), DETAIL_FLAGS);
            shaped.add(rail);
        }
        BlockPos post = at(base, right, front, -1, deck + 1, 2);
        level.setBlock(post, Blocks.MANGROVE_FENCE.defaultBlockState(), DETAIL_FLAGS);
        shaped.add(post);
        // the roof of thatch, a third of it fallen in (one lump on the deck)
        for (int i = -2; i <= 2; i++) {
            for (int j = -2; j <= 2; j++) {
                if (hash01(s + 60, i, j) < 0.32 && !(Math.abs(i) == 2 && Math.abs(j) == 2)) {
                    continue;
                }
                level.setBlock(at(base, right, front, i, deck + 3, j),
                        ModBlocks.THATCH_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM), DETAIL_FLAGS);
            }
        }
        level.setBlock(at(base, right, front, 1, deck + 1, 1), ModBlocks.THATCH_SLAB.defaultBlockState(), DETAIL_FLAGS);
        // a chest in the corner, an old cauldron
        BlockPos chest = at(base, right, front, -1, deck + 1, -1);
        level.setBlock(chest, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, front), DETAIL_FLAGS);
        RandomizableContainer.setBlockEntityLootTable(level, RandomSource.create(s), chest, HUT_LOOT);
        level.setBlock(at(base, right, front, 1, deck + 1, -1), Blocks.CAULDRON.defaultBlockState(), DETAIL_FLAGS);
        // the ladder down to the water, on the middle stilt
        BlockPos ladder = at(base, right, front, 0, 0, 3);
        int ground = level.getHeight(Heightmap.Types.OCEAN_FLOOR, ladder.getX(), ladder.getZ());
        for (int y = ground; y <= deck; y++) {
            BlockPos p = ladder.atY(y);
            boolean wet = level.getFluidState(p).is(Fluids.WATER);
            level.setBlock(p, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, front).setValue(LadderBlock.WATERLOGGED, wet), DETAIL_FLAGS);
        }
        for (BlockPos p : shaped) {
            level.setBlock(p, Block.updateFromNeighbourShapes(level.getBlockState(p), level, p), DETAIL_FLAGS);
        }
    }

    private static BlockPos at(BlockPos base, Direction right, Direction front, int i, int y, int j) {
        return new BlockPos(base.getX() + right.getStepX() * i + front.getStepX() * j, y, base.getZ() + right.getStepZ() * i + front.getStepZ() * j);
    }

    private void mangroveTrees(ServerLevel level, Job j, long s) {
        Holder<Feature> small = tree(level, TreeFeatures.MANGROVE);
        Holder<Feature> tall = tree(level, TreeFeatures.TALL_MANGROVE);
        if (small == null || tall == null) {
            return;
        }
        BlockPos c = j.centre();
        BlockPos hutAt = j.hut == NO_POS ? null : BlockPos.of(j.hut);
        int sea = level.getSeaLevel();
        int box = Kind.MANGROVES.box();
        int grown = 0;
        for (int gx = -box; gx <= box; gx += 8) {
            for (int gz = -box; gz <= box; gz += 8) {
                int dx = gx + (int) Math.round((hash01(s + 70, gx, gz) - 0.5) * 6.0);
                int dz = gz + (int) Math.round((hash01(s + 71, gx, gz) - 0.5) * 6.0);
                Col col = mangroves(s, sea, dx, dz);
                if (col == null || col.top < sea - 2 || col.top > sea + 2 || hash01(s + 72, gx, gz) < 0.12) {
                    continue;
                }
                if (!(col.zone == M_FLAT || col.zone == M_LAND || col.zone == M_CREEK && hash01(s + 73, gx, gz) < 0.3)) {
                    continue;
                }
                int x = c.getX() + dx;
                int z = c.getZ() + dz;
                if (nearTar(j, x, z, 5.5) || hutAt != null && Math.hypot(hutAt.getX() - x, hutAt.getZ() - z) < 7.5) {
                    continue;
                }
                BlockPos at = new BlockPos(x, level.getHeight(Heightmap.Types.OCEAN_FLOOR, x, z), z);
                Holder<Feature> f = hash01(s + 74, gx, gz) < 0.3 ? tall : small;
                if (f.value().place(level, level.getChunkSource().getGenerator(), RandomSource.create(s ^ at.asLong()), at)) {
                    grown++;
                }
            }
        }
        Naufraghi.LOGGER.info("{} mangroves grew on the island", grown);
    }

    static @Nullable Holder<Feature> tree(ServerLevel level, ResourceKey<Feature> key) {
        return level.registryAccess().lookupOrThrow(Registries.FEATURE).get(key).<Holder<Feature>>map(h -> h).orElse(null);
    }

    // ------------------------------------------- the cliffs' details

    /** Coal and iron (and a little copper) in the cave's walls, glowing lichen on its roof. */
    private void caveWalls(ServerLevel level, Job j, long s) {
        int sea = level.getSeaLevel();
        BlockPos c = j.centre();
        int box = Kind.CLIFFS.box();
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos();
        for (int dx = -box; dx <= box; dx++) {
            for (int dz = -box; dz <= box; dz++) {
                if (!mayCave(s, dx, dz)) {
                    continue;
                }
                for (int y = sea - 7; y <= sea + 11; y++) {
                    int open = cave(s, sea, dx, dz, y);
                    if (open == 0) {
                        continue;
                    }
                    p.set(c.getX() + dx, y, c.getZ() + dz);
                    for (Direction dir : Direction.values()) {
                        q.setWithOffset(p, dir);
                        if (!isStrata(level.getBlockState(q))) {
                            continue;
                        }
                        double h = hash01(s + 80, q.getX(), q.getY() * 131 + q.getZ());
                        if (h < 0.11) {
                            level.setBlock(q, Blocks.COAL_ORE.defaultBlockState(), DETAIL_FLAGS);
                        } else if (h < 0.16) {
                            level.setBlock(q, Blocks.IRON_ORE.defaultBlockState(), DETAIL_FLAGS);
                        } else if (h < 0.175) {
                            level.setBlock(q, Blocks.COPPER_ORE.defaultBlockState(), DETAIL_FLAGS);
                        }
                    }
                    if (open == 2 && level.getBlockState(p).isAir() && level.getBlockState(p.above()).isSolid()
                            && hash01(s + 81, p.getX(), p.getZ() * 7 + y) < 0.08) {
                        level.setBlock(p, Blocks.GLOW_LICHEN.defaultBlockState().setValue(MultifaceBlock.getFaceProperty(Direction.UP), true), DETAIL_FLAGS);
                    }
                }
            }
        }
    }

    private static boolean isStrata(BlockState state) {
        for (BlockState b : STRATA) {
            if (state == b) {
                return true;
            }
        }
        return false;
    }

    /** On the shingle at the back of the cave: what is left of a lifeboat, a chest, a skull. */
    private void lifeboat(ServerLevel level, Job j, long s) {
        int sea = level.getSeaLevel();
        double a = caveAngle(s);
        Direction outward = Direction.getApproximateNearest(Math.cos(a), 0.0, Math.sin(a));
        Direction across = outward.getClockWise();
        // the dry shelf (the step up at the back), a little to the side if the rock bulges
        BlockPos keel = null;
        for (int t = 0; t < 12 && keel == null; t++) {
            double along = CAVE_AT - 8.0 + (t % 3) * 0.7;
            double lat = (t / 3 % 2 == 0 ? 1 : -1) * (t / 6) * 1.5;
            BlockPos p = caveSpot(j, s, along, lat, sea + 1);
            if (level.getBlockState(p).isAir() && level.getBlockState(p.below()).isSolid()
                    && level.getBlockState(p.relative(across, 3)).isAir() && level.getBlockState(p.relative(across, -3)).isAir()) {
                keel = p;
            }
        }
        if (keel == null) {
            Naufraghi.LOGGER.warn("No room for the lifeboat in the sea cave");
            return;
        }
        buildLifeboat(level, keel, outward, s);
    }

    /**
     * The lifeboat lying across {@code outward} with its chest on {@code keel}: in the sea cave, or alone
     * where somebody puts it by command. In the water its planks are waterlogged.
     */
    static void buildLifeboat(ServerLevel level, BlockPos keel, Direction outward, long s) {
        Direction across = outward.getClockWise();
        for (int i = -3; i <= 3; i++) {
            BlockPos p = keel.relative(across, i);
            if (Math.abs(i) == 3) {
                // bow and stern
                putWet(level, p, Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, i > 0 ? across : across.getOpposite()));
            } else if (i != 0) {
                putWet(level, p, Blocks.SPRUCE_SLAB.defaultBlockState());
            }
            // the sides, one plank stove in on each
            if (Math.abs(i) <= 2) {
                BlockPos side = p.relative(outward);
                if (i != 1 && open(level, side) && level.getBlockState(side.below()).isSolid()) {
                    putWet(level, side, Blocks.SPRUCE_PLANKS.defaultBlockState());
                }
                BlockPos other = p.relative(outward.getOpposite());
                if (i != -2 && open(level, other) && level.getBlockState(other.below()).isSolid()) {
                    putWet(level, other, Blocks.SPRUCE_SLAB.defaultBlockState());
                }
            }
        }
        // the stump of the mast, and the chest where the oarsman sat
        BlockPos mast = keel.relative(across, -1).above();
        if (open(level, mast)) {
            putWet(level, mast, Blocks.SPRUCE_FENCE.defaultBlockState());
        }
        putWet(level, keel, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, outward));
        RandomizableContainer.setBlockEntityLootTable(level, RandomSource.create(s), keel, LIFEBOAT_LOOT);
        // whoever came ashore in it (a skull cannot lie under water: then only the bones)
        BlockPos skull = keel.relative(outward, -1).relative(across, -4);
        if (level.getBlockState(skull).isAir() && level.getBlockState(skull.below()).isSolid()) {
            level.setBlock(skull, Blocks.SKELETON_SKULL.defaultBlockState().setValue(SkullBlock.ROTATION, (int) (hash01(s, 9, 9) * 16)), DETAIL_FLAGS);
        }
        BlockPos bone = keel.relative(outward, 2).relative(across, 3).below();
        if (level.getBlockState(bone).is(Blocks.GRAVEL) || level.getBlockState(bone).is(Blocks.SAND)) {
            level.setBlock(bone, Blocks.BONE_BLOCK.defaultBlockState().setValue(RotatedPillarBlock.AXIS, across.getAxis()), DETAIL_FLAGS);
        }
    }

    /** Air, or the sea's water: room for a plank of a boat. */
    static boolean open(ServerLevel level, BlockPos p) {
        BlockState here = level.getBlockState(p);
        return here.isAir() || here.is(Blocks.WATER);
    }

    /** Sets a block, waterlogged if it goes where the water is (and can be). */
    static void putWet(ServerLevel level, BlockPos p, BlockState state) {
        if (state.hasProperty(BlockStateProperties.WATERLOGGED)) {
            state = state.setValue(BlockStateProperties.WATERLOGGED, level.getFluidState(p).is(Fluids.WATER));
        }
        level.setBlock(p, state, DETAIL_FLAGS);
    }

    // ---------------------------------------------------------------- put by command

    /**
     * The hut on stilts alone round {@code at} (x and z; {@code /place structure naufraghi:palafitta}), its open
     * front towards {@code front}: over the water three blocks above the sea, like the one on the mangroves; on
     * land, three above the highest ground under it.
     */
    public static void placeHut(ServerLevel level, BlockPos at, Direction front) {
        Direction right = front.getClockWise();
        int top = level.getSeaLevel();
        for (int i = -2; i <= 2; i++) {
            for (int j = -2; j <= 3; j++) {
                BlockPos p = at(at, right, front, i, 0, j);
                top = Math.max(top, ground(level, p.getX(), p.getZ()));
            }
        }
        int deck = top + 3;
        // room for it: nothing (a branch, a bush) left inside the walls or the roof
        for (int i = -2; i <= 2; i++) {
            for (int j = -2; j <= 2; j++) {
                for (int y = deck; y <= deck + 3; y++) {
                    BlockPos p = at(at, right, front, i, y, j);
                    if (!level.getBlockState(p).isAir()) {
                        level.setBlock(p, Blocks.AIR.defaultBlockState(), DETAIL_FLAGS);
                    }
                }
            }
        }
        buildHut(level, new BlockPos(at.getX(), 0, at.getZ()), front, deck, placedSeed(level, at, 1));
        Naufraghi.LOGGER.info("A hut on stilts was put at {} (deck at {}) by command", at.toShortString(), deck);
    }

    /**
     * The smashed lifeboat alone at {@code at} (x and z; {@code /place structure naufraghi:scialuppa}), lying
     * across {@code outward} with its chest facing that way: on the ground, or on the sea floor (sunk).
     */
    public static void placeLifeboat(ServerLevel level, BlockPos at, Direction outward) {
        BlockPos keel = new BlockPos(at.getX(), ground(level, at.getX(), at.getZ()), at.getZ());
        buildLifeboat(level, keel, outward, placedSeed(level, at, 2));
        Naufraghi.LOGGER.info("A lifeboat was put at {} by command", keel.toShortString());
    }

    /**
     * The first free block over the ground here: through air, water, plants, and the leaves and trunks of the
     * trees (the heightmaps stop on a palm's crown, and a boat would lie on the leaves).
     */
    static int ground(ServerLevel level, int x, int z) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(x, level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z), z);
        while (p.getY() > level.getMinY()) {
            p.move(Direction.DOWN);
            BlockState below = level.getBlockState(p);
            if (below.is(BlockTags.BLOCKS_MOTION_IN_HEIGHTMAP) && !below.is(BlockTags.LEAVES) && !below.is(BlockTags.LOGS)) {
                return p.getY() + 1;
            }
        }
        return level.getMinY();
    }

    private static long placedSeed(ServerLevel level, BlockPos at, int what) {
        return level.getSeed() * 0x9E3779B97F4A7C15L ^ BlockPos.asLong(at.getX(), 0, at.getZ()) * 0xC2B2AE3D27D4EB4FL ^ what * 0x632BE59BD9B4E019L;
    }

    /** Vines hanging down the cliff faces here and there (none over the cave's mouth). */
    private void cliffVines(ServerLevel level, Job j, long s) {
        BlockPos c = j.centre();
        int sea = level.getSeaLevel();
        int made = 0;
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int n = 0; n < 1500 && made < 70; n++) {
            double a = hash01(s, 600 + n, 1) * TAU;
            if (angDiff(a, caveAngle(s)) < 0.35 || angDiff(a, gullyAngle(s)) < 0.2) {
                continue;
            }
            double r = cliffRadius(s, a) - 1.0 + hash01(s, 600 + n, 3) * 9.0;
            int x = c.getX() + (int) Math.round(Math.cos(a) * r);
            int z = c.getZ() + (int) Math.round(Math.sin(a) * r);
            int y = sea + 6 + (int) (hash01(s, 600 + n, 2) * (C_PLATEAU - 6));
            m.set(x, y, z);
            if (!level.getBlockState(m).isAir()) {
                continue;
            }
            for (Direction dir : Direction.Plane.HORIZONTAL) {
                BlockPos wall = m.relative(dir);
                if (!level.getBlockState(wall).isFaceSturdy(level, wall, dir.getOpposite())) {
                    continue;
                }
                BlockState vine = Blocks.VINE.defaultBlockState().setValue(net.minecraft.world.level.block.VineBlock.PROPERTY_BY_DIRECTION.get(dir), true);
                int length = 3 + (int) (hash01(s, 600 + n, 4) * 9);
                BlockPos.MutableBlockPos v = m.mutable();
                for (int i = 0; i < length && v.getY() > sea && level.getBlockState(v).isAir()
                        && level.getBlockState(v.relative(dir)).isFaceSturdy(level, v.relative(dir), dir.getOpposite()); i++) {
                    level.setBlock(v, vine, DETAIL_FLAGS);
                    v.move(0, -1, 0);
                }
                made++;
                break;
            }
        }
    }

    private void cliffTrees(ServerLevel level, Job j, long s) {
        Holder<Feature> oak = tree(level, TreeFeatures.OAK);
        BlockPos c = j.centre();
        int sea = level.getSeaLevel();
        int radius = Kind.CLIFFS.radius;
        List<BlockPos> trees = new ArrayList<>();
        for (int n = 0; n < 120 && trees.size() < 5 && oak != null; n++) {
            int dx = (int) Math.round((hash01(s, 400 + n, 1) * 2.0 - 1.0) * radius * 0.55);
            int dz = (int) Math.round((hash01(s, 400 + n, 2) * 2.0 - 1.0) * radius * 0.55);
            Col col = cliffs(s, sea, dx, dz);
            if (col == null || col.zone != C_TOP) {
                continue;
            }
            BlockPos at = new BlockPos(c.getX() + dx, surface(level, c.getX() + dx, c.getZ() + dz) + 1, c.getZ() + dz);
            boolean near = false;
            for (BlockPos t : trees) {
                near |= t.distSqr(at) < 81;
            }
            if (!near && oak.value().place(level, level.getChunkSource().getGenerator(), RandomSource.create(s ^ at.asLong()), at)) {
                trees.add(at);
            }
        }
        // a few low bushes the wind keeps flat
        BlockState leaves = Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
        for (int n = 0, made = 0; n < 80 && made < 7; n++) {
            int dx = (int) Math.round((hash01(s, 500 + n, 1) * 2.0 - 1.0) * radius * 0.7);
            int dz = (int) Math.round((hash01(s, 500 + n, 2) * 2.0 - 1.0) * radius * 0.7);
            Col col = cliffs(s, sea, dx, dz);
            if (col == null || col.zone != C_TOP && col.zone != C_EDGE) {
                continue;
            }
            int x = c.getX() + dx;
            int z = c.getZ() + dz;
            BlockPos base = new BlockPos(x, surface(level, x, z) + 1, z);
            if (!level.getBlockState(base).isAir()) {
                continue;
            }
            for (int ox = -1; ox <= 1; ox++) {
                for (int oz = -1; oz <= 1; oz++) {
                    BlockPos p = base.offset(ox, 0, oz);
                    if ((ox == 0 || oz == 0 || hash01(s + 90, p.getX(), p.getZ()) < 0.4) && level.getBlockState(p).isAir()
                            && level.getBlockState(p.below()).isSolid()) {
                        level.setBlock(p, leaves, DETAIL_FLAGS);
                    }
                }
            }
            if (level.getBlockState(base.above()).isAir()) {
                level.setBlock(base.above(), leaves, DETAIL_FLAGS);
            }
            made++;
        }
    }

    /** The gulls of the colony, on the edge of the cliffs. */
    private void gulls(ServerLevel level, Job j, long s) {
        BlockPos c = j.centre();
        int radius = Kind.CLIFFS.radius;
        for (int i = 0; i < 8; i++) {
            double a = hash01(s, 600 + i, 1) * TAU;
            double r = radius * (0.68 + 0.08 * hash01(s, 600 + i, 2));
            int x = c.getX() + (int) Math.round(Math.cos(a) * r);
            int z = c.getZ() + (int) Math.round(Math.sin(a) * r);
            Seagull gull = ModEntities.SEAGULL.create(level, EntitySpawnReason.STRUCTURE);
            if (gull != null) {
                gull.snapTo(x + 0.5, surface(level, x, z) + 1.0, z + 0.5, (float) Math.toDegrees(a), 0.0F);
                gull.setPersistenceRequired();
                level.addFreshEntity(gull);
            }
        }
    }

    // ------------------------------------------- the volcano's details

    /** Vents of steam and sulfur: six on the upper slopes, four on the floor of the crater. */
    private void fumaroles(ServerLevel level, Job j, long s) {
        BlockPos c = j.centre();
        int sea = level.getSeaLevel();
        int radius = Kind.VOLCANO.radius;
        int slope = 0;
        int crater = 0;
        for (int n = 0; n < 160 && (slope < 6 || crater < 4); n++) {
            double a = hash01(s, 700 + n, 1) * TAU;
            boolean inCrater = n % 2 == 1;
            double d = inCrater ? V_RING_D + 0.005 + 0.025 * hash01(s, 700 + n, 2) : 1.0 - (0.55 + 0.33 * hash01(s, 700 + n, 2)) * (1.0 - V_RIM);
            int dx = (int) Math.round(Math.cos(a) * d * radius);
            int dz = (int) Math.round(Math.sin(a) * d * radius);
            Col col = volcano(s, sea, dx, dz);
            if (col == null || (inCrater ? crater >= 4 || col.zone != V_FLOOR : slope >= 6 || col.zone != V_SLOPE)) {
                continue;
            }
            int x = c.getX() + dx;
            int z = c.getZ() + dz;
            int y = surface(level, x, z);
            if (!level.getBlockState(new BlockPos(x, y, z)).getFluidState().isEmpty()) {
                continue;
            }
            level.setBlock(new BlockPos(x, y, z), ModBlocks.FUMAROLE.defaultBlockState(), DETAIL_FLAGS);
            for (int ox = -2; ox <= 2; ox++) {
                for (int oz = -2; oz <= 2; oz++) {
                    if (ox == 0 && oz == 0 || ox * ox + oz * oz > 5 || hash01(s + 100 + n, ox, oz) > 0.55) {
                        continue;
                    }
                    int sy = surface(level, x + ox, z + oz);
                    BlockPos p = new BlockPos(x + ox, sy, z + oz);
                    BlockState old = level.getBlockState(p);
                    if (old.getFluidState().isEmpty() && old.isSolid() && !old.is(ModBlocks.FUMAROLE) && Math.abs(sy - y) <= 2) {
                        level.setBlock(p, ModBlocks.SULFUR_CRUST.defaultBlockState(), DETAIL_FLAGS);
                    }
                }
            }
            if (inCrater) {
                crater++;
            } else {
                slope++;
            }
        }
    }

    /** Three or four palms on the green side, by the sea. */
    private void volcanoPalms(ServerLevel level, Job j, long s) {
        BlockPos c = j.centre();
        int sea = level.getSeaLevel();
        int radius = Kind.VOLCANO.radius;
        List<BlockPos> palms = new ArrayList<>();
        for (int n = 0; n < 80 && palms.size() < 4; n++) {
            double a = greenAngle(s) + (hash01(s, 800 + n, 1) - 0.5) * 1.1;
            double d = 0.9 + 0.08 * hash01(s, 800 + n, 2);
            int dx = (int) Math.round(Math.cos(a) * d * radius);
            int dz = (int) Math.round(Math.sin(a) * d * radius);
            Col col = volcano(s, sea, dx, dz);
            if (col == null || col.zone != V_GREEN && col.zone != V_BEACH) {
                continue;
            }
            int x = c.getX() + dx;
            int z = c.getZ() + dz;
            BlockPos ground = new BlockPos(x, surface(level, x, z), z);
            boolean near = false;
            for (BlockPos o : palms) {
                near |= o.distSqr(ground) < 49;
            }
            if (near || !level.getBlockState(ground).getFluidState().isEmpty() || ground.getY() < sea) {
                continue;
            }
            level.setBlock(ground, Blocks.SAND.defaultBlockState(), DETAIL_FLAGS);
            if (PalmGrower.place(level, ground.above(), RandomSource.create(s ^ ground.asLong()), 0.35F, false)) {
                palms.add(ground);
            }
        }
    }

    // ------------------------------------------- plants (all three)

    private void plants(ServerLevel level, Job j, long s) {
        Kind k = j.kind;
        BlockPos c = j.centre();
        int sea = level.getSeaLevel();
        int box = k.box();
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int dx = -box; dx <= box; dx++) {
            for (int dz = -box; dz <= box; dz++) {
                Col col = shape(k, s, sea, dx, dz);
                if (col == null) {
                    continue;
                }
                int x = c.getX() + dx;
                int z = c.getZ() + dz;
                double h = hash01(s + 120, x, z);
                int top = surface(level, x, z);
                p.set(x, top, z);
                BlockState ground = level.getBlockState(p);
                BlockPos above = p.above();
                if (ground.is(Blocks.WATER)) {
                    // the water: lily pads in the mangroves' creeks, sea grass on the bottom
                    if (k == Kind.MANGROVES && (col.zone == M_CREEK || col.zone == M_POOL) && h < 0.08 && top == sea - 1
                            && level.getBlockState(above).isAir()) {
                        level.setBlock(above, Blocks.LILY_PAD.defaultBlockState(), DETAIL_FLAGS);
                    }
                    int floor = level.getHeight(Heightmap.Types.OCEAN_FLOOR, x, z);
                    BlockPos grass = new BlockPos(x, floor, z);
                    if (floor <= sea - 2 && hash01(s + 121, x, z) < (k == Kind.MANGROVES ? 0.15 : 0.06)
                            && level.getBlockState(grass).is(Blocks.WATER) && level.getBlockState(grass.below()).isSolid()) {
                        level.setBlock(grass, Blocks.SEAGRASS.defaultBlockState(), DETAIL_FLAGS);
                    }
                    continue;
                }
                if (!level.getBlockState(above).isAir()) {
                    continue;
                }
                BlockState plant = null;
                if (ground.is(Blocks.GRASS_BLOCK)) {
                    if (k == Kind.VOLCANO) {
                        plant = h < 0.18 ? Blocks.SHORT_DRY_GRASS.defaultBlockState() : h < 0.3 ? Blocks.SHORT_GRASS.defaultBlockState()
                                : h < 0.34 ? Blocks.TALL_DRY_GRASS.defaultBlockState() : h < 0.36 ? Blocks.BUSH.defaultBlockState() : null;
                    } else if (k == Kind.CLIFFS) {
                        if (col.zone == C_TOP || col.zone == C_EDGE) {
                            plant = h < 0.3 ? Blocks.SHORT_GRASS.defaultBlockState() : h < 0.34 ? Blocks.TALL_GRASS.defaultBlockState()
                                    : h < 0.38 ? Blocks.FERN.defaultBlockState() : h < 0.39 ? Blocks.POPPY.defaultBlockState()
                                    : h < 0.402 ? Blocks.DANDELION.defaultBlockState() : h < 0.408 ? Blocks.CORNFLOWER.defaultBlockState()
                                    : h < 0.418 && col.zone == C_TOP
                                    ? Blocks.SWEET_BERRY_BUSH.defaultBlockState().setValue(SweetBerryBushBlock.AGE, h < 0.414 ? 3 : 2) : null;
                        }
                    } else {
                        plant = h < 0.32 ? Blocks.SHORT_GRASS.defaultBlockState() : h < 0.42 ? Blocks.FERN.defaultBlockState()
                                : h < 0.45 ? Blocks.TALL_GRASS.defaultBlockState() : h < 0.465 ? Blocks.FIREFLY_BUSH.defaultBlockState()
                                : h < 0.49 ? Blocks.BUSH.defaultBlockState() : null;
                    }
                } else if (ground.is(Blocks.COARSE_DIRT) && k == Kind.VOLCANO) {
                    plant = h < 0.04 ? Blocks.DEAD_BUSH.defaultBlockState() : h < 0.1 ? Blocks.SHORT_DRY_GRASS.defaultBlockState() : null;
                } else if ((ground.is(Blocks.MUD) || ground.is(Blocks.MOSS_BLOCK)) && k == Kind.MANGROVES) {
                    plant = h < (top > sea - 1 ? 0.1 : 0.04) ? Blocks.MOSS_CARPET.defaultBlockState() : null;
                }
                if (plant == null) {
                    continue;
                }
                if (plant.getBlock() instanceof DoublePlantBlock) {
                    if (level.getBlockState(above.above()).isAir()) {
                        DoublePlantBlock.placeAt(level, plant, above, DETAIL_FLAGS);
                    }
                } else if (plant.canSurvive(level, above)) {
                    level.setBlock(above, plant, DETAIL_FLAGS);
                }
            }
        }
    }

    // ------------------------------------------- the biome

    void biome(ServerLevel level, Job j, long s, ResourceKey<Biome> key) {
        int sea = level.getSeaLevel();
        this.biome(level, j, s, key, col -> col.top >= sea - 4);
    }

    /** The island's biome painted on the quarters (4x4 columns) whose middle column {@code inside} says are the island's. */
    void biome(ServerLevel level, Job j, long s, ResourceKey<Biome> key, java.util.function.Predicate<Col> isInside) {
        Kind k = j.kind;
        Optional<Holder.Reference<Biome>> biome = level.registryAccess().lookupOrThrow(Registries.BIOME).get(key);
        if (biome.isEmpty()) {
            Naufraghi.LOGGER.warn("The biome {} is missing: the {} island keeps the sea's", key, k.id);
            return;
        }
        BlockPos c = j.centre();
        int sea = level.getSeaLevel();
        int box = k.box();
        // which quarters (4x4 columns) are the island's: decided once, not for every height
        LongOpenHashSet inside = new LongOpenHashSet();
        for (int qx = QuartPos.fromBlock(c.getX() - box); qx <= QuartPos.fromBlock(c.getX() + box); qx++) {
            for (int qz = QuartPos.fromBlock(c.getZ() - box); qz <= QuartPos.fromBlock(c.getZ() + box); qz++) {
                Col col = shape(k, s, sea, QuartPos.toBlock(qx) + 2 - c.getX(), QuartPos.toBlock(qz) + 2 - c.getZ());
                if (col != null && isInside.test(col)) {
                    inside.add(ChunkPos.pack(qx, qz));
                }
            }
        }
        Holder<Biome> fill = biome.get();
        List<ChunkAccess> chunks = new ArrayList<>();
        for (int cx = (c.getX() - box) >> 4; cx <= (c.getX() + box) >> 4; cx++) {
            for (int cz = (c.getZ() - box) >> 4; cz <= (c.getZ() + box) >> 4; cz++) {
                ChunkAccess chunk = level.getChunk(cx, cz);
                chunk.fillBiomesFromNoise((qx, qy, qz) -> inside.contains(ChunkPos.pack(qx, qz)) ? fill : chunk.getNoiseBiome(qx, qy, qz));
                chunk.markUnsaved();
                chunks.add(chunk);
            }
        }
        level.getChunkSource().chunkMap.resendBiomesForChunks(chunks);
    }

    // ---------------------------------------------------------------- the chart

    /** The captain's sea chart: a locked map 1024 blocks across, centred on the camp, the three islands on it. */
    public static ItemStack chart(ServerLevel level) {
        Islands d = get(level.getServer());
        MapId id = d.chartMap(level);
        if (d.painted >= PIXELS && !d.wreckDrawn) {
            MapItemSavedData data = level.getMapData(id);
            if (data != null) {
                d.drawWreck(level, data);
            }
        }
        ItemStack stack = new ItemStack(Items.FILLED_MAP);
        stack.set(DataComponents.MAP_ID, id);
        stack.set(DataComponents.ITEM_NAME, Component.translatable("item.naufraghi.sea_chart"));
        return stack;
    }

    private MapId chartMap(ServerLevel level) {
        this.ensureHome(level);
        if (this.chart >= 0 && level.getMapData(new MapId(this.chart)) != null) {
            return new MapId(this.chart);
        }
        BlockPos h = this.home();
        CompoundTag t = new CompoundTag();
        t.putString("dimension", "minecraft:overworld");
        t.putInt("xCenter", h.getX());
        t.putInt("zCenter", h.getZ());
        t.putByte("scale", CHART_SCALE);
        t.putByteArray("colors", new byte[PIXELS]);
        t.putBoolean("trackingPosition", true);
        t.putBoolean("unlimitedTracking", true);
        t.putBoolean("locked", true);
        MapItemSavedData data = MapItemSavedData.CODEC.parse(NbtOps.INSTANCE, t).getOrThrow();
        MapId id = level.getFreeMapId();
        level.setMapData(id, data);
        this.chart = id.id();
        this.painted = 0;
        this.wreckDrawn = false;
        this.setDirty();
        return id;
    }

    /** A few rows of the chart per tick, once the islands are up. */
    private void paint(ServerLevel level) {
        if (this.chart < 0 || this.painted >= PIXELS) {
            return;
        }
        MapItemSavedData data = level.getMapData(new MapId(this.chart));
        if (data == null) {
            this.chart = -1;
            return;
        }
        if (this.heights == null) {
            this.heights = new int[PIXELS];
            Arrays.fill(this.heights, Integer.MIN_VALUE);
        }
        long start = System.nanoTime();
        while (this.painted < PIXELS) {
            int px = this.painted % 128;
            int pz = this.painted / 128;
            data.setColor(px, pz, this.pixel(level, px, pz));
            this.painted++;
            if ((this.painted & 7) == 0 && System.nanoTime() - start > PAINT_NS) {
                break;
            }
        }
        if (this.painted >= PIXELS) {
            this.heights = null;
            this.drawWreck(level, data);
            Naufraghi.LOGGER.info("The sea chart is drawn");
        }
        this.setDirty();
    }

    private record Sample(MapColor colour, int height, int depth) {
    }

    private byte pixel(ServerLevel level, int px, int pz) {
        int[] cache = this.heights;
        Sample here = this.sample(level, px, pz);
        cache[px + pz * 128] = here.height;
        if (here.depth >= 0) {
            double f = here.depth * 0.1 + ((px + pz) & 1) * 0.2;
            return MapColor.WATER.getPackedId(f < 0.5 ? MapColor.Brightness.HIGH : f > 0.9 ? MapColor.Brightness.LOW : MapColor.Brightness.NORMAL);
        }
        int north = here.height;
        if (pz > 0) {
            int i = px + (pz - 1) * 128;
            if (cache[i] == Integer.MIN_VALUE) {
                cache[i] = this.sample(level, px, pz - 1).height;
            }
            north = cache[i];
        }
        double diff = (here.height - north) * 4.0 / (CHART_SCALE + 4) + (((px + pz) & 1) - 0.5) * 0.4;
        return here.colour.getPackedId(diff > 0.6 ? MapColor.Brightness.HIGH : diff < -0.6 ? MapColor.Brightness.LOW : MapColor.Brightness.NORMAL);
    }

    private Sample sample(ServerLevel level, int px, int pz) {
        BlockPos h = this.home();
        int scale = 1 << CHART_SCALE;
        int x = h.getX() + (px - 64) * scale + scale / 2;
        int z = h.getZ() + (pz - 64) * scale + scale / 2;
        int sea = level.getSeaLevel();
        for (Job j : this.jobs()) {
            // an island put by command is drawn once it is up (the three of the plan: as soon as they are decided)
            if (j.centre == NO_POS || j.extra && j.stage != DONE) {
                continue;
            }
            Kind k = j.kind;
            int dx = x - BlockPos.getX(j.centre);
            int dz = z - BlockPos.getZ(j.centre);
            if (Math.abs(dx) > k.box() || Math.abs(dz) > k.box()) {
                continue;
            }
            Col col = shape(k, this.seedOf(j), sea, dx, dz);
            if (col == null) {
                continue;
            }
            MapColor colour = chartColour(j, col, sea, x, z);
            return colour == null ? new Sample(MapColor.WATER, col.top, Math.max(0, sea - 1 - col.top)) : new Sample(colour, col.top, -1);
        }
        int floor = floorTop(level, x, z);
        if (floor < sea - 1) {
            return new Sample(MapColor.WATER, floor, sea - 1 - floor);
        }
        MapColor colour = null;
        if (level.getChunkSource().getChunkNow(x >> 4, z >> 4) != null) {
            BlockPos top = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) - 1, z);
            colour = level.getBlockState(top).getMapColor(level, top);
            if (colour == MapColor.NONE) {
                colour = null;
            }
        }
        if (colour == null) {
            colour = floor <= sea + 1 ? MapColor.SAND : MapColor.GRASS;
        }
        return new Sample(colour, floor, -1);
    }

    /** How an island looks from above, in the chart's few colours (null = water over it). */
    private static @Nullable MapColor chartColour(Job j, Col col, int sea, int x, int z) {
        if (col.top < sea - 1 && j.kind.ordinal() <= Kind.VOLCANO.ordinal()) {
            return null;
        }
        return switch (j.kind) {
            case VOLCANO -> switch (col.zone) {
                case V_LAKE -> MapColor.FIRE;
                case V_RING -> MapColor.COLOR_RED;
                case V_FLOOR, V_WALL, V_FLOW, V_DELTA -> MapColor.COLOR_BLACK;
                case V_GREEN -> MapColor.GRASS;
                case V_BEACH -> MapColor.STONE;
                case V_SEA -> null;
                default -> col.u > 0.6 ? MapColor.COLOR_GRAY : MapColor.STONE;
            };
            case CLIFFS -> switch (col.zone) {
                case C_TOP, C_EDGE -> MapColor.GRASS;
                case C_LEDGE, C_STACK -> MapColor.SNOW;
                case C_SHORE, C_GULLY -> MapColor.STONE;
                default -> null;
            };
            case MANGROVES -> {
                if (nearTar(j, x, z, 3.0)) {
                    yield MapColor.COLOR_BLACK;
                }
                yield switch (col.zone) {
                    case M_LAND -> col.top >= sea + 1 ? MapColor.PLANT : MapColor.GRASS;
                    case M_FLAT -> MapColor.DIRT;
                    default -> null;
                };
            }
            default -> Isles.chartColour(j, col, sea, x, z);
        };
    }

    /**
     * An island put by command has just risen: if the chart is already drawn, its square is drawn again (if
     * the chart is still being drawn, it will get there by itself). The wreck goes back on top.
     */
    private void repaint(ServerLevel level, Job j) {
        if (this.chart < 0 || this.painted < PIXELS) {
            return;
        }
        MapItemSavedData data = level.getMapData(new MapId(this.chart));
        if (data == null) {
            return;
        }
        BlockPos h = this.home();
        BlockPos c = j.centre();
        int scale = 1 << CHART_SCALE;
        int box = j.kind.box();
        int px0 = Math.max(0, Math.floorDiv(c.getX() - box - h.getX(), scale) + 64 - 1);
        int px1 = Math.min(127, Math.floorDiv(c.getX() + box - h.getX(), scale) + 64 + 1);
        int pz0 = Math.max(0, Math.floorDiv(c.getZ() - box - h.getZ(), scale) + 64 - 1);
        int pz1 = Math.min(127, Math.floorDiv(c.getZ() + box - h.getZ(), scale) + 64 + 1);
        if (px0 > px1 || pz0 > pz1) {
            return; // off the chart
        }
        this.heights = new int[PIXELS];
        Arrays.fill(this.heights, Integer.MIN_VALUE);
        for (int pz = pz0; pz <= pz1; pz++) {
            for (int px = px0; px <= px1; px++) {
                data.setColor(px, pz, this.pixel(level, px, pz));
            }
        }
        this.heights = null;
        this.drawWreck(level, data);
    }

    /** The wreck has moved (put again by command): it is drawn again where it is now, next time the chart is asked for. */
    public void forgetWreck() {
        this.wreckDrawn = false;
        this.setDirty();
    }

    /** The wreck on the chart, in the brown of its planks. */
    private void drawWreck(ServerLevel level, MapItemSavedData data) {
        Wreck.View v = Wreck.view(level);
        if (!v.placed()) {
            return;
        }
        BlockPos h = this.home();
        int scale = 1 << CHART_SCALE;
        for (int tx = 0; tx < WreckLayout.SIZE_X; tx += 2) {
            int half = WreckLayout.HALF_WIDTH[tx];
            for (int tz = WreckLayout.CENTRE_Z - half; half >= 0 && tz <= WreckLayout.CENTRE_Z + half; tz += 2) {
                BlockPos w = WreckMask.toWorld(v.origin(), v.rotation(), tx, 0, tz);
                int px = Math.floorDiv(w.getX() - h.getX(), scale) + 64;
                int pz = Math.floorDiv(w.getZ() - h.getZ(), scale) + 64;
                if (px >= 0 && px < 128 && pz >= 0 && pz < 128) {
                    data.setColor(px, pz, MapColor.WOOD.getPackedId(MapColor.Brightness.NORMAL));
                }
            }
        }
        this.wreckDrawn = true;
        this.setDirty();
    }

    // ---------------------------------------------------------------- the test commands

    public List<String> status() {
        List<String> out = new ArrayList<>();
        if (this.home == NO_POS) {
            out.add("Isole: niente ancora (il piano parte al prossimo tick)");
            return out;
        }
        BlockPos h = this.home();
        for (Job j : this.jobs()) {
            Kind k = j.kind;
            String where = j.centre == NO_POS ? "posto da decidere"
                    : BlockPos.getX(j.centre) + " " + BlockPos.getZ(j.centre) + ", "
                    + Math.round(Math.hypot(BlockPos.getX(j.centre) - h.getX(), BlockPos.getZ(j.centre) - h.getZ())) + " blocchi dal campo";
            String progress = "";
            if (j.stage == TERRAIN) {
                int w = 2 * k.box() + 1;
                progress = " " + (int) (this.cursor * 100L / ((long) w * w)) + "%";
            } else if (j.stage == DETAILS) {
                progress = " (passo " + this.detail + ")";
            }
            out.add((j.extra ? k.id + " (messa col comando)" : k.id) + ": " + where + " - " + STAGE_NAMES[Math.min(j.stage, DONE)] + progress
                    + (j.centre != NO_POS && k.ordinal() > Kind.VOLCANO.ordinal() ? Isles.places(j, this.seedOf(j)) : ""));
        }
        out.add("Carta nautica: " + (this.chart < 0 ? "non ancora" : "mappa " + this.chart + ", disegnata al " + Math.min(100, this.painted * 100 / PIXELS) + "%"));
        return out;
    }

    /** Where a player is put by the test command: somewhere to stand on the island. */
    public @Nullable Vec3 visit(ServerLevel level, Kind k) {
        BlockPos c = this.centre(k);
        if (c == null) {
            return null;
        }
        if (k.ordinal() > Kind.VOLCANO.ordinal()) {
            return Isles.visit(level, this.plan[k.ordinal()], this.seedOf(k));
        }
        int x = c.getX();
        int z = c.getZ();
        if (k == Kind.VOLCANO) {
            double a = greenAngle(this.seedOf(k));
            x += (int) Math.round(Math.cos(a) * k.radius * 0.93);
            z += (int) Math.round(Math.sin(a) * k.radius * 0.93);
        } else if (k == Kind.MANGROVES && this.plan[k.ordinal()].hut != NO_POS) {
            BlockPos hutAt = BlockPos.of(this.plan[k.ordinal()].hut);
            return new Vec3(hutAt.getX() + 0.5, hutAt.getY(), hutAt.getZ() + 0.5);
        }
        level.getChunk(x >> 4, z >> 4);
        return new Vec3(x + 0.5, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z + 0.5);
    }

    /** Just outside the sea cave's mouth (the test command). */
    /** A cell of a 2.1 building (temple, lighthouse, hideout, a boat of the graveyard) in the world, or null if it is not built yet. */
    public @Nullable BlockPos building(Kind kind, int slot, int x, int y, int z) {
        Job j = this.plan[kind.ordinal()];
        if (j == null || j.centre == NO_POS) {
            return null;
        }
        return IsleBuildings.world(j, slot, x, y, z);
    }

    public @Nullable Vec3 caveMouth(ServerLevel level) {
        Job j = this.plan[Kind.CLIFFS.ordinal()];
        if (j.centre == NO_POS) {
            return null;
        }
        return Vec3.atBottomCenterOf(caveSpot(j, this.seedOf(j), Kind.CLIFFS.radius + 6, 0.0, level.getSeaLevel()));
    }

    /** The foot of the gully (on the pebbles of its cove) and a place near its top: for the tests. */
    public @Nullable Vec3[] gully(ServerLevel level) {
        Job j = this.plan[Kind.CLIFFS.ordinal()];
        if (j.centre == NO_POS) {
            return null;
        }
        long s = this.seedOf(j);
        BlockPos c = j.centre();
        double g = gullyAngle(s);
        double[] in = {1.5, GULLY_LEN - 4.0};
        Vec3[] out = new Vec3[in.length];
        for (int k = 0; k < in.length; k++) {
            double along = cliffRadius(s, g) - in[k];
            int x = c.getX() + Mth.floor(along * Math.cos(g));
            int z = c.getZ() + Mth.floor(along * Math.sin(g));
            level.getChunk(x >> 4, z >> 4);
            out[k] = new Vec3(x + 0.5, surface(level, x, z) + 1, z + 0.5);
        }
        return out;
    }

    // ---------------------------------------------------------------- noise

    static double sq(double v) {
        return v * v;
    }

    static double angDiff(double a, double b) {
        double d = Math.abs(a - b) % TAU;
        return d > Math.PI ? TAU - d : d;
    }

    /** A number in [0, 1) from a seed and two integers. */
    static double hash01(long seed, int x, int z) {
        long h = seed ^ x * 0x9E3779B97F4A7C15L ^ z * 0xC2B2AE3D27D4EB4FL;
        h ^= h >>> 31;
        h *= 0xBF58476D1CE4E5B9L;
        h ^= h >>> 29;
        h *= 0x94D049BB133111EBL;
        h ^= h >>> 32;
        return (h >>> 11) * 0x1.0p-53;
    }

    /** Smooth value noise in [-1, 1]. */
    static double vnoise(long seed, double x, double z) {
        int ix = Mth.floor(x);
        int iz = Mth.floor(z);
        double fx = x - ix;
        double fz = z - iz;
        fx = fx * fx * (3.0 - 2.0 * fx);
        fz = fz * fz * (3.0 - 2.0 * fz);
        double a = hash01(seed, ix, iz);
        double b = hash01(seed, ix + 1, iz);
        double c = hash01(seed, ix, iz + 1);
        double d = hash01(seed, ix + 1, iz + 1);
        return Mth.lerp(fz, Mth.lerp(fx, a, b), Mth.lerp(fx, c, d)) * 2.0 - 1.0;
    }

    static double fbm(long seed, double x, double z, int octaves) {
        double sum = 0.0;
        double amp = 1.0;
        double norm = 0.0;
        for (int i = 0; i < octaves; i++) {
            sum += vnoise(seed + i * 101L, x, z) * amp;
            norm += amp;
            amp *= 0.5;
            x *= 2.03;
            z *= 2.03;
        }
        return sum / norm;
    }
}
