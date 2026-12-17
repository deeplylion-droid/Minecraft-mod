package com.tsunami.wave;

import com.tsunami.block.ModBlocks;
import com.tsunami.bunker.Bunker;
import com.tsunami.element.Element;
import com.tsunami.entity.Debris;
import com.tsunami.game.TsunamiData;
import com.tsunami.game.WaveMath;
import com.tsunami.game.WaveState;
import com.tsunami.server.ModRules;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Container;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.TorchBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * The town under the wave: when the wall of a tsunami runs over a column, what is made of wood, glass,
 * wool or leaves is torn away (some of it rides the wave as debris). Stone stays, so the houses become
 * ruins. The bunker is never touched.
 */
public final class Destruction {
    private Destruction() {
    }

    /** How far from the bunker the town is knocked down. */
    public static final float RADIUS = 120.0F;
    /** Block changes per tick at most (the rest waits for the next ticks). */
    private static final int BUDGET = 450;
    /** Columns waiting: x, z packed. */
    private static final ArrayDeque<Long> PENDING = new ArrayDeque<>();
    private static final Set<Long> SEEN = new HashSet<>();
    private static long wave;

    public static void tick(ServerLevel level, TsunamiData d, WaveState s, long now) {
        if (!ModRules.on(level.getServer(), ModRules.DESTRUCTION) || d.waveStart == 0L) {
            return;
        }
        if (wave != d.waveStart) {
            wave = d.waveStart;
            PENDING.clear();
            SEEN.clear();
        }
        if (d.recedeStart == 0L) {
            sweep(d, s, now);
        }
        work(level, d);
    }

    /** The columns the front crossed during the last tick. */
    private static void sweep(TsunamiData d, WaveState s, long now) {
        float f1 = WaveMath.front(s, now - 1);
        float f2 = WaveMath.front(s, now);
        if (Float.isInfinite(f1)) {
            f1 = 0.0F;
        }
        double bx = d.cx + 0.5;
        double bz = d.cz + 0.5;
        // only where the front is near the town around the bunker
        double atBunker = WaveMath.along(s, bx, bz);
        if (f2 < atBunker - RADIUS - 2 || f1 > atBunker + RADIUS + 2) {
            return;
        }
        for (float l = -RADIUS - 4; l <= RADIUS + 4; l += 0.7F) {
            float bow = WaveMath.BOW * l * l;
            for (float k = f1 - bow; k <= f2 - bow; k += 0.7F) {
                double x = s.ox() + s.dx() * k - s.dz() * l;
                double z = s.oz() + s.dz() * k + s.dx() * l;
                double ddx = x - bx;
                double ddz = z - bz;
                if (ddx * ddx + ddz * ddz > RADIUS * RADIUS) {
                    continue;
                }
                long key = BlockPos.asLong(Mth.floor(x), 0, Mth.floor(z));
                if (SEEN.add(key)) {
                    PENDING.add(key);
                }
            }
        }
    }

    private static void work(ServerLevel level, TsunamiData d) {
        int budget = BUDGET;
        Element e = d.element();
        RandomSource r = level.getRandom();
        while (budget > 0 && !PENDING.isEmpty()) {
            long key = PENDING.poll();
            int x = BlockPos.getX(key);
            int z = BlockPos.getZ(key);
            if (level.getChunkSource().getChunkNow(x >> 4, z >> 4) == null) {
                continue;
            }
            int top = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1;
            int bottom = Math.max(level.getMinY(), top - 34);
            BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
            for (int y = top; y >= bottom; y--) {
                p.set(x, y, z);
                if (Bunker.protects(d, p)) {
                    break;
                }
                BlockState st = level.getBlockState(p);
                if (st.isAir()) {
                    continue;
                }
                if (ground(st)) {
                    break;
                }
                if (!weak(level, p, st, e) || r.nextFloat() > chance(e)) {
                    continue;
                }
                BlockState to = replacement(e, st, r);
                level.setBlock(p, to, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS
                        | Block.UPDATE_SKIP_BLOCK_ENTITY_SIDEEFFECTS);
                budget--;
                if (to.isAir() && r.nextInt(e == Element.TEMPESTA ? 5 : 9) == 0 && !st.is(BlockTags.LEAVES) && !st.canBeReplaced()) {
                    Debris.spawn(level, d, p.immutable(), st);
                }
                if (e == Element.TEMPESTA && r.nextInt(260) == 0) {
                    // lightning in the storm front
                    net.minecraft.world.entity.LightningBolt bolt = net.minecraft.world.entity.EntityTypes.LIGHTNING_BOLT.create(level,
                            net.minecraft.world.entity.EntitySpawnReason.TRIGGERED);
                    if (bolt != null) {
                        bolt.setVisualOnly(true);
                        bolt.snapTo(x + 0.5, y, z + 0.5);
                        level.addFreshEntity(bolt);
                    }
                }
            }
        }
    }

    private static float chance(Element e) {
        return switch (e) {
            case ACQUA -> 0.82F;
            case LAVA -> 0.9F;
            case ACIDO -> 0.95F;
            case NATURA -> 0.75F;
            case VUOTO -> 1.0F;
            case TEMPESTA -> 0.95F;
            case SABBIA -> 0.9F;
            case ORO -> 0.92F;
            case GLITCH -> 1.0F;
        };
    }

    /** Blocks the glitch puts in the wrong places. */
    static final Block[] WRONG = {Blocks.WOOL.magenta(), Blocks.CONCRETE.black(), Blocks.CONCRETE.magenta(), Blocks.CONCRETE.lime(), Blocks.SPONGE,
            Blocks.NETHERRACK, Blocks.PURPUR_BLOCK, Blocks.DYED_TERRACOTTA.cyan(), Blocks.GLAZED_TERRACOTTA.magenta(), Blocks.OBSIDIAN};

    /** What a torn block becomes: air, or gold for the gold, or a wrong block for the glitch. */
    private static BlockState replacement(Element e, BlockState st, RandomSource r) {
        return switch (e) {
            case ORO -> r.nextFloat() < (house(st) ? 0.85F : 0.45F)
                    ? (r.nextInt(4) == 0 ? Blocks.RAW_GOLD_BLOCK : Blocks.GOLD_BLOCK).defaultBlockState()
                    : Blocks.AIR.defaultBlockState();
            case GLITCH -> r.nextFloat() < (house(st) ? 0.7F : 0.55F)
                    ? (r.nextInt(3) == 0 ? ModBlocks.GLITCH_BLOCK : WRONG[r.nextInt(WRONG.length)]).defaultBlockState()
                    : Blocks.AIR.defaultBlockState();
            default -> Blocks.AIR.defaultBlockState();
        };
    }

    /** The stone of the houses (the void, the gold and the glitch take it too). */
    private static boolean house(BlockState s) {
        return s.is(Blocks.COBBLESTONE) || s.is(Blocks.MOSSY_COBBLESTONE) || s.is(BlockTags.STONE_BRICKS) || s.is(Blocks.BRICKS)
                || s.is(Blocks.SMOOTH_SANDSTONE) || s.is(Blocks.CUT_SANDSTONE) || s.is(BlockTags.WALLS) || s.is(BlockTags.STAIRS)
                || s.is(BlockTags.SLABS) || s.is(Blocks.TERRACOTTA);
    }

    /** The natural ground: the column stops here. */
    static boolean ground(BlockState s) {
        return s.is(BlockTags.DIRT) || s.is(BlockTags.BASE_STONE_OVERWORLD) || s.is(BlockTags.SAND) || s.is(Blocks.GRAVEL) || s.is(Blocks.CLAY)
                || s.is(Blocks.SANDSTONE) || s.is(Blocks.RED_SANDSTONE) || s.is(Blocks.SNOW_BLOCK) || s.is(Blocks.ICE) || s.is(Blocks.PACKED_ICE)
                || s.is(Blocks.FARMLAND) || s.is(Blocks.DIRT_PATH) || s.is(Blocks.BEDROCK) || !s.getFluidState().isEmpty()
                || s.is(BlockTags.TERRACOTTA) && !s.is(Blocks.TERRACOTTA);
    }

    /** What a tsunami tears away. */
    static boolean weak(ServerLevel level, BlockPos pos, BlockState s, Element e) {
        Block b = s.getBlock();
        if (ModBlocks.isBunker(b)) {
            return false;
        }
        if (s.hasBlockEntity() && level.getBlockEntity(pos) instanceof Container) {
            return false;
        }
        if (s.is(BlockTags.LEAVES) || s.is(BlockTags.LOGS) || s.is(BlockTags.PLANKS) || s.is(BlockTags.WOODEN_STAIRS) || s.is(BlockTags.WOODEN_SLABS)
                || s.is(BlockTags.WOODEN_FENCES) || s.is(BlockTags.FENCE_GATES) || s.is(BlockTags.WOODEN_DOORS) || s.is(BlockTags.WOODEN_TRAPDOORS)
                || s.is(BlockTags.BEDS) || s.is(BlockTags.WOOL) || s.is(BlockTags.WOOL_CARPETS) || s.is(BlockTags.FLOWERS)
                || s.is(BlockTags.SAPLINGS) || s.is(BlockTags.CROPS) || s.is(BlockTags.IMPERMEABLE) || s.is(BlockTags.ALL_SIGNS)
                || s.is(BlockTags.FLOWER_POTS) || s.canBeReplaced() || b instanceof TorchBlock || b instanceof LanternBlock
                || b instanceof IronBarsBlock || s.is(Blocks.HAY_BLOCK) || s.is(Blocks.BOOKSHELF) || s.is(Blocks.CRAFTING_TABLE)
                || s.is(Blocks.COMPOSTER) || s.is(Blocks.LADDER) || s.is(Blocks.SCAFFOLDING) || s.is(Blocks.CACTUS) || s.is(Blocks.SUGAR_CANE)
                || s.is(Blocks.PUMPKIN) || s.is(Blocks.MELON) || s.is(Blocks.BAMBOO) || s.is(Blocks.COBWEB) || s.is(Blocks.LECTERN)
                || s.is(Blocks.CARTOGRAPHY_TABLE) || s.is(Blocks.FLETCHING_TABLE) || s.is(Blocks.LOOM) || s.is(Blocks.SMITHING_TABLE)) {
            return true;
        }
        // the void breaks the stone of the houses too, the gold and the glitch change it
        return (e == Element.VUOTO || e == Element.ORO || e == Element.GLITCH) && house(s);
    }
}
