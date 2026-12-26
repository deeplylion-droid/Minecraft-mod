package com.troll.arena;

import com.troll.ModSounds;
import com.troll.Troll;
import com.troll.server.Fx;
import com.troll.server.Joining;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The water of the arena: it finds every open space that the sky reaches inside the square (caves too, but not the
 * closed houses), fills it layer by layer from the bottom so it is seen rising, and remembers each block it filled to
 * take the water away again. The grass under it becomes seagrass.
 */
final class Flood {
    private Flood() {
    }

    /** Only tell the clients: no neighbour updates for ten thousand blocks. */
    private static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    /** Blocks changed in a tick at most, under the ground, where nobody watches. */
    private static final int FAST = 700;

    /** The open blocks to fill, a list per layer from {@link ArenaData#waterFrom} (rebuilt after a restart). */
    private static @Nullable List<List<BlockPos>> layers;
    private static double progress;

    static void reset() {
        layers = null;
        progress = 0.0;
    }

    static void begin(MinecraftServer server, ArenaData d) {
        ServerLevel level = server.overworld();
        ArenaData.Square s = d.squares.get(Level.OVERWORLD);
        if (d.draining) {
            drainAll(server, d);
        }
        int ground = Integer.MIN_VALUE;
        for (int x = 0; x < ArenaData.SIZE; x++) {
            for (int z = 0; z < ArenaData.SIZE; z++) {
                ground = Math.max(ground, level.getHeight(Heightmap.Types.OCEAN_FLOOR, s.minX() + x, s.minZ() + z));
            }
        }
        d.waterFrom = level.getMinY();
        d.waterTop = Math.min(level.getMaxY() - 4, Math.max(level.getSeaLevel(), middleGround(level, s) + ArenaFile.get().waterHeight));
        d.waterAt = d.waterFrom;
        d.filled = new long[0];
        d.water = true;
        d.draining = false;
        d.changed();
        layers = null;
        progress = 0.0;
        plan(level, d, s);
        Fx.soundToAll(server, ModSounds.ARENA_WATER, 1.0F, 1.0F);
        Troll.LOGGER.info("The arena fills with water up to y {} (highest ground {})", d.waterTop, ground);
    }

    /** The height most of the ground has: a single tall tree or tower does not raise the sea. */
    private static int middleGround(ServerLevel level, ArenaData.Square s) {
        int[] h = new int[ArenaData.SIZE * ArenaData.SIZE];
        for (int x = 0; x < ArenaData.SIZE; x++) {
            for (int z = 0; z < ArenaData.SIZE; z++) {
                h[x + z * ArenaData.SIZE] = level.getHeight(Heightmap.Types.OCEAN_FLOOR, s.minX() + x, s.minZ() + z);
            }
        }
        java.util.Arrays.sort(h);
        return h[h.length * 3 / 4];
    }

    // ------------------------------------------------------------------ what gets wet

    /** Everything open that can be reached from the top of the water, inside the square. */
    private static void plan(ServerLevel level, ArenaData d, ArenaData.Square s) {
        int from = d.waterFrom;
        int height = d.waterTop - from + 1;
        List<List<BlockPos>> list = new ArrayList<>(height);
        for (int i = 0; i < height; i++) {
            list.add(new ArrayList<>());
        }
        BitSet seen = new BitSet(ArenaData.SIZE * ArenaData.SIZE * height);
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        for (int x = 0; x < ArenaData.SIZE; x++) {
            for (int z = 0; z < ArenaData.SIZE; z++) {
                BlockPos p = new BlockPos(s.minX() + x, d.waterTop, s.minZ() + z);
                if (open(level.getBlockState(p))) {
                    seen.set(x + z * ArenaData.SIZE + (height - 1) * ArenaData.SIZE * ArenaData.SIZE);
                    queue.add(p);
                }
            }
        }
        while (!queue.isEmpty()) {
            BlockPos p = queue.poll();
            list.get(p.getY() - from).add(p);
            for (Direction dir : Direction.values()) {
                BlockPos q = p.relative(dir);
                int x = q.getX() - s.minX();
                int z = q.getZ() - s.minZ();
                int y = q.getY() - from;
                if (x < 0 || z < 0 || y < 0 || x >= ArenaData.SIZE || z >= ArenaData.SIZE || y >= height) {
                    continue;
                }
                int i = x + z * ArenaData.SIZE + y * ArenaData.SIZE * ArenaData.SIZE;
                if (!seen.get(i) && open(level.getBlockState(q))) {
                    seen.set(i);
                    queue.add(q);
                }
            }
        }
        layers = list;
    }

    /** Does the water go through it (air, plants, leaves, what floats away)? */
    private static boolean open(BlockState s) {
        if (s.isAir() || s.getBlock() instanceof LeavesBlock || s.getFluidState().is(FluidTags.WATER) && s.canBeReplaced()) {
            return true;
        }
        if (s.getFluidState().is(FluidTags.LAVA) || s.getBlock() instanceof DoorBlock || s.is(BlockTags.SIGNS) || s.is(Blocks.LADDER) || s.is(Blocks.NETHER_PORTAL)
                || s.is(Blocks.END_PORTAL) || s.is(Blocks.END_GATEWAY) || s.is(Blocks.STRUCTURE_VOID) || s.hasProperty(BlockStateProperties.WATERLOGGED)
                && !s.canBeReplaced()) {
            return false;
        }
        return s.canBeReplaced(Fluids.WATER) || s.is(Blocks.SUGAR_CANE);
    }

    private static void fill(ServerLevel level, ArenaData d, ArenaData.Square s, BlockPos p) {
        BlockState old = level.getBlockState(p);
        if (old.getFluidState().is(FluidTags.WATER) && old.getFluidState().isSource()) {
            return;
        }
        if (old.getBlock() instanceof LeavesBlock && old.hasProperty(BlockStateProperties.WATERLOGGED)) {
            level.setBlock(p, old.setValue(BlockStateProperties.WATERLOGGED, true), QUIET);
            d.mark(p, s);
            soak(level, d, s, p);
            return;
        }
        if (!open(old)) {
            return;
        }
        BlockState now = Blocks.WATER.defaultBlockState();
        if ((old.is(Blocks.SHORT_GRASS) || old.is(Blocks.FERN)) && Blocks.SEAGRASS.defaultBlockState().canSurvive(level, p)) {
            now = Blocks.SEAGRASS.defaultBlockState();
        } else if ((old.is(Blocks.TALL_GRASS) || old.is(Blocks.LARGE_FERN)) && level.getBlockState(p.below()).isFaceSturdy(level, p.below(), Direction.UP)
                && old.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.LOWER) {
            now = Blocks.SEAGRASS.defaultBlockState();
        } else if (!old.isAir() && old.getFluidState().isEmpty()) {
            Block.dropResources(old, level, p);
        }
        level.setBlock(p, now, QUIET);
        d.mark(p, s);
        soak(level, d, s, p);
    }

    /** Fences, stairs and slabs touched by the water take it in, so there are no pockets of air drawn around them. */
    private static void soak(ServerLevel level, ArenaData d, ArenaData.Square s, BlockPos p) {
        for (Direction dir : Direction.values()) {
            BlockPos q = p.relative(dir);
            if (q.getY() > d.waterTop || !s.has(q.getX(), q.getZ())) {
                continue;
            }
            BlockState b = level.getBlockState(q);
            if (b.getBlock() instanceof SimpleWaterloggedBlock && !(b.getBlock() instanceof LeavesBlock) && b.hasProperty(BlockStateProperties.WATERLOGGED)
                    && !b.getValue(BlockStateProperties.WATERLOGGED)) {
                level.setBlock(q, b.setValue(BlockStateProperties.WATERLOGGED, true), QUIET);
                d.mark(q, s);
            }
        }
    }

    // ------------------------------------------------------------------ rising and going down

    static boolean rising(ArenaData d) {
        return d.water && d.waterAt <= d.waterTop;
    }

    static void tick(MinecraftServer server, ArenaData d) {
        ServerLevel level = server.overworld();
        ArenaData.Square s = d.squares.get(Level.OVERWORLD);
        if (s == null || level.getChunkSource().getChunkNow(s.minX() >> 4, s.minZ() >> 4) == null) {
            return;
        }
        if (d.draining) {
            drain(server, level, d, s);
            return;
        }
        if (!rising(d)) {
            return;
        }
        if (layers == null) {
            plan(level, d, s);
        }
        int surface = middleGround(level, s) - 4;
        int budget = FAST;
        progress += ArenaFile.get().layersPerSecond / 20.0;
        while (d.waterAt <= d.waterTop && budget > 0) {
            if (d.waterAt >= surface) {
                if (progress < 1.0) {
                    break;
                }
                progress -= 1.0;
            }
            List<BlockPos> layer = layers.get(d.waterAt - d.waterFrom);
            for (BlockPos p : layer) {
                fill(level, d, s, p);
            }
            budget -= layer.size();
            if (d.waterAt >= surface && !layer.isEmpty()) {
                for (int i = 0; i < 6; i++) {
                    BlockPos p = layer.get(level.getRandom().nextInt(layer.size()));
                    level.sendParticles(ParticleTypes.SPLASH, p.getX() + 0.5, p.getY() + 1.0, p.getZ() + 0.5, 8, 0.4, 0.05, 0.4, 0.15);
                }
                Vec3 mid = new Vec3(s.midX(), d.waterAt, s.midZ());
                if (d.waterAt % 3 == 0) {
                    Fx.sound(level, mid, ModSounds.ARENA_HUM, 1.4F, 0.9F + level.getRandom().nextFloat() * 0.2F);
                }
            }
            d.waterAt++;
        }
        d.changed();
        if (d.waterAt > d.waterTop) {
            layers = null;
            progress = 0.0;
            Troll.LOGGER.info("The arena is full of water");
            Dwellers.waterReady(server, d);
        }
    }

    private static void drain(MinecraftServer server, ServerLevel level, ArenaData d, ArenaData.Square s) {
        int y = Math.min(d.waterTop, d.waterAt);
        int budget = FAST * 2;
        while (y >= d.waterFrom && budget > 0) {
            budget -= empty(level, d, s, y);
            y--;
        }
        d.waterAt = y;
        d.changed();
        if (y < d.waterFrom) {
            drained(server, d);
        }
    }

    private static int empty(ServerLevel level, ArenaData d, ArenaData.Square s, int y) {
        int n = 0;
        for (int x = 0; x < ArenaData.SIZE; x++) {
            for (int z = 0; z < ArenaData.SIZE; z++) {
                BlockPos p = new BlockPos(s.minX() + x, y, s.minZ() + z);
                if (!d.marked(p, s)) {
                    continue;
                }
                n++;
                BlockState b = level.getBlockState(p);
                if (b.hasProperty(BlockStateProperties.WATERLOGGED)) {
                    level.setBlock(p, b.setValue(BlockStateProperties.WATERLOGGED, false), QUIET);
                } else if (b.is(Blocks.SEAGRASS) && level.getBlockState(p.below()).is(Blocks.GRASS_BLOCK)) {
                    level.setBlock(p, Blocks.SHORT_GRASS.defaultBlockState(), QUIET);
                } else if (b.getFluidState().is(FluidTags.WATER)) {
                    level.setBlock(p, Blocks.AIR.defaultBlockState(), QUIET);
                }
            }
        }
        return n;
    }

    private static void drained(MinecraftServer server, ArenaData d) {
        d.draining = false;
        d.filled = new long[0];
        d.changed();
        reset();
        Arena.refresh(server);
        Joining.sendArenaToAll(server);
        Troll.LOGGER.info("The arena's water is gone");
    }

    /** All at once (a new arena starts while the old water is still going down). */
    static void drainAll(MinecraftServer server, ArenaData d) {
        ServerLevel level = server.overworld();
        ArenaData.Square s = d.squares.get(Level.OVERWORLD);
        if (s != null) {
            level.getChunk(s.minX() >> 4, s.minZ() >> 4);
            for (int y = Math.min(d.waterTop, d.waterAt); y >= d.waterFrom; y--) {
                empty(level, d, s, y);
            }
        }
        drained(server, d);
    }
}
