package com.claudetto.body;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Builds what the brain drew: a list of blocks (and of cells to empty) worked out from layers of characters, placed
 * one by one like a player (in reach, leaning on a block next to it), the lowest layer first and the nearest block
 * first; the cells to empty are dug first, from the top. A block with nothing to lean on waits for its neighbours.
 */
public final class BlueprintTask implements Task {
    /** One cell of the drawing: the block to put there, or null to leave it empty (dig it out). */
    public record Cell(BlockPos pos, @Nullable Block block) {}

    private static final double REACH = 4.3;

    private final String name;
    private final List<Cell> todo = new ArrayList<>();
    private final List<Cell> failed = new ArrayList<>();
    private @Nullable Cell current;
    private int placed, cleared, onCell, waitTicks, ticks, deferrals, stepTries;
    private float progress;
    private boolean checked;
    private @Nullable String outcome;

    public BlueprintTask(String name, List<Cell> cells) {
        this.name = name;
        // Cells to empty first (from the top), then the blocks (from the bottom)
        for (Cell c : cells) if (c.block() == null) todo.add(c);
        todo.sort((a, b) -> Integer.compare(b.pos().getY(), a.pos().getY()));
        List<Cell> blocks = new ArrayList<>();
        for (Cell c : cells) if (c.block() != null) blocks.add(c);
        blocks.sort((a, b) -> Integer.compare(a.pos().getY(), b.pos().getY()));
        todo.addAll(blocks);
    }

    /** What the drawing needs that is not there yet, block by block (to check the bag before starting). */
    public static Map<Block, Integer> needs(ServerLevel level, List<Cell> cells) {
        Map<Block, Integer> out = new LinkedHashMap<>();
        for (Cell c : cells) {
            if (c.block() != null && !level.getBlockState(c.pos()).is(c.block())) out.merge(c.block(), 1, Integer::sum);
        }
        return out;
    }

    @Override
    public Status tick(Body b, ServerPlayer p) {
        ServerLevel level = (ServerLevel) p.level();
        if (!checked) {
            checked = true;
            List<String> lack = new ArrayList<>();
            for (Map.Entry<Block, Integer> e : needs(level, todo).entrySet()) {
                Item it = e.getKey().asItem();
                int have = Body.count(p, s -> s.is(it));
                if (have < e.getValue()) lack.add((e.getValue() - have) + " " + id(e.getKey()) + " (ne ho " + have + ")");
            }
            if (!lack.isEmpty()) return fail("Per " + name + " mi mancano: " + String.join(", ", lack) + ".");
        }
        if (++ticks > 20 * 60 * 15) return finish("Ci sto mettendo troppo");
        if (waitTicks > 0) {
            waitTicks--;
            return Status.RUNNING;
        }
        if (current == null) {
            current = next(level, p);
            onCell = 0;
            progress = 0;
            stepTries = 0;
            if (current == null) return finish(null);
        }
        Cell c = current;
        if (++onCell > 20 * 15) {
            // Out of reach, or nothing to lean on: later, after the others
            defer(c);
            return Status.RUNNING;
        }
        BlockState state = level.getBlockState(c.pos());
        if (done(state, c)) {
            current = null;
            return Status.RUNNING;
        }
        boolean dig = c.block() == null || !state.canBeReplaced();
        if (dig) return dig(b, p, level, c, state);
        return place(b, p, level, c);
    }

    private boolean done(BlockState state, Cell c) {
        return c.block() == null ? state.isAir() || state.getBlock() instanceof LiquidBlock : state.is(c.block());
    }

    /** The nearest cell of the lowest layer still to do (the highest, for the cells to empty). */
    private @Nullable Cell next(ServerLevel level, ServerPlayer p) {
        todo.removeIf(c -> done(level.getBlockState(c.pos()), c));
        if (todo.isEmpty()) return null;
        boolean clearing = todo.get(0).block() == null;
        int layer = todo.get(0).pos().getY();
        Cell best = null;
        double bestD = Double.MAX_VALUE;
        for (Cell c : todo) {
            if ((c.block() == null) != clearing || c.pos().getY() != layer) continue;
            if (!clearing && BlockTask.support(level, c.pos(), null) == null && level.getBlockState(c.pos()).canBeReplaced()) continue;
            double d = p.distanceToSqr(Vec3.atCenterOf(c.pos()));
            if (d < bestD) {
                bestD = d;
                best = c;
            }
        }
        if (best == null) {
            // This layer has only blocks with nothing to lean on for now: the first of them waits at the end
            Cell first = todo.remove(0);
            if (++deferrals > todo.size() + 8) {
                failed.add(first);
                return todo.isEmpty() ? null : next(level, p);
            }
            todo.add(first);
            return todo.get(0);
        }
        todo.remove(best);
        return best;
    }

    private void defer(Cell c) {
        current = null;
        if (++deferrals > todo.size() + 8) {
            failed.add(c);
        } else {
            todo.add(c);
        }
    }

    private Status dig(Body b, ServerPlayer p, ServerLevel level, Cell c, BlockState state) {
        if (state.getBlock() instanceof LiquidBlock) {
            failed.add(c);
            current = null;
            return Status.RUNNING;
        }
        if (state.getDestroySpeed(level, c.pos()) < 0 || level.getBlockEntity(c.pos()) != null) {
            // Bedrock, or a chest, a furnace...: he does not break other people's things for a drawing
            failed.add(c);
            current = null;
            return Status.RUNNING;
        }
        Vec3 at = Vec3.atCenterOf(c.pos());
        if (p.getEyePosition().distanceTo(at) > REACH) {
            if (b.walker.walk(b, p, c.pos(), 2) == Status.FAILED) {
                b.walker.clear();
                defer(c);
            }
            return Status.RUNNING;
        }
        b.walker.clear();
        Body.holdBest(p, st -> st.isEmpty() ? 0 : (st.isCorrectToolForDrops(state) ? 100 : 0) + st.getDestroySpeed(state) - 1);
        b.look(p, at, 30f);
        if (Body.angleTo(p, at) > 30) return Status.RUNNING;
        float speed = state.getDestroyProgress(p, level, c.pos());
        if (speed <= 0) {
            defer(c);
            return Status.RUNNING;
        }
        progress += speed;
        if (onCell % 4 == 0) Body.swing(p);
        level.destroyBlockProgress(p.getId(), c.pos(), Math.min(9, (int) (progress * 10f)));
        if (progress >= 1f) {
            level.destroyBlockProgress(p.getId(), c.pos(), -1);
            if (p.gameMode.destroyBlock(c.pos())) {
                cleared++;
                deferrals = 0;
            }
            progress = 0;
            if (c.block() == null) current = null;
            waitTicks = 2;
        }
        return Status.RUNNING;
    }

    private Status place(Body b, ServerPlayer p, ServerLevel level, Cell c) {
        BlockHitResult hit = BlockTask.support(level, c.pos(), null);
        if (hit == null) {
            defer(c);
            return Status.RUNNING;
        }
        Block block = c.block();
        boolean collides = block != null && !block.defaultBlockState().getCollisionShape(level, c.pos()).isEmpty();
        if (collides && p.getBoundingBox().intersects(new AABB(c.pos()))) {
            // He stands where the block goes: a step aside to a free spot the drawing does not fill (out of the
            // building first, so he does not wall himself in or climb on top of it); a jump only if there is none
            BlockPos aside = stepTries < 3 ? aside(level, p, c.pos()) : null;
            if (aside != null) {
                if (b.walker.walk(b, p, aside, 0) == Status.FAILED) {
                    b.walker.clear();
                    stepTries++;
                }
                return Status.RUNNING;
            }
            if (c.pos().equals(p.blockPosition()) && level.getBlockState(c.pos().below()).isFaceSturdy(level, c.pos().below(), net.minecraft.core.Direction.UP)) {
                b.look(p, Vec3.atCenterOf(c.pos().below()), 60f);
                if (p.onGround()) b.jump = true;
                if (p.getY() < c.pos().getY() + 1.02) return Status.RUNNING;
            } else {
                b.walker.walk(b, p, c.pos().relative(p.getDirection().getOpposite(), 2), 0);
                return Status.RUNNING;
            }
        } else if (p.getEyePosition().distanceTo(hit.getLocation()) > REACH) {
            if (b.walker.walk(b, p, c.pos(), 2) == Status.FAILED) {
                b.walker.clear();
                defer(c);
            }
            return Status.RUNNING;
        }
        b.walker.clear();
        Item item = block == null ? null : block.asItem();
        if (item == null || !Body.hold(p, s -> s.is(item) && s.getItem() instanceof BlockItem)) {
            return finish("Ho finito " + (block == null ? "i blocchi" : id(block)));
        }
        b.look(p, hit.getLocation(), 60f);
        if (Body.angleTo(p, hit.getLocation()) > 30 && !collides) return Status.RUNNING;
        p.setShiftKeyDown(true);
        InteractionResult r = p.gameMode.useItemOn(p, level, p.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
        p.setShiftKeyDown(false);
        if (r.consumesAction() && !level.getBlockState(c.pos()).canBeReplaced()) {
            Body.swing(p);
            placed++;
            deferrals = 0;
            current = null;
            waitTicks = 3;
        }
        return Status.RUNNING;
    }

    /**
     * A spot one or two blocks from him, on his level or down to three lower (a jump down from a wall), where he can
     * stand (feet and head free, something solid below) and that the drawing does not fill: outside the drawing's box
     * if there is one, else anywhere.
     */
    private @Nullable BlockPos aside(ServerLevel level, ServerPlayer p, BlockPos cell) {
        java.util.Set<BlockPos> filled = new java.util.HashSet<>();
        int minX = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
        for (Cell t : todo) {
            if (t.block() != null) filled.add(t.pos());
            minX = Math.min(minX, t.pos().getX()); maxX = Math.max(maxX, t.pos().getX());
            minZ = Math.min(minZ, t.pos().getZ()); maxZ = Math.max(maxZ, t.pos().getZ());
        }
        BlockPos feet = p.blockPosition();
        BlockPos inside = null, outside = null;
        double bestIn = Double.MAX_VALUE, bestOut = Double.MAX_VALUE;
        for (int dy = 0; dy >= -3; dy--) for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                if (dx == 0 && dz == 0) continue;
                BlockPos at = feet.offset(dx, dy, dz);
                if (at.equals(cell) || filled.contains(at) || filled.contains(at.above())) continue;
                if (!level.getBlockState(at).getCollisionShape(level, at).isEmpty()) continue;
                if (!level.getBlockState(at.above()).getCollisionShape(level, at.above()).isEmpty()) continue;
                if (!level.getBlockState(at.below()).isFaceSturdy(level, at.below(), net.minecraft.core.Direction.UP)) continue;
                double d = dx * dx + dz * dz + dy * dy * 0.5;
                boolean out = at.getX() < minX || at.getX() > maxX || at.getZ() < minZ || at.getZ() > maxZ;
                if (out && d < bestOut) {
                    bestOut = d;
                    outside = at;
                } else if (!out && d < bestIn) {
                    bestIn = d;
                    inside = at;
                }
            }
        }
        return outside != null ? outside : inside;
    }

    private Status finish(@Nullable String why) {
        StringBuilder sb = new StringBuilder();
        sb.append(why == null ? "Ho finito " + name : why + ": mi fermo con " + name);
        sb.append(" (").append(placed).append(" blocchi messi");
        if (cleared > 0) sb.append(", ").append(cleared).append(" tolti");
        sb.append(')');
        int left = failed.size() + (why != null ? todo.size() : 0);
        if (left > 0) {
            List<String> where = new ArrayList<>();
            for (Cell c : failed) {
                if (where.size() >= 6) break;
                where.add(c.pos().getX() + " " + c.pos().getY() + " " + c.pos().getZ());
            }
            sb.append(". Non ho fatto ").append(left).append(left == 1 ? " blocco" : " blocchi").append(" (troppo in alto, niente a cui appoggiarli, acqua o cose di altri)");
            if (!where.isEmpty()) sb.append(": ").append(String.join(", ", where)).append(left > where.size() ? "..." : "");
        }
        outcome = sb.append('.').toString();
        return why == null && failed.isEmpty() ? Status.DONE : Status.FAILED;
    }

    private Status fail(String why) {
        outcome = why;
        return Status.FAILED;
    }

    private static String id(Block b) {
        var id = BuiltInRegistries.BLOCK.getKey(b);
        return "minecraft".equals(id.getNamespace()) ? id.getPath() : id.toString();
    }

    @Override
    public void stop(Body b) {
        // the cracks fade by themselves
    }

    @Override
    public @Nullable String outcome() {
        return outcome;
    }

    @Override
    public String describe() {
        return "sto costruendo " + name + " (" + placed + " blocchi messi, ne mancano " + (todo.size() + (current != null ? 1 : 0)) + ")";
    }

    @SuppressWarnings("unused")
    private static boolean holds(ServerPlayer p, ItemStack s) {
        return p.getMainHandItem() == s;
    }
}
