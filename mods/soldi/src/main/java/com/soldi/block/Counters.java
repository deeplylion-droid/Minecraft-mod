package com.soldi.block;

import com.soldi.Soldi;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import org.jspecify.annotations.Nullable;

/** Finding and placing counters. */
public final class Counters {
    private Counters() {
    }

    /** How far around the start a counter is looked for. */
    private static final int NEAR = 48;

    /** Is there a counter within {@code reach} blocks? */
    public static boolean reachable(ServerPlayer p, BlockPos pos, double reach) {
        return p.level().getBlockState(pos).is(ModBlocks.COUNTER) && p.position().distanceToSqr(pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5) < reach * reach;
    }

    /** At the start of a match: a counter in front of the player, unless there is one around already. */
    public static void nearStart(ServerPlayer p) {
        ServerLevel level = p.level();
        if (find(level, p.blockPosition()) != null) {
            return;
        }
        BlockPos pos = place(p, 3);
        if (pos != null) {
            Soldi.LOG.info("Counter placed at {}", pos.toShortString());
        } else {
            Soldi.LOG.info("No room for the counter near {}", p.blockPosition().toShortString());
        }
    }

    /** The closest counter around, looking only in the chunks that are loaded. */
    private static @Nullable BlockPos find(ServerLevel level, BlockPos from) {
        BlockPos best = null;
        double bestDistance = Double.MAX_VALUE;
        for (int cx = (from.getX() - NEAR) >> 4; cx <= (from.getX() + NEAR) >> 4; cx++) {
            for (int cz = (from.getZ() - NEAR) >> 4; cz <= (from.getZ() + NEAR) >> 4; cz++) {
                var chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) {
                    continue;
                }
                for (int i = 0; i < chunk.getSectionsCount(); i++) {
                    var section = chunk.getSection(i);
                    int bottom = chunk.getSectionYFromSectionIndex(i) << 4;
                    if (Math.abs(bottom + 8 - from.getY()) > NEAR || !section.maybeHas(s -> s.is(ModBlocks.COUNTER))) {
                        continue;
                    }
                    for (int x = 0; x < 16; x++) {
                        for (int y = 0; y < 16; y++) {
                            for (int z = 0; z < 16; z++) {
                                if (section.getBlockState(x, y, z).is(ModBlocks.COUNTER)) {
                                    BlockPos at = new BlockPos((cx << 4) + x, bottom + y, (cz << 4) + z);
                                    double d = at.distSqr(from);
                                    if (d < bestDistance) {
                                        bestDistance = d;
                                        best = at;
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        return best;
    }

    /** Puts a counter {@code ahead} blocks in front of the player (or near there), turned to him. Null = no room. */
    public static @Nullable BlockPos place(ServerPlayer p, int ahead) {
        ServerLevel level = p.level();
        Direction look = p.getDirection();
        BlockPos middle = p.blockPosition().relative(look, ahead);
        BlockPos best = null;
        double bestScore = Double.MAX_VALUE;
        for (int dx = -6; dx <= 6; dx++) {
            for (int dz = -6; dz <= 6; dz++) {
                for (int dy = 3; dy >= -9; dy--) {
                    BlockPos at = middle.offset(dx, dy, dz);
                    double fromPlayer = at.distSqr(p.blockPosition());
                    if (fromPlayer < 3.5 || !free(level, at) || !free(level, at.above()) || !level.getBlockState(at.below()).isFaceSturdy(level, at.below(), Direction.UP)) {
                        continue;
                    }
                    double score = at.distSqr(middle) + dy * dy * 0.5;
                    if (score < bestScore) {
                        bestScore = score;
                        best = at;
                    }
                    break;
                }
            }
        }
        if (best == null) {
            return null;
        }
        double x = p.getX() - best.getX() - 0.5;
        double z = p.getZ() - best.getZ() - 0.5;
        Direction to = Math.abs(x) > Math.abs(z) ? x > 0 ? Direction.EAST : Direction.WEST : z > 0 ? Direction.SOUTH : Direction.NORTH;
        BlockState state = ModBlocks.COUNTER.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, to);
        level.setBlock(best, state, 18);
        level.setBlock(best.above(), state.setValue(CounterBlock.HALF, DoubleBlockHalf.UPPER), 3);
        level.updateNeighborsAt(best, ModBlocks.COUNTER);
        level.levelEvent(2001, best, net.minecraft.world.level.block.Block.getId(state));
        return best;
    }

    private static boolean free(ServerLevel level, BlockPos pos) {
        BlockState s = level.getBlockState(pos);
        return s.canBeReplaced() && s.getFluidState().isEmpty();
    }
}
