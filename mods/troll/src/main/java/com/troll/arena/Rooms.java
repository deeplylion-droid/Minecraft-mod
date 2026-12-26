package com.troll.arena;

import com.troll.Troll;
import com.troll.guide.Guide;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.EndPortalFrameBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.EndSpikeFeature;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootTable;
import org.jspecify.annotations.Nullable;

/**
 * What a single chunk is missing to reach the dragon: a room with the End portal at the bottom of the overworld's
 * square, a small nether-brick room with a blaze spawner in the Nether's, a chest where the game starts, and the
 * End's crystals without their cages (they are out of reach: only arrows get there).
 */
final class Rooms {
    private Rooms() {
    }

    private static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    static final ResourceKey<LootTable> CHEST = ResourceKey.create(Registries.LOOT_TABLE, Troll.id("chests/arena"));

    /** Eleven by eleven, dug in the rock; a flat world has no room for it: there the portal stands on the ground. */
    static @Nullable BlockPos endPortal(ServerLevel level, ArenaData.Square s, BlockPos start) {
        int cx = s.minX() + 7;
        int cz = s.minZ() + 8;
        int ground = Integer.MAX_VALUE;
        for (int x = cx - 5; x <= cx + 5; x++) {
            for (int z = cz - 5; z <= cz + 5; z++) {
                ground = Math.min(ground, level.getHeight(Heightmap.Types.OCEAN_FLOOR, x, z));
            }
        }
        int floor = level.getMinY() + 9;
        if (ground - floor < 12) {
            // no depth: on the ground, as far as possible from where people start
            cx = start.getX() - s.minX() < 8 ? s.minX() + 12 : s.minX() + 3;
            cz = start.getZ() - s.minZ() < 8 ? s.minZ() + 12 : s.minZ() + 3;
            floor = level.getHeight(Heightmap.Types.OCEAN_FLOOR, cx, cz);
            for (BlockPos p : BlockPos.betweenClosed(cx - 2, floor, cz - 2, cx + 2, floor + 2, cz + 2)) {
                level.setBlock(p, Blocks.AIR.defaultBlockState(), QUIET);
            }
            frame(level, cx, floor, cz);
            return new BlockPos(cx, floor, cz);
        }
        BlockState bricks = Blocks.STONE_BRICKS.defaultBlockState();
        BlockState mossy = Blocks.MOSSY_STONE_BRICKS.defaultBlockState();
        BlockState cracked = Blocks.CRACKED_STONE_BRICKS.defaultBlockState();
        for (BlockPos p : BlockPos.betweenClosed(cx - 5, floor - 1, cz - 5, cx + 5, floor + 6, cz + 5)) {
            boolean wall = p.getX() == cx - 5 || p.getX() == cx + 5 || p.getZ() == cz - 5 || p.getZ() == cz + 5 || p.getY() <= floor || p.getY() == floor + 6;
            int dice = level.getRandom().nextInt(10);
            level.setBlock(p, !wall ? Blocks.AIR.defaultBlockState() : dice < 6 ? bricks : dice < 8 ? mossy : cracked, QUIET);
        }
        // a pillar with a light in every corner
        for (int[] c : new int[][] {{-4, -4}, {4, -4}, {-4, 4}, {4, 4}}) {
            for (int y = 1; y <= 5; y++) {
                level.setBlock(new BlockPos(cx + c[0], floor + y, cz + c[1]), y == 3 ? Blocks.SEA_LANTERN.defaultBlockState() : Blocks.CHISELED_STONE_BRICKS.defaultBlockState(), QUIET);
            }
        }
        // the frame stands on the floor, as in the strongholds; inside it the portal
        frame(level, cx, floor + 1, cz);
        return new BlockPos(cx, floor + 1, cz);
    }

    /** The twelve frames around a hole of three by three: every other one has its eye already. */
    private static void frame(ServerLevel level, int cx, int y, int cz) {
        int n = 0;
        for (int i = -1; i <= 1; i++) {
            put(level, new BlockPos(cx + i, y, cz - 2), Direction.SOUTH, n++);
        }
        for (int i = -1; i <= 1; i++) {
            put(level, new BlockPos(cx + 2, y, cz + i), Direction.WEST, n++);
        }
        for (int i = 1; i >= -1; i--) {
            put(level, new BlockPos(cx + i, y, cz + 2), Direction.NORTH, n++);
        }
        for (int i = 1; i >= -1; i--) {
            put(level, new BlockPos(cx - 2, y, cz + i), Direction.EAST, n++);
        }
    }

    private static void put(ServerLevel level, BlockPos p, Direction facing, int n) {
        level.setBlock(p, Blocks.END_PORTAL_FRAME.defaultBlockState().setValue(EndPortalFrameBlock.FACING, facing).setValue(EndPortalFrameBlock.HAS_EYE, n % 2 == 0), QUIET);
    }

    // ------------------------------------------------------------------ the Nether

    /** Nine by nine inside, dark, with fences to look through and a chest. */
    private static BlockPos blaze(ServerLevel level, ArenaData.Square s) {
        int cx = s.minX() + 8;
        int cz = s.minZ() + 8;
        int floor = Math.max(level.getMinY() + 6, 36);
        BlockState bricks = Blocks.NETHER_BRICKS.defaultBlockState();
        for (BlockPos p : BlockPos.betweenClosed(cx - 5, floor, cz - 5, cx + 5, floor + 7, cz + 5)) {
            boolean wall = p.getX() == cx - 5 || p.getX() == cx + 5 || p.getZ() == cz - 5 || p.getZ() == cz + 5 || p.getY() == floor || p.getY() == floor + 7;
            level.setBlock(p, wall ? bricks : Blocks.AIR.defaultBlockState(), QUIET);
        }
        for (Direction d : Direction.Plane.HORIZONTAL) {
            for (int i = -1; i <= 1; i++) {
                for (int y = 2; y <= 3; y++) {
                    BlockPos w = new BlockPos(cx, floor + y, cz).relative(d, 5).relative(d.getClockWise(), i);
                    level.setBlock(w, Blocks.NETHER_BRICK_FENCE.defaultBlockState().setValue(side(d.getClockWise()), true).setValue(side(d.getCounterClockWise()), true), QUIET);
                }
            }
        }
        level.setBlock(new BlockPos(cx, floor + 1, cz), bricks, QUIET);
        BlockPos cage = new BlockPos(cx, floor + 2, cz);
        level.setBlock(cage, Blocks.SPAWNER.defaultBlockState(), QUIET);
        if (level.getBlockEntity(cage) instanceof SpawnerBlockEntity be) {
            be.setEntityId(EntityTypes.BLAZE, level.getRandom());
            be.setChanged();
        }
        BlockPos chest = new BlockPos(cx - 4, floor + 1, cz - 4);
        level.setBlock(chest, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.SOUTH), QUIET);
        if (level.getBlockEntity(chest) instanceof ChestBlockEntity be) {
            be.setLootTable(BuiltInLootTables.NETHER_BRIDGE, level.getRandom().nextLong());
        }
        return cage;
    }

    private static net.minecraft.world.level.block.state.properties.BooleanProperty side(Direction d) {
        return switch (d) {
            case NORTH -> BlockStateProperties.NORTH;
            case SOUTH -> BlockStateProperties.SOUTH;
            case EAST -> BlockStateProperties.EAST;
            default -> BlockStateProperties.WEST;
        };
    }

    // ------------------------------------------------------------------ the chest

    static @Nullable BlockPos chest(ServerLevel level, ArenaData.Square s, BlockPos start) {
        for (int r = 2; r <= 5; r++) {
            for (Direction d : Direction.Plane.HORIZONTAL) {
                BlockPos col = start.relative(d, r);
                if (!s.has(col.getX() + 0.5, col.getZ() + 0.5)) {
                    continue;
                }
                BlockPos p = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, col);
                if (Math.abs(p.getY() - start.getY()) > 4) {
                    continue;
                }
                if (level.getFluidState(p.below()).is(FluidTags.WATER)) {
                    // the open sea: it stands on a plank
                    level.setBlockAndUpdate(p.below(), Blocks.OAK_PLANKS.defaultBlockState());
                } else if (!level.getBlockState(p.below()).isFaceSturdy(level, p.below(), Direction.UP)) {
                    continue;
                }
                level.setBlockAndUpdate(p, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, d.getOpposite()));
                if (level.getBlockEntity(p) instanceof ChestBlockEntity be) {
                    be.setLootTable(CHEST, level.getRandom().nextLong());
                }
                return p;
            }
        }
        return null;
    }

    // ------------------------------------------------------------------ what waits for its chunk

    /** Once a second: the Nether's room as soon as its chunk is there, the cages when somebody is in the End. */
    static void pending(MinecraftServer server, ArenaData d) {
        ServerLevel nether = server.getLevel(Level.NETHER);
        if (d.wantBlaze && nether != null) {
            ArenaData.Square s = d.squares.get(Level.NETHER);
            ChunkPos c = new ChunkPos(s.minX() >> 4, s.minZ() >> 4);
            if (nether.getChunkSource().getChunkNow(c.x(), c.z()) == null) {
                nether.getChunkSource().addTicketWithRadius(TicketType.PORTAL, c, 1);
            } else {
                BlockPos cage = blaze(nether, s);
                d.blazeRooms.put(ArenaData.key(s), cage.asLong());
                d.wantBlaze = false;
                d.changed();
                Troll.LOGGER.info("Blaze room built in the Nether at {}", cage.toShortString());
                Guide.update(server, true);
            }
        }
        ServerLevel end = server.getLevel(Level.END);
        if (!d.cagesOpen && end != null && ArenaFile.get().openCages && !end.players().isEmpty()) {
            boolean all = true;
            for (EndSpikeFeature.EndSpike spike : EndSpikeFeature.getSpikesForLevel(end)) {
                if (!spike.isGuarded()) {
                    continue;
                }
                if (end.getChunkSource().getChunkNow(spike.getCenterX() >> 4, spike.getCenterZ() >> 4) == null) {
                    all = false;
                    continue;
                }
                for (BlockPos p : BlockPos.betweenClosed(spike.getCenterX() - 3, spike.getHeight() - 2, spike.getCenterZ() - 3, spike.getCenterX() + 3, spike.getHeight() + 5,
                        spike.getCenterZ() + 3)) {
                    if (end.getChunkSource().getChunkNow(p.getX() >> 4, p.getZ() >> 4) != null && end.getBlockState(p).is(Blocks.IRON_BARS)) {
                        end.setBlock(p, Blocks.AIR.defaultBlockState(), QUIET);
                    }
                }
            }
            if (all) {
                d.cagesOpen = true;
                d.changed();
                Troll.LOGGER.info("The cages of the End's crystals are open");
            }
        }
    }
}
