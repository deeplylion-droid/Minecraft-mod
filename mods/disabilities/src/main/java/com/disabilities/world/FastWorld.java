package com.disabilities.world;

import com.disabilities.Disabilities;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLevelEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.StructureTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.BuiltinStructures;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.structures.NetherFortressPieces;
import net.minecraft.world.level.levelgen.structure.structures.StrongholdPieces;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import net.minecraft.world.level.storage.LevelData;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * The world type "Disabilità Veloce" (same terrain as a normal world for the same seed): the players start in a
 * village (the first things to sell), a ruined portal with obsidian and a flint and steel stands next to it, a
 * Nether fortress with a blaze spawner is placed near where that portal leads, a stronghold near the village
 * with half the eyes already in its End portal, and blazes and endermen always drop rods and pearls. The same
 * world as Quattro Limiti's "Fino al Drago" (ported from Minecraft Letale, with only its first zone).
 */
public final class FastWorld {
    private FastWorld() {
    }

    public static final ResourceKey<NoiseGeneratorSettings> SETTINGS = ResourceKey.create(Registries.NOISE_SETTINGS, Disabilities.id("disabilita_veloce"));
    public static final ResourceKey<Structure> RUINED_PORTAL = ResourceKey.create(Registries.STRUCTURE, Disabilities.id("ruined_portal"));
    public static final ResourceKey<LootTable> PORTAL_CHEST = ResourceKey.create(Registries.LOOT_TABLE, Disabilities.id("chests/ruined_portal"));
    public static final AttachmentType<Plan> PLAN = AttachmentRegistry.create(Disabilities.id("plan"), b -> b.persistent(Plan.CODEC));
    /** Which frames of the End portal already have an eye (north, south, east, west sides; 6 of 12). */
    public static final boolean[] EYES = {true, false, true, false, true, false, true, false, true, false, true, false};

    /** Read by the world generation threads. */
    public static volatile boolean active;
    public static volatile long fortressChunk = Plan.NONE;
    public static volatile long strongholdChunk = Plan.NONE;
    private static volatile Plan plan = Plan.EMPTY;

    public static void init() {
        ServerLevelEvents.LOAD.register((server, level) -> {
            if (level.dimension() == Level.OVERWORLD) {
                active = isFastGenerator(level.getChunkSource().getGenerator());
                plan = active ? level.getAttachedOrElse(PLAN, Plan.EMPTY) : Plan.EMPTY;
                fortressChunk = plan.fortressChunk();
                strongholdChunk = plan.strongholdChunk();
            }
        });
        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            if (active && !plan.ready()) {
                try {
                    prepare(server, server.getRespawnData().pos(), 0, true);
                } catch (RuntimeException e) {
                    Disabilities.LOGGER.error("Could not prepare the world 'Disabilità Veloce'", e);
                }
            }
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            active = false;
            plan = Plan.EMPTY;
            fortressChunk = Plan.NONE;
            strongholdChunk = Plan.NONE;
        });
        LootTableEvents.MODIFY_DROPS.register((table, context, drops) -> {
            if (!active) {
                return;
            }
            table.unwrapKey().ifPresent(key -> {
                String path = key.identifier().getPath();
                if (path.equals("entities/blaze")) {
                    atLeastOne(drops, new ItemStack(Items.BLAZE_ROD));
                } else if (path.equals("entities/enderman")) {
                    atLeastOne(drops, new ItemStack(Items.ENDER_PEARL));
                }
            });
        });
    }

    private static void atLeastOne(List<ItemStack> drops, ItemStack stack) {
        for (ItemStack drop : drops) {
            if (drop.is(stack.getItem())) {
                return;
            }
        }
        drops.add(stack);
    }

    public static boolean isFastGenerator(ChunkGenerator generator) {
        return generator instanceof NoiseBasedChunkGenerator noise && noise.generatorSettings().is(SETTINGS);
    }

    /** The plan of the fast world, or null in a normal world. */
    public static Plan plan(MinecraftServer server) {
        return active ? plan : null;
    }

    // ---- world generation hooks (any thread) ----

    /** Called before the structures of a chunk are chosen: puts the planned fortress and stronghold. */
    public static void forceStructures(ChunkGenerator generator, RegistryAccess access, ChunkGeneratorStructureState state, StructureManager manager,
            ChunkAccess chunk, StructureTemplateManager templates, ResourceKey<Level> level) {
        if (!active) {
            return;
        }
        long pos = chunk.getPos().pack();
        ResourceKey<Structure> key = null;
        if (level == Level.NETHER && pos == fortressChunk) {
            key = BuiltinStructures.FORTRESS;
        } else if (level == Level.OVERWORLD && pos == strongholdChunk) {
            key = BuiltinStructures.STRONGHOLD;
        }
        if (key == null) {
            return;
        }
        Holder<Structure> holder = access.lookupOrThrow(Registries.STRUCTURE).getOrThrow(key);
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

    /** True if a natural fortress or bastion must not appear here (too close to the planned fortress). */
    public static boolean suppress(Holder<Structure> structure, ChunkPos chunk, ResourceKey<Level> level) {
        if (!active || level != Level.NETHER || fortressChunk == Plan.NONE) {
            return false;
        }
        if (!structure.is(BuiltinStructures.FORTRESS) && !structure.is(BuiltinStructures.BASTION_REMNANT)) {
            return false;
        }
        ChunkPos planned = ChunkPos.unpack(fortressChunk);
        return Math.max(Math.abs(planned.x() - chunk.x()), Math.abs(planned.z() - chunk.z())) <= 12;
    }

    // ---- a zone ----

    /**
     * Plans the zone around {@code center}: the village, the stronghold, the ruined portal, the fortress
     * in the Nether, and the world spawn in the village looking at the portal. {@code first} = the first
     * zone of a new world (the stronghold goes away from where the world was generated). Returns false if
     * there is no village near (the zone is no good).
     */
    public static boolean prepare(MinecraftServer server, BlockPos center, int zone, boolean first) {
        ServerLevel over = server.overworld();
        ServerLevel nether = server.getLevel(Level.NETHER);
        BlockPos spawn = first ? server.getRespawnData().pos() : center;
        Disabilities.LOGGER.info("Preparing zone {} of the world 'Disabilità Veloce' around {}", zone, center.toShortString());
        Registry<Structure> structures = over.registryAccess().lookupOrThrow(Registries.STRUCTURE);

        // 1. the village (only structure starts are generated here)
        BlockPos found = over.findNearestMapStructure(StructureTags.VILLAGE, center, 60, false);
        if (found == null && !first) {
            Disabilities.LOGGER.warn("No village near {}", center.toShortString());
            return false;
        }
        BlockPos villageCenter = found == null ? spawn : found;
        List<BoundingBox> village = new ArrayList<>();
        if (found != null) {
            ChunkAccess chunk = over.getChunk(SectionPos.blockToSectionCoord(found.getX()), SectionPos.blockToSectionCoord(found.getZ()),
                    ChunkStatus.STRUCTURE_STARTS);
            for (StructureStart start : chunk.getAllStarts().values()) {
                if (start.isValid() && structures.wrapAsHolder(start.getStructure()).is(StructureTags.VILLAGE) && !start.getPieces().isEmpty()) {
                    villageCenter = start.getPieces().get(0).getBoundingBox().getCenter();
                    for (StructurePiece piece : start.getPieces()) {
                        village.add(piece.getBoundingBox());
                    }
                    break;
                }
            }
        }
        Disabilities.LOGGER.info("Village at {}", villageCenter.toShortString());

        // 2. the stronghold, before any full chunk near the village is generated
        long[] stronghold = planStronghold(over, structures, villageCenter, spawn);

        // 3. the ruined portal (full chunks from here on)
        BlockPos portal = placePortal(over, structures, villageCenter, village);
        Disabilities.LOGGER.info("Ruined portal at {}", portal == null ? "-" : portal.toShortString());

        // 4. the fortress where that portal leads
        long[] fortress = nether == null ? new long[]{Plan.NONE, Plan.NONE}
                : planFortress(nether, portal == null ? villageCenter : portal);

        // 5. the spawn: in the village, looking at the portal (the chunk must be generated, or the height is the bottom of the world)
        BlockPos home = open(over, villageCenter.getX(), villageCenter.getZ());
        float yaw = 0.0F;
        if (portal != null) {
            yaw = (float) (Mth.atan2(portal.getZ() - home.getZ(), portal.getX() - home.getX()) * Mth.RAD_TO_DEG) - 90.0F;
        }
        server.setRespawnData(LevelData.RespawnData.of(Level.OVERWORLD, home, yaw, 0.0F));
        plan = new Plan(true, zone, home.asLong(), portal == null ? Plan.NONE : portal.asLong(), fortress[0], fortress[1], stronghold[0], stronghold[1]);
        fortressChunk = plan.fortressChunk();
        strongholdChunk = plan.strongholdChunk();
        over.setAttached(PLAN, plan);
        Disabilities.LOGGER.info("Zone {} ready: home {}, fortress {}, stronghold {}", zone, home.toShortString(),
                fortress[1] == Plan.NONE ? "-" : BlockPos.of(fortress[1]).toShortString(),
                stronghold[1] == Plan.NONE ? "-" : BlockPos.of(stronghold[1]).toShortString());
        return true;
    }

    /** True if the terrain at x z (from the noise, without generating anything) is land above the sea. */
    public static boolean landFromNoise(ServerLevel over, int x, int z) {
        ChunkGenerator generator = over.getChunkSource().getGenerator();
        int floor = generator.getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, over, over.getChunkSource().randomState());
        return floor > over.getSeaLevel() + 1;
    }

    /**
     * A place in the open near the middle of the village: natural ground or a path under the feet (never the roof of
     * a house or a tree) and room around, where everybody can start and the counter fits.
     */
    private static BlockPos open(ServerLevel level, int x, int z) {
        BlockPos best = null;
        double bestScore = Double.MAX_VALUE;
        for (int dx = -24; dx <= 24; dx += 2) {
            for (int dz = -24; dz <= 24; dz += 2) {
                BlockPos at = ground(level, x + dx, z + dz);
                if (!natural(level, at)) {
                    continue;
                }
                int rough = 0;
                for (int sx = -3; sx <= 3; sx += 3) {
                    for (int sz = -3; sz <= 3; sz += 3) {
                        BlockPos side = ground(level, at.getX() + sx, at.getZ() + sz);
                        rough += Math.min(6, Math.abs(side.getY() - at.getY())) + (natural(level, side) ? 0 : 4);
                    }
                }
                double score = Math.sqrt(dx * dx + dz * dz) + rough * 2.0;
                if (score < bestScore) {
                    bestScore = score;
                    best = at;
                }
            }
        }
        return best == null ? ground(level, x, z) : best;
    }

    private static boolean natural(ServerLevel level, BlockPos feet) {
        BlockState under = level.getBlockState(feet.below());
        return (under.is(BlockTags.SUBSTRATE_OVERWORLD) || under.is(BlockTags.SAND) || under.is(Blocks.DIRT_PATH) || under.is(Blocks.SNOW_BLOCK) || under.is(Blocks.GRAVEL))
                && level.getFluidState(feet).isEmpty();
    }

    /** The first free spot on the ground at x z (the chunk is generated first). */
    public static BlockPos ground(ServerLevel level, int x, int z) {
        level.getChunk(SectionPos.blockToSectionCoord(x), SectionPos.blockToSectionCoord(z));
        return new BlockPos(x, groundY(level, x, z), z);
    }

    /** Puts a stronghold 150-260 blocks from the village, away from where the world was first generated. */
    private static long[] planStronghold(ServerLevel over, Registry<Structure> structures, BlockPos village, BlockPos spawn) {
        Holder<Structure> holder = structures.getOrThrow(BuiltinStructures.STRONGHOLD);
        double dx = village.getX() - spawn.getX();
        double dz = village.getZ() - spawn.getZ();
        double away = dx * dx + dz * dz < 256 ? over.getSeed() % 360 * Mth.DEG_TO_RAD : Math.atan2(dz, dx);
        int[] radii = {190, 220, 160, 250};
        for (int r : radii) {
            for (int k = 0; k < 14; k++) {
                double angle = away + (k % 2 == 0 ? 1 : -1) * ((k + 1) / 2) * 26.0 * Mth.DEG_TO_RAD;
                int x = village.getX() + (int) Math.round(Math.cos(angle) * r);
                int z = village.getZ() + (int) Math.round(Math.sin(angle) * r);
                if (Math.hypot(x - spawn.getX(), z - spawn.getZ()) < 210) {
                    continue;
                }
                ChunkPos cp = new ChunkPos(SectionPos.blockToSectionCoord(x), SectionPos.blockToSectionCoord(z));
                strongholdChunk = cp.pack();
                ChunkAccess chunk = over.getChunk(cp.x(), cp.z(), ChunkStatus.STRUCTURE_STARTS, true);
                StructureStart start = chunk == null ? null : chunk.getStartForStructure(holder.value());
                if (start == null || !start.isValid()) {
                    strongholdChunk = Plan.NONE;
                    continue;
                }
                for (StructurePiece piece : start.getPieces()) {
                    if (piece instanceof StrongholdPieces.PortalRoom) {
                        BlockPos room = piece.getBoundingBox().getCenter();
                        Disabilities.LOGGER.info("Stronghold at chunk {} with the portal room at {}", cp, room.toShortString());
                        return new long[]{cp.pack(), room.asLong()};
                    }
                }
                return new long[]{cp.pack(), start.getBoundingBox().getCenter().asLong()};
            }
        }
        strongholdChunk = Plan.NONE;
        Disabilities.LOGGER.warn("No place found for the stronghold near the village");
        return new long[]{Plan.NONE, Plan.NONE};
    }

    /** Places a ruined portal on land 40-90 blocks from the village center, outside the village. */
    private static BlockPos placePortal(ServerLevel over, Registry<Structure> structures, BlockPos center, List<BoundingBox> village) {
        Holder<Structure> holder = structures.get(RUINED_PORTAL).map(h -> (Holder<Structure>) h).orElse(null);
        if (holder == null) {
            Disabilities.LOGGER.error("Structure {} is missing", RUINED_PORTAL.identifier());
            return null;
        }
        ChunkGenerator generator = over.getChunkSource().getGenerator();
        int[] radii = {48, 60, 72, 40, 84, 96};
        for (int r : radii) {
            for (int k = 0; k < 12; k++) {
                double angle = (k * 30 + r) * Mth.DEG_TO_RAD;
                int x = center.getX() + (int) Math.round(Math.cos(angle) * r);
                int z = center.getZ() + (int) Math.round(Math.sin(angle) * r);
                if (!dryLand(over, x, z)) {
                    continue;
                }
                ChunkPos cp = new ChunkPos(SectionPos.blockToSectionCoord(x), SectionPos.blockToSectionCoord(z));
                StructureStart start = holder.value().generate(holder, Level.OVERWORLD, over.registryAccess(), generator, generator.getBiomeSource(),
                        over.getChunkSource().randomState().createClimateSampler(SamplerContext.EMPTY_UNCACHED), over.getChunkSource().randomState(),
                        over.getStructureTemplateManager(), over.getSeed(), cp, 0, over, b -> true);
                if (!start.isValid()) {
                    continue;
                }
                BoundingBox box = start.getBoundingBox();
                if (box.getXSpan() > 18 || box.getZSpan() > 18 || !dryLand(over, box.getCenter().getX(), box.getCenter().getZ())) {
                    continue;
                }
                boolean clash = false;
                for (BoundingBox house : village) {
                    if (house.inflatedBy(4).intersects(box)) {
                        clash = true;
                        break;
                    }
                }
                if (clash) {
                    continue;
                }
                ChunkPos min = new ChunkPos(SectionPos.blockToSectionCoord(box.minX()), SectionPos.blockToSectionCoord(box.minZ()));
                ChunkPos max = new ChunkPos(SectionPos.blockToSectionCoord(box.maxX()), SectionPos.blockToSectionCoord(box.maxZ()));
                ChunkPos.rangeClosed(min, max).forEach(c -> over.getChunk(c.x(), c.z()));
                ChunkPos.rangeClosed(min, max).forEach(c -> start.placeInChunk(over, over.structureManager(), generator, over.getRandom(),
                        new BoundingBox(c.getMinBlockX(), over.getMinY(), c.getMinBlockZ(), c.getMaxBlockX(), over.getMaxY() + 1, c.getMaxBlockZ()), c));
                return dressPortal(over, box);
            }
        }
        return null;
    }

    private static boolean dryLand(ServerLevel over, int x, int z) {
        over.getChunk(SectionPos.blockToSectionCoord(x), SectionPos.blockToSectionCoord(z));
        int surface = over.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
        int floor = over.getHeight(Heightmap.Types.OCEAN_FLOOR, x, z);
        return surface == floor && surface > over.getSeaLevel() - 2;
    }

    /** Crying obsidian becomes obsidian, the chest gets the obsidian and the flint and steel. Returns the frame's center. */
    private static BlockPos dressPortal(ServerLevel over, BoundingBox box) {
        List<BlockPos> obsidian = new ArrayList<>();
        BlockPos chest = null;
        for (BlockPos pos : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
            BlockState state = over.getBlockState(pos);
            if (state.is(Blocks.CRYING_OBSIDIAN)) {
                over.setBlock(pos, Blocks.OBSIDIAN.defaultBlockState(), 2);
                state = Blocks.OBSIDIAN.defaultBlockState();
            }
            if (state.is(Blocks.OBSIDIAN)) {
                obsidian.add(pos.immutable());
            }
            if (state.getBlock() instanceof ChestBlock) {
                BlockEntity be = over.getBlockEntity(pos);
                if (be instanceof ChestBlockEntity c) {
                    c.setLootTable(PORTAL_CHEST);
                    c.setLootTableSeed(over.getRandom().nextLong());
                    chest = pos.immutable();
                }
            }
        }
        BlockPos frame = box.getCenter();
        if (!obsidian.isEmpty()) {
            long sx = 0;
            long sy = 0;
            long sz = 0;
            for (BlockPos p : obsidian) {
                sx += p.getX();
                sy += p.getY();
                sz += p.getZ();
            }
            frame = new BlockPos((int) (sx / obsidian.size()), (int) (sy / obsidian.size()), (int) (sz / obsidian.size()));
        }
        if (chest == null) {
            int x = box.minX() - 1;
            int z = box.getCenter().getZ();
            int y = over.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            BlockPos at = new BlockPos(x, y, z);
            over.setBlock(at, Blocks.CHEST.defaultBlockState(), 2);
            if (over.getBlockEntity(at) instanceof ChestBlockEntity c) {
                c.setLootTable(PORTAL_CHEST);
                c.setLootTableSeed(over.getRandom().nextLong());
            }
            chest = at;
        }
        Disabilities.LOGGER.info("Ruined portal: {} obsidian blocks, frame center {}, chest at {}", obsidian.size(), frame.toShortString(),
                chest.toShortString());
        return frame;
    }

    /** Picks a fortress with a blaze spawner 24-80 blocks from where the portal leads in the Nether. */
    private static long[] planFortress(ServerLevel nether, BlockPos portal) {
        Holder<Structure> holder = nether.registryAccess().lookupOrThrow(Registries.STRUCTURE).getOrThrow(BuiltinStructures.FORTRESS);
        ChunkGenerator generator = nether.getChunkSource().getGenerator();
        int tx = Math.floorDiv(portal.getX(), 8);
        int tz = Math.floorDiv(portal.getZ(), 8);
        int ccx = SectionPos.blockToSectionCoord(tx);
        int ccz = SectionPos.blockToSectionCoord(tz);
        ChunkPos best = null;
        double bestScore = Double.MAX_VALUE;
        for (int dx = -6; dx <= 6; dx++) {
            for (int dz = -6; dz <= 6; dz++) {
                ChunkPos cp = new ChunkPos(ccx + dx, ccz + dz);
                StructureStart start = holder.value().generate(holder, Level.NETHER, nether.registryAccess(), generator, generator.getBiomeSource(),
                        nether.getChunkSource().randomState().createClimateSampler(SamplerContext.EMPTY_UNCACHED), nether.getChunkSource().randomState(),
                        nether.getStructureTemplateManager(), nether.getSeed(), cp, 0, nether, b -> true);
                BlockPos throne = throne(start);
                if (throne == null) {
                    continue;
                }
                double d = Math.hypot(throne.getX() - tx, throne.getZ() - tz);
                if (d < 24 || d > 80) {
                    continue;
                }
                double score = Math.abs(d - 45);
                if (score < bestScore) {
                    bestScore = score;
                    best = cp;
                }
            }
        }
        if (best == null) {
            Disabilities.LOGGER.warn("No fortress with a blaze spawner near {} {}", tx, tz);
            return new long[]{Plan.NONE, Plan.NONE};
        }
        fortressChunk = best.pack();
        ChunkAccess chunk = nether.getChunk(best.x(), best.z(), ChunkStatus.STRUCTURE_STARTS, true);
        StructureStart start = chunk == null ? null : chunk.getStartForStructure(holder.value());
        BlockPos throne = throne(start);
        if (throne == null) {
            fortressChunk = Plan.NONE;
            Disabilities.LOGGER.warn("The fortress at chunk {} could not be placed", best);
            return new long[]{Plan.NONE, Plan.NONE};
        }
        Disabilities.LOGGER.info("Fortress at chunk {} with the blaze spawner room at {}", best, throne.toShortString());
        return new long[]{best.pack(), throne.asLong()};
    }

    private static BlockPos throne(StructureStart start) {
        if (start == null || !start.isValid()) {
            return null;
        }
        for (StructurePiece piece : start.getPieces()) {
            if (piece instanceof NetherFortressPieces.MonsterThrone) {
                return piece.getBoundingBox().getCenter();
            }
        }
        return null;
    }

    /** The first free block above the ground (through snow layers and grass). */
    private static int groundY(ServerLevel level, int x, int z) {
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(x, y - 1, z);
        while (p.getY() > level.getMinY()) {
            BlockState state = level.getBlockState(p);
            if (!state.canBeReplaced() || !state.getFluidState().isEmpty()) {
                break;
            }
            p.move(Direction.DOWN);
        }
        return p.getY() + 1;
    }
}
