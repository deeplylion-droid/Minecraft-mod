package com.limiti.world;

import com.limiti.Limiti;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLevelEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.StructureTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeResolver;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.BuiltinStructures;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import net.minecraft.world.level.storage.LevelData;
import net.minecraft.world.level.storage.loot.LootTable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The special world "Fino al Warden": the same terrain as a normal world with the same seed, but the
 * first time it starts the players are moved to a village, and 40-90 blocks from it a staircase goes
 * down to a camp (beds, TNT, golden apples) right next to an ancient city placed there on purpose,
 * with deep dark all around it. The tunnel is lit and closed, the camp has no sculk sensors or
 * shriekers near it, and a short corridor (the breach) leads from the camp into the city.
 */
public final class WardenWorld {
    private WardenWorld() {
    }

    public static final ResourceKey<NoiseGeneratorSettings> SETTINGS = ResourceKey.create(Registries.NOISE_SETTINGS, Limiti.id("fino_al_warden"));
    public static final ResourceKey<LootTable> SUPPLIES = loot("warden_supplies");
    public static final ResourceKey<LootTable> ARMORY = loot("warden_armory");
    public static final ResourceKey<LootTable> CAMP = loot("warden_camp");
    public static final ResourceKey<LootTable> CAMP_EXTRA = loot("warden_camp_extra");
    public static final AttachmentType<WardenPlan> PLAN = AttachmentRegistry.create(Limiti.id("warden_plan"), b -> b.persistent(WardenPlan.CODEC));

    /** Distances of the entrance from the village, in the order they are tried. */
    private static final int[] RADII = {56, 48, 64, 72, 40, 80, 88};
    /** The deep dark goes this far around the city. */
    private static final int DARK_MARGIN = 20;
    /** Sculk sensors and shriekers are taken away this far from the line of the tunnel and of the camp. */
    private static final int QUIET_SIDE = 12;

    /** Read by the world generation threads. */
    public static volatile boolean active;
    public static volatile long cityChunk = WardenPlan.NONE;
    private static volatile WardenPlan plan = WardenPlan.EMPTY;
    private static volatile Descent descent;
    /** The box of deep dark: min x, y, z, max x, y, z (null = none). */
    private static volatile int[] region;
    private static volatile Holder<Biome> deepDark;
    private static volatile ChunkGenerator overworldGenerator;

    private static ResourceKey<LootTable> loot(String name) {
        return ResourceKey.create(Registries.LOOT_TABLE, Limiti.id("chests/" + name));
    }

    public static void init() {
        ServerLevelEvents.LOAD.register((server, level) -> {
            if (level.dimension() == Level.OVERWORLD) {
                ChunkGenerator generator = level.getChunkSource().getGenerator();
                active = isWardenGenerator(generator);
                overworldGenerator = active ? generator : null;
                plan = active ? level.getAttachedOrElse(PLAN, WardenPlan.EMPTY) : WardenPlan.EMPTY;
                cityChunk = plan.cityChunk();
                descent = active && plan.entrance() != WardenPlan.NONE ? new Descent(BlockPos.of(plan.entrance()), plan.axis()) : null;
                region = active && plan.regionMin() != WardenPlan.NONE ? box(BlockPos.of(plan.regionMin()), BlockPos.of(plan.regionMax())) : null;
                deepDark = active ? level.registryAccess().lookupOrThrow(Registries.BIOME).getOrThrow(Biomes.DEEP_DARK) : null;
            }
        });
        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            if (active && !plan.ready()) {
                try {
                    setup(server);
                } catch (RuntimeException e) {
                    Limiti.LOGGER.error("Could not prepare the world 'Fino al Warden'", e);
                }
            }
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            active = false;
            plan = WardenPlan.EMPTY;
            cityChunk = WardenPlan.NONE;
            descent = null;
            region = null;
            deepDark = null;
            overworldGenerator = null;
        });
    }

    private static int[] box(BlockPos min, BlockPos max) {
        return new int[]{min.getX(), min.getY(), min.getZ(), max.getX(), max.getY(), max.getZ()};
    }

    public static boolean isWardenGenerator(ChunkGenerator generator) {
        return generator instanceof NoiseBasedChunkGenerator noise && noise.generatorSettings().is(SETTINGS);
    }

    public static boolean isWarden(MinecraftServer server) {
        return active;
    }

    /** The plan of this world, or null if it is not a "Fino al Warden" world. */
    public static WardenPlan plan(MinecraftServer server) {
        return active ? plan : null;
    }

    /** The stairs and the camp, or null (not this kind of world, or nothing was built). */
    public static Descent descent(MinecraftServer server) {
        return active ? descent : null;
    }

    /** The middle of the city, at the height you walk there, or null. */
    public static BlockPos city(MinecraftServer server) {
        return active && plan.city() != WardenPlan.NONE ? BlockPos.of(plan.city()) : null;
    }

    // ---- world generation hooks (any thread) ----

    /** Called before the structures of a chunk are chosen: puts the planned ancient city. */
    public static void forceStructures(ChunkGenerator generator, RegistryAccess access, ChunkGeneratorStructureState state, StructureManager manager,
            ChunkAccess chunk, StructureTemplateManager templates, ResourceKey<Level> level) {
        if (!active || level != Level.OVERWORLD || chunk.getPos().pack() != cityChunk) {
            return;
        }
        Holder<Structure> holder = access.lookupOrThrow(Registries.STRUCTURE).getOrThrow(BuiltinStructures.ANCIENT_CITY);
        StructureStart old = manager.getStartForStructure(holder.value(), chunk);
        if (old != null && old.isValid()) {
            return;
        }
        StructureStart start = holder.value().generate(holder, level, access, generator, generator.getBiomeSource(),
                state.randomState().createClimateSampler(SamplerContext.EMPTY_UNCACHED), state.randomState(), templates, state.getLevelSeed(),
                chunk.getPos(), 0, chunk, b -> true);
        if (start.isValid()) {
            manager.setStartForStructure(holder.value(), start, chunk);
        }
    }

    /**
     * True if a natural structure must not appear here: other ancient cities near the planned one, and
     * trial chambers, mineshafts and strongholds near the city or across the tunnel.
     */
    public static boolean suppress(Holder<Structure> structure, ChunkPos chunk, ResourceKey<Level> level) {
        if (!active || level != Level.OVERWORLD || cityChunk == WardenPlan.NONE) {
            return false;
        }
        boolean city = structure.is(BuiltinStructures.ANCIENT_CITY);
        boolean underground = structure.is(BuiltinStructures.TRIAL_CHAMBERS) || structure.is(BuiltinStructures.MINESHAFT)
                || structure.is(BuiltinStructures.MINESHAFT_MESA) || structure.is(BuiltinStructures.STRONGHOLD);
        if (!city && !underground) {
            return false;
        }
        ChunkPos planned = ChunkPos.unpack(cityChunk);
        int near = Math.max(Math.abs(planned.x() - chunk.x()), Math.abs(planned.z() - chunk.z()));
        if (city) {
            return near <= 16;
        }
        if (near <= 14) {
            return true;
        }
        Descent d = descent;
        if (d == null) {
            return false;
        }
        int s = d.s(chunk.getMiddleBlockX(), chunk.getMiddleBlockZ());
        int l = d.l(chunk.getMiddleBlockX(), chunk.getMiddleBlockZ());
        return s >= -96 && s <= d.campEnd + 64 && Math.abs(l) <= 96;
    }

    /** Wraps the biomes of a new chunk: deep dark in the box around the city. */
    public static BiomeResolver decorateBiomes(ChunkGenerator generator, ChunkAccess chunk, BiomeResolver resolver) {
        int[] box = region;
        Holder<Biome> dark = deepDark;
        if (!active || box == null || dark == null || generator != overworldGenerator) {
            return resolver;
        }
        ChunkPos pos = chunk.getPos();
        if (pos.getMaxBlockX() < box[0] || pos.getMinBlockX() > box[3] || pos.getMaxBlockZ() < box[2] || pos.getMinBlockZ() > box[5]) {
            return resolver;
        }
        return (qx, qy, qz) -> {
            int x = QuartPos.toBlock(qx);
            int y = QuartPos.toBlock(qy);
            int z = QuartPos.toBlock(qz);
            if (x >= box[0] && x <= box[3] && y >= box[1] && y <= box[4] && z >= box[2] && z <= box[5]) {
                return dark;
            }
            return resolver.getNoiseBiome(qx, qy, qz);
        };
    }

    /**
     * After a chunk got its features and structures: around the tunnel and the camp there must be no
     * sculk sensors, shriekers or monster spawners (the camp is where people come back to life).
     */
    public static void afterDecoration(ChunkGenerator generator, WorldGenLevel level, ChunkAccess chunk) {
        Descent d = descent;
        if (!active || d == null || generator != overworldGenerator) {
            return;
        }
        ChunkPos cp = chunk.getPos();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = cp.getMinBlockX(); x <= cp.getMaxBlockX(); x++) {
            for (int z = cp.getMinBlockZ(); z <= cp.getMaxBlockZ(); z++) {
                int s = d.s(x, z);
                int l = d.l(x, z);
                if (s < 0 || s > d.campEnd + 6 || Math.abs(l) > QUIET_SIDE) {
                    continue;
                }
                int floor = d.floor(s);
                int from = Math.max(chunk.getMinY(), floor - 9);
                int to = Math.min(chunk.getMaxY(), floor + 12);
                for (int y = from; y <= to; y++) {
                    pos.set(x, y, z);
                    BlockState state = chunk.getBlockState(pos);
                    if (state.is(Blocks.SCULK_SENSOR) || state.is(Blocks.CALIBRATED_SCULK_SENSOR) || state.is(Blocks.SCULK_SHRIEKER)) {
                        level.setBlock(pos, Blocks.SCULK.defaultBlockState(), 2);
                    } else if (state.is(Blocks.SPAWNER)) {
                        level.setBlock(pos, Blocks.MOSSY_COBBLESTONE.defaultBlockState(), 2);
                    }
                }
            }
        }
    }

    // ---- first start ----

    /** A way down that works: where the stairs are, the chunk of the city, where the city starts along the line. */
    private record Choice(Descent descent, ChunkPos chunk, int first, BlockPos center, int[] region, int score) {
    }

    private static void setup(MinecraftServer server) {
        ServerLevel over = server.overworld();
        BlockPos spawn = server.getRespawnData().pos();
        Limiti.LOGGER.info("Preparing the world 'Fino al Warden' (spawn was {})", spawn.toShortString());
        Registry<Structure> structures = over.registryAccess().lookupOrThrow(Registries.STRUCTURE);
        ChunkGenerator generator = over.getChunkSource().getGenerator();
        RandomState randomState = over.getChunkSource().randomState();

        // 1. the village (only structure starts are generated here)
        BlockPos found = over.findNearestMapStructure(StructureTags.VILLAGE, spawn, 100, false);
        BlockPos center = found == null ? spawn : found;
        List<BoundingBox> village = new ArrayList<>();
        if (found != null) {
            ChunkAccess chunk = over.getChunk(SectionPos.blockToSectionCoord(found.getX()), SectionPos.blockToSectionCoord(found.getZ()),
                    ChunkStatus.STRUCTURE_STARTS);
            for (StructureStart start : chunk.getAllStarts().values()) {
                if (start.isValid() && structures.wrapAsHolder(start.getStructure()).is(StructureTags.VILLAGE) && !start.getPieces().isEmpty()) {
                    center = start.getPieces().get(0).getBoundingBox().getCenter();
                    for (StructurePiece piece : start.getPieces()) {
                        village.add(piece.getBoundingBox());
                    }
                    break;
                }
            }
        }
        Limiti.LOGGER.info("Village at {}", center.toShortString());

        // 2. the entrance of the stairs and the ancient city at their bottom (nothing is generated yet)
        Holder<Structure> city = structures.getOrThrow(BuiltinStructures.ANCIENT_CITY);
        ChunkPos spawnChunk = ChunkPos.containing(spawn);
        List<Choice> choices = new ArrayList<>();
        // first only entrances you can walk to from the village without swimming, then any
        for (int pass = 0; pass < 2 && choices.isEmpty(); pass++) {
            for (int axis : axes(center, spawn, over.getSeed())) {
                int sites = 0;
                for (int r : RADII) {
                    Descent d = site(over, generator, randomState, center, axis, r, village, pass == 0);
                    if (d == null) {
                        continue;
                    }
                    choices.addAll(cities(over, generator, randomState, city, d, spawnChunk));
                    if (!choices.isEmpty() || ++sites >= 2) {
                        break;
                    }
                }
                if (!choices.isEmpty()) {
                    break;
                }
            }
        }
        choices.sort(Comparator.comparingInt(Choice::score));

        // 3. put the city in its chunk
        Choice choice = null;
        BlockPos cityCenter = null;
        for (Choice c : choices) {
            descent = c.descent();
            cityChunk = c.chunk().pack();
            region = c.region();
            ChunkAccess chunk = over.getChunk(c.chunk().x(), c.chunk().z(), ChunkStatus.STRUCTURE_STARTS, true);
            StructureStart start = chunk == null ? null : chunk.getStartForStructure(city.value());
            if (start != null && start.isValid()) {
                choice = c;
                cityCenter = c.center();
                break;
            }
            Limiti.LOGGER.warn("The ancient city at chunk {} could not be placed", c.chunk());
        }
        if (choice == null) {
            descent = null;
            cityChunk = WardenPlan.NONE;
            region = null;
            Limiti.LOGGER.error("No place found for the way down to an ancient city near the village");
            BlockPos home = home(over, center, null);
            plan = new WardenPlan(true, home.asLong(), WardenPlan.NONE, 0, 0, 0, WardenPlan.NONE, WardenPlan.NONE, WardenPlan.NONE, WardenPlan.NONE,
                    true);
            over.setAttached(PLAN, plan);
            return;
        }
        Descent d = choice.descent();
        Limiti.LOGGER.info("Ancient city at chunk {} (centre {}), the way down starts at {} going {}, the camp is at {}, the city begins {} blocks after it",
                choice.chunk(), cityCenter.toShortString(), d.entrance().toShortString(), d.forward().getSerializedName(),
                d.campCenter().toShortString(), choice.first() - d.campEnd - 1);

        // 4. generate the chunks along the line, then build the stairs, the camp and the breach
        Set<Long> generated = new HashSet<>();
        for (int s = -4; s <= choice.first() + 16; s += 4) {
            for (int l = -4; l <= 4; l += 4) {
                BlockPos p = d.at(s, l, 0);
                ChunkPos cp = ChunkPos.containing(p);
                if (generated.add(cp.pack())) {
                    over.getChunk(cp.x(), cp.z());
                }
            }
        }
        int breach = DescentBuilder.build(over, d, choice.first(), over.getRandom());
        Limiti.LOGGER.info("Way down built: {} stairs and landings, the breach reaches the city at {}", d.stairsEnd,
                d.at(breach, 0, Descent.FLOOR + 1).toShortString());

        // 5. the spawn: in the village, looking at the entrance
        BlockPos home = home(over, center, d.entrance());
        int[] box = choice.region();
        plan = new WardenPlan(true, home.asLong(), new BlockPos(d.ex, d.top, d.ez).asLong(), d.axis, d.campStart, breach, choice.chunk().pack(),
                cityCenter.asLong(), new BlockPos(box[0], box[1], box[2]).asLong(), new BlockPos(box[3], box[4], box[5]).asLong(), true);
        over.setAttached(PLAN, plan);
        Limiti.LOGGER.info("World 'Fino al Warden' ready: home {}", home.toShortString());
    }

    /** Puts the spawn in the village (the chunk must be generated, or the height is the bottom of the world). */
    private static BlockPos home(ServerLevel over, BlockPos center, BlockPos lookAt) {
        over.getChunk(SectionPos.blockToSectionCoord(center.getX()), SectionPos.blockToSectionCoord(center.getZ()));
        int y = over.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, center.getX(), center.getZ());
        BlockPos home = new BlockPos(center.getX(), y, center.getZ());
        float yaw = 0.0F;
        if (lookAt != null) {
            yaw = (float) (Mth.atan2(lookAt.getZ() - home.getZ(), lookAt.getX() - home.getX()) * Mth.RAD_TO_DEG) - 90.0F;
        }
        over.getServer().setRespawnData(LevelData.RespawnData.of(Level.OVERWORLD, home, yaw, 0.0F));
        return home;
    }

    /** The four directions, the one going away from where the world was first generated first. */
    private static int[] axes(BlockPos village, BlockPos spawn, long seed) {
        double vx = village.getX() - spawn.getX();
        double vz = village.getZ() - spawn.getZ();
        Integer[] order = {0, 1, 2, 3};
        if (vx * vx + vz * vz < 32 * 32) {
            int first = (int) Math.floorMod(seed, 4L);
            return new int[]{first, (first + 1) % 4, (first + 3) % 4, (first + 2) % 4};
        }
        java.util.Arrays.sort(order, Comparator.comparingDouble(a -> {
            Direction dir = Descent.direction(a);
            return -(dir.getStepX() * vx + dir.getStepZ() * vz);
        }));
        return new int[]{order[0], order[1], order[2], order[3]};
    }

    /** Surface height and ocean floor height of a column, from the terrain noise (nothing is generated). */
    private static int[] heights(ChunkGenerator generator, ServerLevel over, RandomState randomState, BlockPos pos) {
        return new int[]{generator.getBaseHeight(pos.getX(), pos.getZ(), Heightmap.Types.WORLD_SURFACE_WG, over, randomState),
                generator.getBaseHeight(pos.getX(), pos.getZ(), Heightmap.Types.OCEAN_FLOOR_WG, over, randomState)};
    }

    /**
     * An entrance {@code r} blocks from the village along {@code axis}, on dry and flat enough land, or null.
     * With {@code dryWay} the way from the village to it must be dry too (no sea, river or lake to swim).
     */
    private static Descent site(ServerLevel over, ChunkGenerator generator, RandomState randomState, BlockPos village, int axis, int r,
            List<BoundingBox> houses, boolean dryWay) {
        Direction dir = Descent.direction(axis);
        int x = village.getX() + dir.getStepX() * r;
        int z = village.getZ() + dir.getStepZ() * r;
        // the line goes through the middle of a row of chunks, so the tunnel stays in one row
        if (dir.getAxis() == Direction.Axis.X) {
            z = (z >> 4 << 4) + 8;
        } else {
            x = (x >> 4 << 4) + 8;
        }
        int[] h = heights(generator, over, randomState, new BlockPos(x, 0, z));
        int top = h[1] - 1;
        if (h[0] != h[1] || top < over.getSeaLevel() - 1) {
            return null;
        }
        Descent d = new Descent(new BlockPos(x, top, z), axis);
        for (int s = -3; s <= 0; s += 3) {
            for (int l = -3; l <= 3; l += 3) {
                h = heights(generator, over, randomState, d.at(s, l, 0));
                if (h[0] != h[1] || Math.abs(h[1] - 1 - top) > 2) {
                    return null;
                }
            }
        }
        // the stairs must go into the ground, not out of it, and nothing above them is water
        for (int s = 2; s <= 12; s += 2) {
            for (int l = -2; l <= 2; l += 2) {
                h = heights(generator, over, randomState, d.at(s, l, 0));
                if (h[0] != h[1] || h[1] - 1 < d.floor(s)) {
                    return null;
                }
            }
        }
        if (dryWay) {
            int steps = Math.max(1, r / 4);
            for (int i = 2; i < steps; i++) {
                int px = village.getX() + (x - village.getX()) * i / steps;
                int pz = village.getZ() + (z - village.getZ()) * i / steps;
                h = heights(generator, over, randomState, new BlockPos(px, 0, pz));
                if (h[0] != h[1]) {
                    return null;
                }
            }
        }
        BlockPos a = d.at(-4, -4, over.getMinY());
        BlockPos b = d.at(14, 4, over.getMaxY());
        BoundingBox surface = BoundingBox.fromCorners(a, b);
        for (BoundingBox house : houses) {
            if (house.inflatedBy(4).intersects(surface)) {
                return null;
            }
        }
        return d;
    }

    /**
     * Ancient cities that could be at the bottom of these stairs: the game is asked what city each chunk
     * along the line would have, and a city is good if it stays clear of the stairs and the camp and
     * begins 8-40 blocks after the camp, right across the line.
     */
    private static List<Choice> cities(ServerLevel over, ChunkGenerator generator, RandomState randomState, Holder<Structure> city, Descent d,
            ChunkPos spawnChunk) {
        List<Choice> found = new ArrayList<>();
        Set<Long> tried = new HashSet<>();
        for (int along = d.campEnd + 24; along <= d.campEnd + 136; along += 16) {
            for (int side : new int[]{0, -16, 16, -32, 32}) {
                ChunkPos cp = ChunkPos.containing(d.at(along, side, 0));
                if (!tried.add(cp.pack()) || over.getChunkSource().getChunk(cp.x(), cp.z(), ChunkStatus.STRUCTURE_STARTS, false) != null) {
                    continue;
                }
                StructureStart start = city.value().generate(city, Level.OVERWORLD, over.registryAccess(), generator, generator.getBiomeSource(),
                        randomState.createClimateSampler(SamplerContext.EMPTY_UNCACHED), randomState, over.getStructureTemplateManager(), over.getSeed(),
                        cp, 0, over, b -> true);
                if (start.isValid() && !start.getPieces().isEmpty()) {
                    Choice c = evaluate(over, d, cp, start, spawnChunk);
                    if (c != null) {
                        found.add(c);
                    }
                }
            }
            if (found.stream().anyMatch(c -> c.score() <= 3)) {
                break;
            }
        }
        return found;
    }

    private static Choice evaluate(ServerLevel over, Descent d, ChunkPos cp, StructureStart start, ChunkPos spawnChunk) {
        int first = Integer.MAX_VALUE;
        int minX = Integer.MAX_VALUE;
        int minY = Integer.MAX_VALUE;
        int minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE;
        int maxY = Integer.MIN_VALUE;
        int maxZ = Integer.MIN_VALUE;
        for (StructurePiece piece : start.getPieces()) {
            BoundingBox b = piece.getBoundingBox();
            minX = Math.min(minX, b.minX());
            minY = Math.min(minY, b.minY());
            minZ = Math.min(minZ, b.minZ());
            maxX = Math.max(maxX, b.maxX());
            maxY = Math.max(maxY, b.maxY());
            maxZ = Math.max(maxZ, b.maxZ());
            // keep away from the chunks the game already generated around the first spawn
            int cx0 = SectionPos.blockToSectionCoord(b.minX());
            int cx1 = SectionPos.blockToSectionCoord(b.maxX());
            int cz0 = SectionPos.blockToSectionCoord(b.minZ());
            int cz1 = SectionPos.blockToSectionCoord(b.maxZ());
            int gapX = Math.max(0, Math.max(cx0 - spawnChunk.x(), spawnChunk.x() - cx1));
            int gapZ = Math.max(0, Math.max(cz0 - spawnChunk.z(), spawnChunk.z() - cz1));
            if (Math.max(gapX, gapZ) <= 8) {
                return null;
            }
            int sa = d.s(b.minX(), b.minZ());
            int sb = d.s(b.maxX(), b.maxZ());
            int la = d.l(b.minX(), b.minZ());
            int lb = d.l(b.maxX(), b.maxZ());
            int s0 = Math.min(sa, sb);
            int s1 = Math.max(sa, sb);
            int l0 = Math.min(la, lb);
            int l1 = Math.max(la, lb);
            // the stairs and the camp must stay clear of the city (with some room for the way it digs the ground)
            if (l0 <= 9 && l1 >= -9) {
                for (int s = Math.max(s0 - 4, 0); s <= Math.min(s1 + 4, d.campEnd + 1); s++) {
                    int y = d.floor(s);
                    if (b.maxY() + 2 >= y - 2 && b.minY() - 2 <= y + 7) {
                        return null;
                    }
                }
            }
            // the first piece right across the line, at the height of the floor
            if (l0 <= 1 && l1 >= -1 && b.minY() <= Descent.FLOOR + 3 && b.maxY() >= Descent.FLOOR + 1 && s0 > d.campEnd) {
                first = Math.min(first, s0);
            }
        }
        if (first == Integer.MAX_VALUE) {
            return null;
        }
        int breach = first - d.campEnd - 1;
        if (breach < 8 || breach > 40) {
            return null;
        }
        // the deep dark: around the city, and around the camp too
        for (int s = d.campStart - 12; s <= d.campEnd + 12; s += d.campEnd + 24 - d.campStart) {
            for (int l = -12; l <= 12; l += 24) {
                BlockPos p = d.at(s, l, 0);
                minX = Math.min(minX, p.getX());
                minZ = Math.min(minZ, p.getZ());
                maxX = Math.max(maxX, p.getX());
                maxZ = Math.max(maxZ, p.getZ());
            }
        }
        int[] region = {minX - DARK_MARGIN, Math.max(over.getMinY(), Math.min(minY, Descent.FLOOR) - 8), minZ - DARK_MARGIN,
                maxX + DARK_MARGIN, Math.min(-12, maxY + 8), maxZ + DARK_MARGIN};
        BoundingBox c0 = start.getPieces().get(0).getBoundingBox();
        BlockPos center = new BlockPos(c0.getCenter().getX(), c0.minY() + 3, c0.getCenter().getZ());
        return new Choice(d, cp, first, center, region, Math.abs(breach - 12));
    }
}
