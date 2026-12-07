package com.natale.world;

import com.natale.Natale;
import com.natale.entity.Gift;
import com.natale.entity.ModEntities;
import com.natale.entity.Reindeer;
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
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.EndRodBlock;
import net.minecraft.world.level.block.LeavesBlock;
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
import net.minecraft.world.phys.Vec3;

/**
 * The world type "Natale Veloce" (same terrain as a normal world for the same seed): the first time it
 * starts the players are moved to a village (a snowy one if there is one), a decorated Christmas tree
 * with gifts under it and a herd of reindeer wait in the village, a ruined portal with obsidian and a
 * flint and steel stands next to it, a Nether fortress with a blaze spawner is placed near where that
 * portal leads, a stronghold is placed near the village with half the eyes already in its End portal,
 * and blazes and endermen always drop rods and pearls. Ported from Quattro Limiti's "Fino al Drago".
 */
public final class FastWorld {
    private FastWorld() {
    }

    public static final ResourceKey<NoiseGeneratorSettings> SETTINGS = ResourceKey.create(Registries.NOISE_SETTINGS, Natale.id("natale_veloce"));
    public static final ResourceKey<Structure> RUINED_PORTAL = ResourceKey.create(Registries.STRUCTURE, Natale.id("ruined_portal"));
    public static final ResourceKey<LootTable> PORTAL_CHEST = ResourceKey.create(Registries.LOOT_TABLE, Natale.id("chests/ruined_portal"));
    public static final TagKey<Structure> SNOWY_VILLAGE = TagKey.create(Registries.STRUCTURE, Natale.id("snowy_village"));
    public static final AttachmentType<Plan> PLAN = AttachmentRegistry.create(Natale.id("plan"), b -> b.persistent(Plan.CODEC));
    /** Which frames of the End portal already have an eye (north, south, east, west sides; 6 of 12). */
    public static final boolean[] EYES = {true, false, true, false, true, false, true, false, true, false, true, false};

    /** The Christmas tree: radius of each layer of leaves from the third block of the trunk up. */
    private static final double[] LAYERS = {3.3, 2.5, 2.9, 2.1, 2.4, 1.7, 1.9, 1.2, 1.4, 0.8, 0.5};
    private static final int TRUNK = 11;
    /** Free room the tree needs above the ground. */
    private static final int TREE_HEIGHT = 15;
    private static final int GIFTS = 6;
    private static final int HERD = 5;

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
                    setup(server);
                } catch (RuntimeException e) {
                    Natale.LOG.error("Could not prepare the world 'Natale Veloce'", e);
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

    // ---- first start ----

    private static void setup(MinecraftServer server) {
        ServerLevel over = server.overworld();
        ServerLevel nether = server.getLevel(Level.NETHER);
        BlockPos spawn = server.getRespawnData().pos();
        Natale.LOG.info("Preparing the world 'Natale Veloce' (spawn was {})", spawn.toShortString());
        Registry<Structure> structures = over.registryAccess().lookupOrThrow(Registries.STRUCTURE);

        // 1. the village, a snowy one if there is one (only structure starts are generated here)
        BlockPos found = over.findNearestMapStructure(SNOWY_VILLAGE, spawn, 100, false);
        if (found == null) {
            found = over.findNearestMapStructure(StructureTags.VILLAGE, spawn, 100, false);
        }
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
        Natale.LOG.info("Village at {}", center.toShortString());

        // 2. the stronghold, before any full chunk near the village is generated
        long[] stronghold = planStronghold(over, structures, center, spawn);

        // 3. the ruined portal (full chunks from here on)
        BlockPos portal = placePortal(over, structures, center, village);
        Natale.LOG.info("Ruined portal at {}", portal == null ? "-" : portal.toShortString());

        // 4. the fortress where that portal leads
        long[] fortress = nether == null ? new long[]{Plan.NONE, Plan.NONE}
                : planFortress(nether, portal == null ? center : portal);

        // 5. the Christmas tree, on the way to the portal, with gifts under it and reindeer around it
        double towards = portal == null ? over.getSeed() % 360 * Mth.DEG_TO_RAD
                : Math.atan2(portal.getZ() - center.getZ(), portal.getX() - center.getX());
        BlockPos tree = placeTree(over, center, towards, village);
        Natale.LOG.info("Christmas tree at {}", tree == null ? "-" : tree.toShortString());
        if (tree != null) {
            dressTree(over, tree);
        }

        // 6. the spawn: in the village, looking at the portal (the chunk must be generated, or the height is the bottom of the world)
        over.getChunk(SectionPos.blockToSectionCoord(center.getX()), SectionPos.blockToSectionCoord(center.getZ()));
        int y = over.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, center.getX(), center.getZ());
        BlockPos home = new BlockPos(center.getX(), y, center.getZ());
        BlockPos look = portal != null ? portal : tree;
        float yaw = 0.0F;
        if (look != null) {
            yaw = (float) (Mth.atan2(look.getZ() - home.getZ(), look.getX() - home.getX()) * Mth.RAD_TO_DEG) - 90.0F;
        }
        server.setRespawnData(LevelData.RespawnData.of(Level.OVERWORLD, home, yaw, 0.0F));
        plan = new Plan(true, home.asLong(), portal == null ? Plan.NONE : portal.asLong(), fortress[0], fortress[1], stronghold[0], stronghold[1],
                tree == null ? Plan.NONE : tree.asLong());
        over.setAttached(PLAN, plan);
        Natale.LOG.info("World 'Natale Veloce' ready: home {}, fortress {}, stronghold {}", home.toShortString(),
                fortress[1] == Plan.NONE ? "-" : BlockPos.of(fortress[1]).toShortString(),
                stronghold[1] == Plan.NONE ? "-" : BlockPos.of(stronghold[1]).toShortString());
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
                        Natale.LOG.info("Stronghold at chunk {} with the portal room at {}", cp, room.toShortString());
                        return new long[]{cp.pack(), room.asLong()};
                    }
                }
                return new long[]{cp.pack(), start.getBoundingBox().getCenter().asLong()};
            }
        }
        strongholdChunk = Plan.NONE;
        Natale.LOG.warn("No place found for the stronghold near the village");
        return new long[]{Plan.NONE, Plan.NONE};
    }

    /** Places a ruined portal on land 40-90 blocks from the village center, outside the village. */
    private static BlockPos placePortal(ServerLevel over, Registry<Structure> structures, BlockPos center, List<BoundingBox> village) {
        Holder<Structure> holder = structures.get(RUINED_PORTAL).map(h -> (Holder<Structure>) h).orElse(null);
        if (holder == null) {
            Natale.LOG.error("Structure {} is missing", RUINED_PORTAL.identifier());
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
        Natale.LOG.info("Ruined portal: {} obsidian blocks, frame center {}, chest at {}", obsidian.size(), frame.toShortString(),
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
            Natale.LOG.warn("No fortress with a blaze spawner near {} {}", tx, tz);
            return new long[]{Plan.NONE, Plan.NONE};
        }
        fortressChunk = best.pack();
        ChunkAccess chunk = nether.getChunk(best.x(), best.z(), ChunkStatus.STRUCTURE_STARTS, true);
        StructureStart start = chunk == null ? null : chunk.getStartForStructure(holder.value());
        BlockPos throne = throne(start);
        if (throne == null) {
            fortressChunk = Plan.NONE;
            Natale.LOG.warn("The fortress at chunk {} could not be placed", best);
            return new long[]{Plan.NONE, Plan.NONE};
        }
        Natale.LOG.info("Fortress at chunk {} with the blaze spawner room at {}", best, throne.toShortString());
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

    // ---- the Christmas tree ----

    /** A flat, empty spot 7-27 blocks from the village center, as close as possible to the way to the portal. */
    private static BlockPos placeTree(ServerLevel over, BlockPos center, double towards, List<BoundingBox> village) {
        int[] radii = {10, 13, 16, 19, 22, 8, 25, 28};
        for (int r : radii) {
            for (int k = 0; k < 18; k++) {
                int step = (k + 1) / 2 * (k % 2 == 0 ? 1 : -1);
                double angle = towards + step * 20.0 * Mth.DEG_TO_RAD;
                int x = center.getX() + (int) Math.round(Math.cos(angle) * r);
                int z = center.getZ() + (int) Math.round(Math.sin(angle) * r);
                int y = treeGround(over, x, z, village);
                if (y != Integer.MIN_VALUE) {
                    BlockPos base = new BlockPos(x, y, z);
                    buildTree(over, base);
                    return base;
                }
            }
        }
        return null;
    }

    /** The first free block above the ground (through snow layers and grass). */
    private static int ground(ServerLevel level, int x, int z) {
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

    /** The height of the tree's base at x z, or {@link Integer#MIN_VALUE} if the tree does not fit there. */
    private static int treeGround(ServerLevel over, int x, int z, List<BoundingBox> village) {
        for (int cx = SectionPos.blockToSectionCoord(x - 4); cx <= SectionPos.blockToSectionCoord(x + 4); cx++) {
            for (int cz = SectionPos.blockToSectionCoord(z - 4); cz <= SectionPos.blockToSectionCoord(z + 4); cz++) {
                over.getChunk(cx, cz);
            }
        }
        int y0 = ground(over, x, z);
        if (y0 <= over.getSeaLevel()) {
            return Integer.MIN_VALUE;
        }
        BoundingBox box = new BoundingBox(x - 4, y0 - 2, z - 4, x + 4, y0 + TREE_HEIGHT, z + 4);
        for (BoundingBox piece : village) {
            if (piece.intersects(box)) {
                return Integer.MIN_VALUE;
            }
        }
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                int gy = ground(over, x + dx, z + dz);
                if (Math.abs(gy - y0) > 1) {
                    return Integer.MIN_VALUE;
                }
                p.set(x + dx, gy - 1, z + dz);
                BlockState floor = over.getBlockState(p);
                if (!floor.getFluidState().isEmpty() || floor.is(Blocks.DIRT_PATH) || floor.is(BlockTags.LEAVES) || floor.is(BlockTags.LOGS)
                        || !floor.isFaceSturdy(over, p, Direction.UP)) {
                    return Integer.MIN_VALUE;
                }
                for (int h = Math.min(gy, y0); h <= y0 + TREE_HEIGHT; h++) {
                    p.set(x + dx, h, z + dz);
                    BlockState s = over.getBlockState(p);
                    if (!s.isAir() && !(s.canBeReplaced() && s.getFluidState().isEmpty())) {
                        return Integer.MIN_VALUE;
                    }
                }
            }
        }
        return y0;
    }

    /** A layered spruce with baubles, lights and a golden star on top. */
    private static void buildTree(ServerLevel over, BlockPos base) {
        RandomSource random = RandomSource.create(over.getSeed() ^ base.asLong());
        BlockState log = Blocks.SPRUCE_LOG.defaultBlockState();
        BlockState leaves = Blocks.SPRUCE_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
        BlockState[] baubles = {Blocks.CONCRETE.pick(DyeColor.RED).defaultBlockState(), Blocks.GOLD_BLOCK.defaultBlockState(), Blocks.CONCRETE.pick(DyeColor.LIGHT_BLUE).defaultBlockState(),
                Blocks.CONCRETE.pick(DyeColor.MAGENTA).defaultBlockState(), Blocks.CONCRETE.pick(DyeColor.WHITE).defaultBlockState(), Blocks.CONCRETE.pick(DyeColor.RED).defaultBlockState()};
        BlockState[] lights = {Blocks.SEA_LANTERN.defaultBlockState(), Blocks.OCHRE_FROGLIGHT.defaultBlockState(), Blocks.PEARLESCENT_FROGLIGHT.defaultBlockState(),
                Blocks.VERDANT_FROGLIGHT.defaultBlockState(), Blocks.SHROOMLIGHT.defaultBlockState(), Blocks.GLOWSTONE.defaultBlockState()};
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        // clear the snow layers and the grass where the trunk and the gifts go
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                for (int h = -1; h <= TREE_HEIGHT; h++) {
                    p.set(base.getX() + dx, base.getY() + h, base.getZ() + dz);
                    BlockState s = over.getBlockState(p);
                    if (!s.isAir() && s.canBeReplaced() && s.getFluidState().isEmpty()) {
                        over.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
                    }
                }
            }
        }
        for (int h = 0; h <= TRUNK; h++) {
            over.setBlock(base.above(h), log, 2);
        }
        for (int i = 0; i < LAYERS.length; i++) {
            int h = 2 + i;
            double r = LAYERS[i];
            for (int dx = -3; dx <= 3; dx++) {
                for (int dz = -3; dz <= 3; dz++) {
                    if (dx * dx + dz * dz > r * r || (dx == 0 && dz == 0 && h <= TRUNK)) {
                        continue;
                    }
                    p.set(base.getX() + dx, base.getY() + h, base.getZ() + dz);
                    boolean edge = (dx + 1) * (dx + 1) + dz * dz > r * r || (dx - 1) * (dx - 1) + dz * dz > r * r
                            || dx * dx + (dz + 1) * (dz + 1) > r * r || dx * dx + (dz - 1) * (dz - 1) > r * r;
                    BlockState state = leaves;
                    if (edge && h < 2 + LAYERS.length - 1) {
                        float f = random.nextFloat();
                        if (f < 0.13F) {
                            state = baubles[random.nextInt(baubles.length)];
                        } else if (f < 0.24F) {
                            state = lights[random.nextInt(lights.length)];
                        }
                    }
                    over.setBlock(p, state, 2);
                }
            }
        }
        // the star: a gold block with end rods pointing out
        BlockPos star = base.above(2 + LAYERS.length);
        over.setBlock(star, Blocks.GOLD_BLOCK.defaultBlockState(), 2);
        over.setBlock(star.above(), Blocks.END_ROD.defaultBlockState().setValue(EndRodBlock.FACING, Direction.UP), 2);
        for (Direction d : Direction.Plane.HORIZONTAL) {
            over.setBlock(star.relative(d), Blocks.END_ROD.defaultBlockState().setValue(EndRodBlock.FACING, d), 2);
        }
    }

    /** Gifts under the tree (they wait until somebody opens them) and a herd of reindeer around it. */
    private static void dressTree(ServerLevel over, BlockPos base) {
        RandomSource random = over.getRandom();
        for (int i = 0; i < GIFTS; i++) {
            double a = i * Mth.TWO_PI / GIFTS + random.nextDouble() * 0.4;
            double d = 1.5 + random.nextDouble() * 0.8;
            Vec3 at = new Vec3(base.getX() + 0.5 + Math.cos(a) * d, base.getY(), base.getZ() + 0.5 + Math.sin(a) * d);
            over.addFreshEntity(Gift.dropped(over, at).forever());
        }
        int placed = 0;
        for (int i = 0; i < HERD * 4 && placed < HERD; i++) {
            double a = i * 2.4 + random.nextDouble() * 0.3;
            double d = 6.0 + random.nextDouble() * 4.0;
            int x = Mth.floor(base.getX() + 0.5 + Math.cos(a) * d);
            int z = Mth.floor(base.getZ() + 0.5 + Math.sin(a) * d);
            over.getChunk(SectionPos.blockToSectionCoord(x), SectionPos.blockToSectionCoord(z));
            int y = ground(over, x, z);
            BlockPos feet = new BlockPos(x, y, z);
            BlockState floor = over.getBlockState(feet.below());
            if (!floor.getFluidState().isEmpty() || !floor.isFaceSturdy(over, feet.below(), Direction.UP)
                    || !over.noCollision(ModEntities.REINDEER.getSpawnAABB(x + 0.5, y, z + 0.5))) {
                continue;
            }
            Reindeer r = ModEntities.REINDEER.create(over, EntitySpawnReason.NATURAL);
            if (r == null) {
                continue;
            }
            r.snapTo(x + 0.5, y, z + 0.5, random.nextFloat() * 360.0F, 0.0F);
            r.finalizeSpawn(over, over.getCurrentDifficultyAt(feet), EntitySpawnReason.NATURAL, null);
            r.setPersistenceRequired();
            over.addFreshEntity(r);
            placed++;
        }
        Natale.LOG.info("{} gifts under the tree, {} reindeer around it", GIFTS, placed);
    }
}
