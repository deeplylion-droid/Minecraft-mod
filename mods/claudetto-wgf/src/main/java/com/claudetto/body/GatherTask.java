package com.claudetto.body;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.HashSet;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Chops or mines blocks of one kind like a player: walks there, holds the best tool, digs with the cracks and the
 * swinging arm, breaks the block and picks up what drops. Stops after {@code count} blocks.
 */
public final class GatherTask implements Task {
    private static final int SEARCH = 24;
    private static final double REACH = 4.3;

    private final Predicate<BlockState> what;
    private final String name;
    private final int count;
    private final Set<BlockPos> unreachable = new HashSet<>();
    private @Nullable BlockPos target;
    private float progress;
    private @Nullable BlockPos clearing;
    private float clearProgress;
    private int broken, ticksOnTarget, sweep, total;
    private final Drops drops = new Drops();
    /** Set when he is done: first he picks up what is still on the ground, then the task ends with this. */
    private @Nullable Status ending;
    private int endingTicks;
    private @Nullable String outcome;

    public GatherTask(Predicate<BlockState> what, String name, int count) {
        this.what = what;
        this.name = name;
        this.count = Math.max(1, Math.min(count, 64));
    }

    @Override
    public Status tick(Body b, ServerPlayer p) {
        ServerLevel level = (ServerLevel) p.level();
        // Finished: walk over the drops still lying around (up to 8 seconds), then stop
        if (ending != null) {
            if (++endingTicks > 20 * 8 || (!drops.tick(b, p) && endingTicks > 12)) return ending;
            return Status.RUNNING;
        }
        if (++total > 20 * 60 * 5) return end(Status.DONE, "Ci sto mettendo troppo: ho preso " + broken + " " + name + " e mi fermo.");
        // After breaking a block: a moment to walk over what fell (logs land a few blocks away)
        if (sweep > 0) {
            sweep--;
            if (!drops.tick(b, p) && sweep < 40) sweep = 0;
            return Status.RUNNING;
        }
        if (broken >= count) return end(Status.DONE, "Ho raccolto " + broken + " " + name + ".");
        if (target == null || !what.test(level.getBlockState(target))) {
            clearCracks(level, p);
            target = find(level, p);
            progress = 0;
            ticksOnTarget = 0;
            if (target == null) {
                return broken > 0 ? end(Status.DONE, "Ho raccolto " + broken + " " + name + ": qui vicino non ce ne sono altri.")
                        : end(Status.FAILED, "Non trovo " + name + " qui vicino.");
            }
        }
        BlockPos pos = target;
        BlockState state = level.getBlockState(pos);
        if (++ticksOnTarget > 20 * 25) {
            unreachable.add(pos);
            clearCracks(level, p);
            target = null;
            return Status.RUNNING;
        }
        // Leaves between him and the log (the top of a tree): he breaks them first, like a player
        if (clearing != null) {
            BlockState cs = level.getBlockState(clearing);
            if (!cs.is(BlockTags.LEAVES) || Body.distanceToBlock(p, clearing) > REACH) {
                level.destroyBlockProgress(p.getId() + 1, clearing, -1);
                clearing = null;
                clearProgress = 0;
            } else {
                b.look(p, Vec3.atCenterOf(clearing), 30f);
                if (Body.angleTo(p, Vec3.atCenterOf(clearing)) > 25) return Status.RUNNING;
                Body.holdBest(p, st -> st.isEmpty() ? 0 : st.getDestroySpeed(cs));
                clearProgress += cs.getDestroyProgress(p, level, clearing);
                if (ticksOnTarget % 4 == 0) Body.swing(p);
                level.destroyBlockProgress(p.getId() + 1, clearing, Math.min(9, (int) (clearProgress * 10f)));
                if (clearProgress >= 1f) {
                    level.destroyBlockProgress(p.getId() + 1, clearing, -1);
                    p.gameMode.destroyBlock(clearing);
                    clearing = null;
                    clearProgress = 0;
                }
                return Status.RUNNING;
            }
        }
        if (Body.distanceToBlock(p, pos) > REACH || !canSee(level, p, pos)) {
            BlockPos leaves = Body.distanceToBlock(p, pos) <= REACH ? leavesInTheWay(level, p, pos) : null;
            if (leaves != null) {
                clearing = leaves;
                clearProgress = 0;
                return Status.RUNNING;
            }
            // A log up a trunk he already cut at the bottom: he stands right under it
            BlockPos under = groundUnder(level, pos);
            Status s = under != null ? b.walker.walk(b, p, under, 0) : b.walker.walk(b, p, pos, 2);
            if (s == Status.FAILED || (s == Status.DONE && !canSee(level, p, pos) && Body.distanceToBlock(p, pos) > REACH)) {
                unreachable.add(pos);
                target = null;
            } else if (s == Status.DONE && !canSee(level, p, pos)) {
                BlockPos block = leavesInTheWay(level, p, pos);
                if (block != null) {
                    clearing = block;
                    clearProgress = 0;
                } else {
                    unreachable.add(pos);
                    target = null;
                }
            }
            return Status.RUNNING;
        }
        // Digging
        ItemStack tool = bestTool(p, state);
        if (state.requiresCorrectToolForDrops() && !tool.isCorrectToolForDrops(state)) {
            clearCracks(level, p);
            return end(broken > 0 ? Status.DONE : Status.FAILED, (broken > 0 ? "Ho raccolto " + broken + " " + name + ", poi " : "")
                    + "per " + name + " mi serve un attrezzo adatto (per esempio un piccone migliore).");
        }
        b.look(p, Vec3.atCenterOf(pos), 30f);
        if (Body.angleTo(p, Vec3.atCenterOf(pos)) > 25) return Status.RUNNING;
        float speed = state.getDestroyProgress(p, level, pos);
        if (speed <= 0) {
            unreachable.add(pos);
            target = null;
            return Status.RUNNING;
        }
        progress += speed;
        if (ticksOnTarget % 4 == 0) Body.swing(p);
        level.destroyBlockProgress(p.getId(), pos, Math.min(9, (int) (progress * 10f)));
        if (progress >= 1f) {
            clearCracks(level, p);
            if (p.gameMode.destroyBlock(pos)) {
                broken++;
                drops.mark(Vec3.atCenterOf(pos));
                sweep = 50;
            }
            progress = 0;
        }
        return Status.RUNNING;
    }

    private Status end(Status status, String text) {
        outcome = text;
        ending = status;
        endingTicks = 0;
        target = null;
        return Status.RUNNING;
    }

    private static ItemStack bestTool(ServerPlayer p, BlockState state) {
        Body.holdBest(p, s -> s.isEmpty() ? 0 : (s.isCorrectToolForDrops(state) ? 100 : 0) + s.getDestroySpeed(state) - 1);
        return p.getMainHandItem();
    }

    /** Nearest matching block he could reach: closer ones first, and ones touching air (he can hit them). */
    private @Nullable BlockPos find(ServerLevel level, ServerPlayer p) {
        BlockPos center = p.blockPosition();
        BlockPos best = null;
        double bestScore = Double.MAX_VALUE;
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int dy = -8; dy <= 10; dy++) {
            for (int dx = -SEARCH; dx <= SEARCH; dx++) {
                for (int dz = -SEARCH; dz <= SEARCH; dz++) {
                    m.set(center.getX() + dx, center.getY() + dy, center.getZ() + dz);
                    if (!level.isLoaded(m)) continue;
                    BlockState s = level.getBlockState(m);
                    if (!what.test(s) || unreachable.contains(m)) continue;
                    if (!exposed(level, m)) continue;
                    double score = dx * dx + dz * dz + dy * dy * 2.5 + (dy > 3 ? 40 : 0);
                    if (score < bestScore) {
                        bestScore = score;
                        best = m.immutable();
                    }
                }
            }
        }
        return best;
    }

    private static boolean exposed(ServerLevel level, BlockPos pos) {
        for (Direction d : Direction.values()) {
            BlockPos n = pos.relative(d);
            if (!level.getBlockState(n).isCollisionShapeFullBlock(level, n)) return true;
        }
        return false;
    }

    /** The leaf block that hides the target from his eyes, or null if it is something else (or nothing). */
    private static @Nullable BlockPos leavesInTheWay(ServerLevel level, ServerPlayer p, BlockPos pos) {
        Vec3 eye = p.getEyePosition();
        BlockHitResult hit = level.clip(new ClipContext(eye, Vec3.atCenterOf(pos), ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, p));
        if (hit.getType() != HitResult.Type.BLOCK || hit.getBlockPos().equals(pos)) return null;
        return level.getBlockState(hit.getBlockPos()).is(BlockTags.LEAVES) ? hit.getBlockPos() : null;
    }

    /** Where to stand right under a block that has only air below it (a trunk cut at the bottom), or null. */
    private static @Nullable BlockPos groundUnder(ServerLevel level, BlockPos pos) {
        BlockPos.MutableBlockPos m = pos.mutable();
        for (int i = 0; i < 7; i++) {
            m.move(0, -1, 0);
            BlockState s = level.getBlockState(m);
            if (s.isAir()) continue;
            if (i < 2 || !s.isFaceSturdy(level, m, Direction.UP)) return null;
            return m.above().immutable();
        }
        return null;
    }

    private static boolean canSee(ServerLevel level, ServerPlayer p, BlockPos pos) {
        Vec3 eye = p.getEyePosition();
        BlockHitResult hit = level.clip(new ClipContext(eye, Vec3.atCenterOf(pos), ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, p));
        return hit.getType() == HitResult.Type.MISS || hit.getBlockPos().equals(pos);
    }

    private void clearCracks(ServerLevel level, ServerPlayer p) {
        if (target != null) level.destroyBlockProgress(p.getId(), target, -1);
    }

    @Override
    public void stop(Body body) {
        // cracks disappear by themselves after a while
    }

    @Override
    public @Nullable String outcome() {
        return outcome;
    }

    @Override
    public String describe() {
        return "sto raccogliendo " + name + " (" + broken + "/" + count + ")";
    }
}
