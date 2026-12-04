package com.naufraghi.shell;

import com.naufraghi.block.ModBlocks;
import com.naufraghi.quest.QuestBook;
import com.naufraghi.server.Days;
import com.naufraghi.server.ModRules;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import org.jspecify.annotations.Nullable;

import java.util.Iterator;
import java.util.List;

/**
 * The tide brings the shells: every dawn a few on the shores and on the sea bed around each player
 * (common ones on the sand, the others under water, deeper the rarer), after a storm many more and
 * the storm shell, some nights the ghost shell that is gone by morning. It favours a little the
 * kinds the board still lacks, and never heaps them up.
 */
public final class Tide {
    private Tide() {
    }

    /** Shells the tide keeps around one player. */
    public static final int CAP = 14;
    public static final double NEAR = 48.0;
    private static final int MAX_SPOTS = 400;

    public static void tick(ServerLevel level) {
        long now = level.getGameTime();
        if (now % 20 != 7 || level.players().isEmpty() || !level.getGameRules().get(ModRules.SHELLS)) {
            return;
        }
        QuestBook book = QuestBook.get(level.getServer());
        long day = Days.day(level);
        long time = level.getOverworldClockTime() % 24000L;
        if (book.tideDay != day && time < 1500) {
            book.tideDay = day;
            book.setDirty();
            fadeGhosts(level, book);
            // the morning after a storm the sea gives back much more
            boolean storm = book.stormWash > 0 && book.stormWash <= day;
            if (storm) {
                book.stormWash = 0;
            }
            boolean first = true;
            for (ServerPlayer p : level.players()) {
                if (!p.isSpectator()) {
                    if (storm) {
                        com.naufraghi.server.Storm.morning(level, book, p, first);
                        first = false;
                    } else {
                        wash(level, book, p, 7, 3, false);
                    }
                    com.naufraghi.raft.ClamSpawner.urchins(level, p, 2);
                }
            }
        }
        if (book.ghostDay != day && time > 14000 && time < 16000) {
            book.ghostDay = day;
            book.setDirty();
            RandomSource r = level.getRandom();
            if (r.nextInt(100) < 45) {
                List<ServerPlayer> players = level.players();
                ServerPlayer p = players.get(r.nextInt(players.size()));
                for (int i = 0; i < 30; i++) {
                    Spot s = spot(level, p.blockPosition(), r, 10, 36);
                    if (s != null && s.depth == 0) {
                        place(level, book, s, ShellKind.GHOST, r);
                        break;
                    }
                }
            }
        }
    }

    /** New shells around a player: {@code beach} tries on the sand, {@code sea} under water. Returns how many it left. */
    public static int wash(ServerLevel level, QuestBook book, ServerPlayer p, int beach, int sea, boolean storm) {
        RandomSource r = level.getRandom();
        int near = countNear(level, book, p.blockPosition());
        int left = 0;
        int tries = (beach + sea) * 12;
        boolean stormShell = storm;
        while ((beach > 0 || sea > 0) && tries-- > 0 && near < CAP + (storm ? 8 : 0)) {
            Spot s = spot(level, p.blockPosition(), r, 6, 40);
            if (s == null) {
                continue;
            }
            ShellKind kind;
            if (s.depth == 0) {
                if (beach <= 0) {
                    continue;
                }
                beach--;
                if (stormShell) {
                    kind = ShellKind.STORM;
                    stormShell = false;
                } else {
                    kind = pick(book, r, storm ? BEACH_STORM : BEACH);
                }
            } else {
                if (sea <= 0) {
                    continue;
                }
                sea--;
                kind = pick(book, r, s.depth <= 4 ? SHALLOW : s.depth >= 8 ? DEEP : MIDDLE);
            }
            place(level, book, s, kind, r);
            near++;
            left++;
        }
        return left;
    }

    // weights per habitat: pairs kind, weight
    private static final Object[] BEACH = {ShellKind.SCALLOP, 22, ShellKind.TELLIN, 22, ShellKind.CONE, 20, ShellKind.MUSSEL, 16, ShellKind.TURBAN, 20,
            ShellKind.MUREX, 6, ShellKind.COWRIE, 6};
    private static final Object[] BEACH_STORM = {ShellKind.SCALLOP, 10, ShellKind.TELLIN, 10, ShellKind.CONE, 10, ShellKind.MUSSEL, 10,
            ShellKind.TURBAN, 10, ShellKind.MUREX, 14, ShellKind.COWRIE, 14, ShellKind.TRITON, 12, ShellKind.ABALONE, 8, ShellKind.STORM, 6};
    private static final Object[] SHALLOW = {ShellKind.MUSSEL, 20, ShellKind.TURBAN, 10, ShellKind.MUREX, 16, ShellKind.COWRIE, 12,
            ShellKind.TRITON, 16, ShellKind.ABALONE, 14};
    private static final Object[] MIDDLE = {ShellKind.MUREX, 8, ShellKind.TRITON, 16, ShellKind.ABALONE, 18, ShellKind.QUEEN_CONCH, 10,
            ShellKind.BLACK_OYSTER, 8, ShellKind.COWRIE, 8};
    private static final Object[] DEEP = {ShellKind.TRITON, 10, ShellKind.ABALONE, 12, ShellKind.QUEEN_CONCH, 14, ShellKind.NAUTILUS, 12,
            ShellKind.BLACK_OYSTER, 12};

    private static ShellKind pick(QuestBook book, RandomSource r, Object[] table) {
        int total = 0;
        for (int i = 0; i < table.length; i += 2) {
            total += weight(book, (ShellKind) table[i], (Integer) table[i + 1]);
        }
        int roll = r.nextInt(total);
        for (int i = 0; i < table.length; i += 2) {
            roll -= weight(book, (ShellKind) table[i], (Integer) table[i + 1]);
            if (roll < 0) {
                return (ShellKind) table[i];
            }
        }
        return (ShellKind) table[0];
    }

    /** The kinds the board still lacks come a little more often. */
    private static int weight(QuestBook book, ShellKind kind, int base) {
        return book.has(kind) ? base : base * 2;
    }

    /** A place for a shell: {@code depth} 0 on dry sand near the water, else blocks of water above it. */
    public record Spot(BlockPos pos, int depth) {
    }

    public static @Nullable Spot spot(ServerLevel level, BlockPos around, RandomSource r, int min, int max) {
        double a = r.nextDouble() * Math.PI * 2.0;
        double d = min + r.nextDouble() * (max - min);
        int x = Mth.floor(around.getX() + Math.cos(a) * d);
        int z = Mth.floor(around.getZ() + Math.sin(a) * d);
        if (!level.isLoaded(new BlockPos(x, around.getY(), z))) {
            return null;
        }
        BlockPos pos = level.getHeightmapPos(Heightmap.Types.OCEAN_FLOOR, new BlockPos(x, 0, z));
        BlockPos below = pos.below();
        BlockState floor = level.getBlockState(below);
        BlockState here = level.getBlockState(pos);
        if (!floor.isFaceSturdy(level, below, Direction.UP)) {
            return null;
        }
        int sea = level.getSeaLevel();
        if (here.isAir()) {
            // dry: sand, no higher than three blocks over the sea, water within three blocks
            if (!floor.is(BlockTags.SAND) || pos.getY() > sea + 3 || pos.getY() < sea - 1 || !level.canSeeSky(pos)) {
                return null;
            }
            for (Direction dir : Direction.Plane.HORIZONTAL) {
                for (int i = 1; i <= 3; i++) {
                    BlockPos q = pos.relative(dir, i);
                    if (level.getFluidState(q.below()).is(FluidTags.WATER) || level.getFluidState(q.below(2)).is(FluidTags.WATER)) {
                        return new Spot(pos.immutable(), 0);
                    }
                }
            }
            return null;
        }
        if (here.is(Blocks.WATER) && here.getFluidState().isSource() && (floor.is(BlockTags.SAND) || floor.is(Blocks.GRAVEL) || floor.is(BlockTags.DIRT)
                || floor.is(Blocks.CLAY) || floor.is(BlockTags.BASE_STONE_OVERWORLD))) {
            int depth = sea - pos.getY();
            if (depth >= 1 && depth <= 16) {
                return new Spot(pos.immutable(), depth);
            }
        }
        return null;
    }

    private static void place(ServerLevel level, QuestBook book, Spot s, ShellKind kind, RandomSource r) {
        level.setBlock(s.pos, ShellBlock.state(ModBlocks.SHELL, kind, Direction.Plane.HORIZONTAL.getRandomDirection(r), s.depth > 0), 3);
        List<Long> spots = book.spots();
        spots.add(s.pos.asLong());
        while (spots.size() > MAX_SPOTS) {
            spots.remove(0);
        }
        book.setDirty();
    }

    /** Shells left by the tide within reach of {@code around} (forgetting the ones picked up meanwhile). */
    private static int countNear(ServerLevel level, QuestBook book, BlockPos around) {
        int n = 0;
        for (Iterator<Long> it = book.spots().iterator(); it.hasNext(); ) {
            BlockPos p = BlockPos.of(it.next());
            if (p.distSqr(around) > NEAR * NEAR) {
                continue;
            }
            if (level.isLoaded(p) && !level.getBlockState(p).is(ModBlocks.SHELL)) {
                it.remove();
                book.setDirty();
                continue;
            }
            n++;
        }
        return n;
    }

    /** The ghost shells nobody took are gone at dawn. */
    private static void fadeGhosts(ServerLevel level, QuestBook book) {
        for (Iterator<Long> it = book.spots().iterator(); it.hasNext(); ) {
            BlockPos p = BlockPos.of(it.next());
            if (!level.isLoaded(p)) {
                continue;
            }
            BlockState s = level.getBlockState(p);
            if (s.is(ModBlocks.SHELL) && ShellBlock.kind(s) == ShellKind.GHOST) {
                it.remove();
                level.setBlock(p, s.getValue(ShellBlock.WATERLOGGED) ? Blocks.WATER.defaultBlockState() : Blocks.AIR.defaultBlockState(), 3);
            }
        }
        book.setDirty();
    }

    /** A shell was taken (or washed away). */
    public static void forget(ServerLevel level, BlockPos pos) {
        QuestBook book = QuestBook.get(level.getServer());
        if (book.spots().remove((Long) pos.asLong())) {
            book.setDirty();
        }
    }

    /** Left there by the tide (not laid down by a player as decoration)? */
    public static boolean isTidal(ServerLevel level, BlockPos pos) {
        return QuestBook.get(level.getServer()).spots().contains(pos.asLong());
    }
}
